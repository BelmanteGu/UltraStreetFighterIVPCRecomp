package io.github.belmantegu.usfivpc;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.belmantegu.ds.android.Diagnostics;
import io.github.belmantegu.ds.android.DsDialog;
import io.github.belmantegu.ds.core.AutoStart;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * The launcher, as docs/mockups/launcher.html shows it: the background (assets/launcher/bg.mp4 looping, or
 * background.jpg), the home screen (HomeView), Options (OptionsView: GAME / CONTROLS / ABOUT), Statistics
 * (StatsView) and the touch layout editor (EditorView). Touch, controllers and keyboards drive every screen.
 *
 * Nothing from the game ships with the app: the player's Steam folder copied to the phone is read where it is
 * (Options, About, Game folder), or a .zip of it (GAME FILES) / an XAPK's OBB is extracted into the app.
 */
public class LauncherActivity extends Activity implements OptionsView.Host, EditorView.Host {
    private static final int PICK_FOLDER = 1, PICK_ZIP = 2, PICK_SAVES = 3, EXPORT_SAVES = 4, EXPORT_DIAG = 5;
    /** Set when the home screen is opened from the in-game menu (Home screen): stay here. */
    static final String EXTRA_HOME = "home";
    /** Starts the game as soon as the launcher is up (the game's restart). */
    static final String EXTRA_PLAY = "play";
    static final String LAUNCH_PREFS = "ds_launch", KEY_AUTOSTART_MARK = "autostart_pending";

    private GameFiles files;
    private HomeView home;
    private OptionsView options;
    private StatsView stats;
    private EditorView editor;
    private TextView toast;
    private TextureView video;
    private MediaPlayer player;
    private volatile boolean busy;
    private boolean ready, autoLaunching;
    private String meta = "";
    private int lastStick;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        files = new GameFiles(this);
        String devGame = getIntent().getStringExtra("game");                /* adb: --es game /sdcard/USFIV [--ez play true] */
        if (devGame != null && GameFiles.isGame(new File(devGame))) files.setGameDir(new File(devGame));

        // "Open game directly": a cold start from the icon goes straight into the game (AutoStart has the rules)
        SharedPreferences launch = getSharedPreferences(LAUNCH_PREFS, MODE_PRIVATE);
        boolean lastFailed = launch.getLong(KEY_AUTOSTART_MARK, 0) != 0;
        if (lastFailed) launch.edit().remove(KEY_AUTOSTART_MARK).commit();
        boolean homeAsked = getIntent().getBooleanExtra(EXTRA_HOME, false);
        boolean cold = b == null && Intent.ACTION_MAIN.equals(getIntent().getAction()) && !homeAsked && !getIntent().getBooleanExtra(EXTRA_PLAY, false);
        AutoStart.Decision decision = AutoStart.decide("true".equals(Settings.get(this, "autostart")), files.gameReady(), cold, homeAsked, lastFailed);
        if (decision == AutoStart.Decision.START) {
            autoLaunching = true;
            View blank = new View(this);
            blank.setBackgroundColor(0xFF0A0708);
            setContentView(blank);
            launch.edit().putLong(KEY_AUTOSTART_MARK, System.currentTimeMillis()).commit();
            startGame();
            return;
        }

        getWindow().setDecorFitsSystemWindows(false);               /* edge to edge, under the camera cut-out too */
        getWindow().getAttributes().layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0A0708);
        addBackground(root);
        home = new HomeView(this, new HomeView.Listener() {
            @Override public void onItem(String key) { activate(key); }
            @Override public void onBack() { }
        });
        home.setVersion(Texts.f(this, "version", BuildConfig.VERSION_NAME));
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
        options = new OptionsView(this, false, this);
        root.addView(options, new FrameLayout.LayoutParams(-1, -1));
        stats = new StatsView(this, () -> home.setVisibility(View.VISIBLE));
        root.addView(stats, new FrameLayout.LayoutParams(-1, -1));
        editor = new EditorView(this, this);
        root.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        toast = new TextView(this);
        Look k = Look.of(this);
        toast.setTypeface(k.m500);
        toast.setTextSize(TypedValue.COMPLEX_UNIT_PX, k.px(17));
        toast.setTextColor(Look.FG);
        GradientDrawable plate = new GradientDrawable();
        plate.setColor(0xF0231A1C);
        plate.setCornerRadius(k.px(Look.R));
        plate.setStroke(Math.round(k.px(1.5f)), 0xFFC41C1C);
        toast.setBackground(plate);
        toast.setPadding(Math.round(k.px(22)), Math.round(k.px(10)), Math.round(k.px(22)), Math.round(k.px(10)));
        toast.setAlpha(0);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tl.bottomMargin = Math.round(k.px(90));
        root.addView(toast, tl);
        setContentView(root);
        hideSystemBars(root);
        refresh();
        if (getIntent().getBooleanExtra(EXTRA_PLAY, false)) startGame();
        else if (decision == AutoStart.Decision.HOME_AFTER_FAILURE) alert(Texts.get(this, "autostartFailed"));
    }

    static void clearAutoStartMark(android.content.Context c) {
        c.getSharedPreferences(LAUNCH_PREFS, MODE_PRIVATE).edit().remove(KEY_AUTOSTART_MARK).apply();
    }

    // ---- The background: the looping video, or the picture ----

    private void addBackground(FrameLayout root) {
        boolean hasVideo;
        try (AssetFileDescriptor ignored = getAssets().openFd("launcher/bg.mp4")) { hasVideo = true; } catch (Exception e) { hasVideo = false; }
        if (hasVideo) {
            video = new TextureView(this);
            video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { startVideo(s); }
                @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fitVideo(); }
                @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { stopVideo(); return true; }
                @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
            });
            root.addView(video, new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        try (InputStream in = getAssets().open("launcher/background.jpg")) {
            ImageView bg = new ImageView(this);
            bg.setImageBitmap(BitmapFactory.decodeStream(in));
            bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        } catch (Exception ignored) { }
    }

    private void startVideo(SurfaceTexture s) {
        try (AssetFileDescriptor fd = getAssets().openFd("launcher/bg.mp4")) {
            player = new MediaPlayer();
            player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            player.setSurface(new Surface(s));
            player.setLooping(true);
            player.setVolume(0, 0);
            player.setOnPreparedListener(mp -> { fitVideo(); mp.start(); });
            player.prepareAsync();
        } catch (Exception e) { stopVideo(); }
    }

    private void fitVideo() {
        if (player == null || video == null || video.getWidth() == 0) return;
        float vw = player.getVideoWidth(), vh = player.getVideoHeight();
        if (vw <= 0 || vh <= 0) return;
        float w = video.getWidth(), h = video.getHeight(), s = Math.max(w / vw, h / vh);
        Matrix m = new Matrix();
        m.setScale(vw * s / w, vh * s / h, w / 2, h / 2);
        video.setTransform(m);
    }

    private void stopVideo() { if (player != null) { player.release(); player = null; } }

    // ---- The menu ----

    private void activate(String key) {
        if (busy) return;
        switch (key) {
            case "creator":
                DsDialog.with(this).title(Texts.get(this, "openTitle")).message(Texts.get(this, "openMsg"))
                        .button(Texts.get(this, "openYes"), () -> {
                            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@belmante"))); }
                            catch (Exception e) { say("youtube.com/@belmante"); }
                        })
                        .button(Texts.get(this, "cancel"), null).show();
                break;
            case "play": if (!files.gameReady()) say(Texts.get(this, "locked")); else startGame(); break;
            case "options": options.open(); home.setVisibility(View.GONE); break;
            case "stats": stats.open(); home.setVisibility(View.GONE); break;
            case "files": pick(PICK_ZIP); break;
            case "quit": finishAffinity(); break;
            default: break;
        }
    }

    void say(String message) {
        toast.setText(message);
        toast.bringToFront();
        toast.animate().cancel();
        toast.setAlpha(1);
        toast.animate().alpha(0).setStartDelay(1800).setDuration(300).start();
    }

    private void alert(String message) { DsDialog.with(this).message(message).button(Texts.get(this, "ok"), null).show(); }

    // ---- Options (OptionsView.Host) and the editor ----

    @Override public void onAction(String key) {
        switch (key) {
            case "edit": options.setVisibility(View.GONE); editor.open(); break;
            case "reset": TouchLayout.reset(this); say(Texts.get(this, "layoutReset")); break;
            case "folder": pick(PICK_FOLDER); break;
            case "backup": backUpSaves(); break;
            case "restore": pick(PICK_SAVES); break;
            case "diag": saveDiagnostics(); break;
            default: break;
        }
    }

    @Override public void onChanged(String key) {
        if (key.equals("lang")) { home.setVersion(Texts.f(this, "version", BuildConfig.VERSION_NAME)); refresh(); }
        home.invalidate();
        options.invalidate();
    }

    @Override public void onClose() { home.setVisibility(View.VISIBLE); home.invalidate(); }

    @Override public String external(String key) {
        switch (key) {
            case "version": return BuildConfig.VERSION_NAME;
            case "saves": {
                long[] t = {0, 0};
                walk(files.saveDir(), t);
                return t[0] == 0 ? Texts.get(this, "savesNone") : Texts.f(this, "savesSummary", (int) t[0], t[1] / 1024.0);
            }
            default: return null;
        }
    }

    private static void walk(File f, long[] t) {
        File[] kids = f.listFiles();
        if (kids == null) return;
        for (File k : kids) { if (k.isDirectory()) walk(k, t); else { t[0]++; t[1] += k.length(); } }
    }

    @Override public String started(String key) { return null; }

    @Override public void onEditorClosed(boolean saved) {
        options.setVisibility(View.VISIBLE);
        if (saved) say(Texts.get(this, "layoutSaved"));
    }

    // ---- Controllers and keyboards: every screen takes the keys while it is open ----

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN || home == null) return super.onKeyDown(code, e);
        if (editor.isOpen()) return editor.onKey(code);
        if (stats.isOpen()) return stats.onKey(code);
        if (options.isOpen()) return options.onKey(code);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: home.select(home.selected() - 1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: home.select(home.selected() + 1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: home.select(0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (home.selected() == 0) home.select(1); return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                home.activate(); return true;
            default: return super.onKeyDown(code, e);
        }
    }

    /** The left stick and the hat as a D-pad. */
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) != 0 && e.getAction() == MotionEvent.ACTION_MOVE) {
            float y = e.getAxisValue(MotionEvent.AXIS_Y), hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
            float x = e.getAxisValue(MotionEvent.AXIS_X), hx = e.getAxisValue(MotionEvent.AXIS_HAT_X);
            int code = y < -.6f || hy < -.5f ? KeyEvent.KEYCODE_DPAD_UP : y > .6f || hy > .5f ? KeyEvent.KEYCODE_DPAD_DOWN
                    : x < -.6f || hx < -.5f ? KeyEvent.KEYCODE_DPAD_LEFT : x > .6f || hx > .5f ? KeyEvent.KEYCODE_DPAD_RIGHT : 0;
            if (code != lastStick && code != 0) onKeyDown(code, new KeyEvent(KeyEvent.ACTION_DOWN, code));
            lastStick = code;
            return true;
        }
        return super.onGenericMotionEvent(e);
    }

    @Override
    public void onBackPressed() {
        if (editor != null && editor.isOpen()) editor.onKey(KeyEvent.KEYCODE_BACK);
        else if (stats != null && stats.isOpen()) stats.close();
        else if (options != null && options.isOpen()) options.close();
        else super.onBackPressed();
    }

    private void hideSystemBars(View root) {
        WindowInsetsController c = root.getWindowInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.systemBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && getWindow().getDecorView() != null) hideSystemBars(getWindow().getDecorView());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (autoLaunching) return;
        if (player != null) player.start();
        refresh();
        importFromObbIfPresent();
    }

    @Override
    protected void onPause() {
        if (player != null && player.isPlaying()) player.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() { stopVideo(); super.onDestroy(); }

    // ---- The game files' state ----

    private void refresh() {
        if (busy || home == null) return;
        ready = files.gameReady();
        meta = Texts.get(this, "metaShort");
        home.setState(ready, meta);
        if (!ready) return;
        new Thread(() -> {
            long[] t = files.tally();
            String m = Texts.f(this, "meta", String.format(Locale.US, "%,d", t[0]), t[1] / 1073741824.0);
            runOnUiThread(() -> { if (!busy && !isDestroyed()) { meta = m; home.setState(ready, meta); } });
        }, "tally").start();
    }

    private void startGame() {
        if (!files.gameReady() || busy) return;
        if (files.outsideApp() && !files.storageAllowed()) { if (home != null) say(Texts.get(this, "allowFiles")); return; }
        startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_AUTOSTART, autoLaunching));
        finish();                                                   /* the app icon then goes back to the game */
    }

    // ---- Importing the player's files, the saves and the diagnostics ----

    private void pick(int request) {
        if (busy) return;
        Intent intent;
        if (request == PICK_FOLDER) {
            if (!files.storageAllowed()) { say(Texts.get(this, "allowFiles")); return; }
            intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        } else {
            intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/zip");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        }
        startActivityForResult(intent, request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        switch (request) {
            case PICK_FOLDER: {
                File dir = GameFiles.treeToPath(uri);               /* read where it is: no copy of 16 GB */
                if (GameFiles.isGame(dir)) { files.setGameDir(dir); refresh(); say(Texts.get(this, "folderSet")); }
                else alert(Texts.get(this, "notGame") + "\n\n" + dir.getPath());
                break;
            }
            case PICK_ZIP: runTask(Texts.get(this, "busyCopy"), true, () -> files.importAny(uri, this::showProgress), this::afterImport); break;
            case EXPORT_SAVES: runTask(Texts.get(this, "busyBackup"), false, () -> files.zipSaves(uri), () -> say(Texts.get(this, "saved"))); break;
            case PICK_SAVES:
                DsDialog.with(this).message(Texts.get(this, "confirmRestore"))
                        .button(Texts.get(this, "restore"), () -> runTask(Texts.get(this, "busyRestore"), false, () -> files.restoreSaves(uri),
                                () -> say(Texts.get(this, "restored"))))
                        .button(Texts.get(this, "cancel"), null).show();
                break;
            case EXPORT_DIAG: writeDiagnostics(uri); break;
            default: break;
        }
    }

    /** An XAPK's OBB, the first time the home screen shows without the game: extracted like a picked .zip. */
    private void importFromObbIfPresent() {
        if (busy || autoLaunching || files.gameReady()) return;
        final File obb = files.findObb();
        if (obb == null) return;
        runTask(Texts.get(this, "busyInstall"), true, () -> {
            files.unzip(obb, this::showProgress);
            if (files.gameReady() && !obb.delete()) obb.deleteOnExit();
        }, this::afterImport);
    }

    private void afterImport() {
        if (files.gameReady()) startGame();
        else alert(Texts.get(this, "notGame") + "\n\n" + files.describeGameDir());
    }

    private void showProgress(String line, float fraction) { runOnUiThread(() -> home.setBusy(line, fraction)); }

    private interface Task { void run() throws Exception; }

    private void runTask(String title, boolean withProgress, Task task, Runnable done) {
        busy = true;
        options.setVisibility(View.GONE);
        home.setVisibility(View.VISIBLE);
        home.setBusy(title, withProgress ? 0 : -1);
        new Thread(() -> {
            String error = null;
            try { task.run(); } catch (Exception e) { error = String.valueOf(e.getMessage()); }
            final String message = error;
            runOnUiThread(() -> {
                busy = false;
                refresh();
                if (message != null) alert(Texts.f(this, "importFailed", message)); else done.run();
            });
        }, "launcher-task").start();
    }

    private void backUpSaves() {
        if (!files.hasSaves()) { say(Texts.get(this, "noSaves")); return; }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        String date = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
        intent.putExtra(Intent.EXTRA_TITLE, "USFIV-saves-" + date + ".zip");
        startActivityForResult(intent, EXPORT_SAVES);
    }

    private Diagnostics.Input diagInput() {
        String where = files.gameDir().getPath();
        return Game.diagnostics(this, (files.gameReady() ? "ready (" + meta + ")" : "not found") + " in " + where);
    }

    private void saveDiagnostics() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, Diagnostics.fileName(this, diagInput()));
        startActivityForResult(intent, EXPORT_DIAG);
    }

    private void writeDiagnostics(Uri uri) {
        final Diagnostics.Input in = diagInput();
        new Thread(() -> {
            String error = null;
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new java.io.IOException("cannot write the file");
                Diagnostics.writeZip(this, in, "", out);
            } catch (java.io.IOException | RuntimeException e) { error = String.valueOf(e.getMessage()); }
            final String message = error;
            runOnUiThread(() -> { if (message != null) alert(Texts.f(this, "diagFailed", message)); else say(Texts.get(this, "diagSaved")); });
        }, "diag-save").start();
    }
}
