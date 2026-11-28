package io.github.belmantegu.usfivpc;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import io.github.belmantegu.ds.android.DsDialog;
import io.github.belmantegu.ds.core.AutoStart;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The home screen: the launcher in the game's own look (docs/mockups/launcher-game.html with its CSS and JS, shipped
 * in the APK as assets/web/docs/mockups: code only) full screen in a WebView, landscape and immersive, the same page
 * as in the browser. The WebView asks for https://appassets.androidplatform.net/docs/mockups/launcher-game.html and
 * this class answers every request: the page's files from the assets (launcher-android.js added to the HTML: the
 * bridge's side in JS), and the page's ../../private/ui_extract/... and ../../private/fonts/... from files/launcher_art,
 * where LauncherArt made the game's own pictures and fonts from the player's game folder (once; again when the
 * folder changes). LauncherBridge ("USF" in JS) makes the page's settings and actions real.
 * Keys: the D-pad, A / B / X, LB / RB, Start, Enter and Back (and the left stick, the hat) go to the page's input()
 * from here, so it sees each once (its Gamepad API poll is turned off by the shim); a keyboard's letters reach the
 * page itself. Without a WebView (none installed, or it fails) NativeLauncherActivity, the earlier home screen, opens.
 * What it does not do: load anything from the network (no INTERNET permission; any other address gets a 404).
 */
public class LauncherActivity extends Activity implements EditorView.Host {
    /** Set when the home screen is opened from the in-game menu (Home screen): stay here. */
    static final String EXTRA_HOME = "home";
    /** Starts the game as soon as the launcher is up (the game's restart). */
    static final String EXTRA_PLAY = "play";
    static final String LAUNCH_PREFS = "ds_launch", KEY_AUTOSTART_MARK = "autostart_pending";
    static final int PICK_FOLDER = 11, PICK_SAVES = 12, EXPORT_SAVES = 13, EXPORT_DIAG = 14, EXPORT_ACH = 15;
    private static final String TAG = "usfiv-web", HOST = "appassets.androidplatform.net";
    private static final String PAGE = "https://" + HOST + "/docs/mockups/launcher-game.html", WEB = "web/docs/mockups/";

    GameFiles files;
    LauncherBridge bridge;
    private WebView web;
    private EditorView editor;
    private boolean autoLaunching;
    private volatile boolean artBusy;
    private String stick = "";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable stickRepeat = new Runnable() {
        @Override public void run() { if (!stick.isEmpty()) { key(stick); ui.postDelayed(this, 90); } }
    };

    static void clearAutoStartMark(Context c) {
        c.getSharedPreferences(LAUNCH_PREFS, MODE_PRIVATE).edit().remove(KEY_AUTOSTART_MARK).apply();
    }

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
            blank.setBackgroundColor(0xFF000000);
            setContentView(blank);
            launch.edit().putLong(KEY_AUTOSTART_MARK, System.currentTimeMillis()).commit();
            startGame();
            return;
        }

        try {
            web = new WebView(this);
        } catch (Throwable e) {                                     /* no WebView package (disabled, being updated) */
            Log.w(TAG, "no WebView: the native launcher", e);
            fallback();
            return;
        }
        getWindow().setDecorFitsSystemWindows(false);               /* edge to edge, under the camera cut-out too */
        getWindow().getAttributes().layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        editor = new EditorView(this, this);
        root.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        hideSystemBars(root);
        setUpWeb();
        bridge = new LauncherBridge(this);
        web.addJavascriptInterface(bridge, "USF");
        web.loadUrl(PAGE);
        web.requestFocus();
        if (getIntent().getBooleanExtra(EXTRA_PLAY, false)) startGame();
        else if (decision == AutoStart.Decision.HOME_AFTER_FAILURE) alert(Texts.get(this, "autostartFailed"));
    }

    /** The earlier home screen, with this start's extras (not as a cold start: it must not decide to auto-start again). */
    private void fallback() {
        Intent i = new Intent(this, NativeLauncherActivity.class);
        if (getIntent().getExtras() != null) i.putExtras(getIntent().getExtras());
        startActivity(i);
        finish();
    }

    // ---- The page ----

    private void setUpWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                               /* the page's own localStorage (a mirror only) */
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);                                         /* the stage is laid out in pixels: no font scaling */
        s.setSupportZoom(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);                  /* new pictures after another game folder */
        web.setBackgroundColor(0xFF000000);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return serve(r.getUrl()); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !HOST.equals(r.getUrl().getHost()); }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                Log.w(TAG, "the page's renderer is gone: starting again");
                recreate();
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                Log.i(TAG, m.message() + " (" + m.sourceId() + ":" + m.lineNumber() + ")");
                return true;
            }
        });
    }

    /** Every request of the page: its code from the assets, the game's art from files/launcher_art, else a 404. */
    private WebResourceResponse serve(Uri url) {
        String path = url.getPath() == null ? "" : url.getPath();
        try {
            if (!HOST.equals(url.getHost()) || path.contains("..")) return missing();
            if (path.startsWith("/docs/mockups/")) {
                String name = path.substring("/docs/mockups/".length());
                InputStream in = getAssets().open(WEB + name);
                if (name.equals("launcher-game.html")) {            /* the Android side, after the page's own scripts */
                    String html = new String(readAll(in), StandardCharsets.UTF_8);
                    html = html.replace("</body>", "<script src=\"launcher-android.js\"></script>\n</body>");
                    in = new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8));
                }
                return response(mime(name), in);
            }
            if (path.startsWith("/private/ui_extract/") || path.startsWith("/private/fonts/")) {
                File f = new File(artDir(), path.substring("/private/".length()));
                return f.isFile() ? response(mime(f.getName()), new FileInputStream(f)) : missing();
            }
        } catch (IOException e) {
            return missing();
        }
        return missing();
    }

    private static Map<String, String> headers() {
        Map<String, String> h = new HashMap<>();
        h.put("Cache-Control", "no-store");
        h.put("Access-Control-Allow-Origin", "*");
        return h;
    }

    private static WebResourceResponse response(String mime, InputStream in) {
        return new WebResourceResponse(mime, mime.startsWith("text") || mime.endsWith("javascript") ? "utf-8" : null, 200, "OK", headers(), in);
    }

    private static WebResourceResponse missing() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", headers(), new ByteArrayInputStream(new byte[0]));
    }

    private static String mime(String name) {
        if (name.endsWith(".html")) return "text/html";
        if (name.endsWith(".css")) return "text/css";
        if (name.endsWith(".js")) return "application/javascript";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".ttf")) return "font/ttf";
        return "application/octet-stream";
    }

    static byte[] readAll(InputStream in) throws IOException {
        try (InputStream i = in) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = i.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    /** Runs JS in the page (from any thread). */
    void js(String code) { ui.post(() -> { if (web != null && !isDestroyed()) web.evaluateJavascript(code, null); }); }

    /** An event for the page's usfEvent(): {"msg": ...}, {"status": ...}, {"game": true}, {"reload": true}, ... */
    void event(JSONObject e) { js("window.usfEvent && usfEvent(" + e + ")"); }

    void say(String text) {
        try { event(new JSONObject().put("msg", text)); } catch (org.json.JSONException ignored) { }
    }

    void status(String text, boolean ok) {
        try { event(new JSONObject().put("status", text).put("ok", ok)); } catch (org.json.JSONException ignored) { }
    }

    void alert(String message) { ui.post(() -> DsDialog.with(this).message(message).button(Texts.get(this, "ok"), null).show()); }

    // ---- The game's pictures and fonts ----

    File artDir() { return new File(getFilesDir(), "launcher_art"); }

    /** What the page names: read from its own code in the assets. */
    private LauncherArt.Needs needs() throws IOException {
        List<String> texts = new ArrayList<>();
        for (String n : getAssets().list("web/docs/mockups"))
            if (n.endsWith(".html") || n.endsWith(".css") || n.endsWith(".js"))
                texts.add(new String(readAll(getAssets().open(WEB + n)), StandardCharsets.UTF_8));
        return LauncherArt.needs(texts);
    }

    private boolean canRead() {
        return !files.outsideApp() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
    }

    /** Makes the art when the game folder has none yet (or another folder's), on a worker; the page reloads after. */
    void makeArt() {
        if (artBusy || web == null || !files.gameReady() || !canRead()) return;
        artBusy = true;
        final File game = files.gameDir();
        new Thread(() -> {
            try {
                LauncherArt.Needs n = needs();
                if (LauncherArt.current(game, artDir(), n)) return;
                long[] last = {0};
                List<String> gone = LauncherArt.make(game, artDir(), n, (done, total) -> {
                    long now = System.currentTimeMillis();
                    if (now - last[0] < 150 && done < total) return;
                    last[0] = now;
                    status(Texts.f(this, "artMaking", done, total), false);
                });
                if (!gone.isEmpty()) Log.w(TAG, "not in the game folder: " + gone);
                event(new JSONObject().put("reload", true));
            } catch (Exception e) {
                Log.w(TAG, "launcher art", e);
                status(Texts.f(this, "artFailed", String.valueOf(e.getMessage())), false);
            } finally {
                artBusy = false;
            }
        }, "launcher-art").start();
    }

    // ---- Starting the game ----

    /** Why the game cannot start now (null: it can). */
    String cannotPlay() {
        if (!files.gameReady()) return Texts.get(this, "locked");
        if (files.outsideApp() && !files.storageAllowed()) return Texts.get(this, "allowShort");
        return null;
    }

    void startGame() {
        if (cannotPlay() != null) return;
        startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_AUTOSTART, autoLaunching));
        finish();                                                   /* the app icon then goes back to the game */
    }

    // ---- The touch layout editor (Controls, Button positions) ----

    void openEditor() { ui.post(() -> { if (editor != null) editor.open(); }); }

    @Override public void onEditorClosed(boolean saved) {
        if (saved) say(Texts.get(this, "layoutSaved"));
        web.requestFocus();
    }

    // ---- Controllers and keyboards: into the page's input() ----

    /** The page's name for a key (launcher-game-ui.js, input()), or null for one the page reads itself. */
    private static String keyName(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: return "up";
            case KeyEvent.KEYCODE_DPAD_DOWN: return "down";
            case KeyEvent.KEYCODE_DPAD_LEFT: return "left";
            case KeyEvent.KEYCODE_DPAD_RIGHT: return "right";
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: case KeyEvent.KEYCODE_SPACE: return "ok";
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_ESCAPE: return "back";
            case KeyEvent.KEYCODE_BUTTON_X: return "def";
            case KeyEvent.KEYCODE_BUTTON_L1: return "prev";
            case KeyEvent.KEYCODE_BUTTON_R1: return "next";
            case KeyEvent.KEYCODE_BUTTON_START: return "start";
            default: return null;
        }
    }

    private void key(String name) { js("window.usfKey && usfKey('" + name + "')"); }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (web == null || code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(e);
        if (editor.isOpen()) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) editor.onKey(code);
            return true;
        }
        String name = keyName(code);
        if (name == null) return super.dispatchKeyEvent(e);
        boolean move = name.equals("up") || name.equals("down") || name.equals("left") || name.equals("right");
        if (e.getAction() == KeyEvent.ACTION_DOWN && (e.getRepeatCount() == 0 || move)) key(name);
        return true;
    }

    /** The left stick and the hat as the D-pad, repeated while held (as the page's own gamepad poll does). */
    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (web == null || (e.getSource() & InputDevice.SOURCE_JOYSTICK) == 0 || e.getAction() != MotionEvent.ACTION_MOVE)
            return super.dispatchGenericMotionEvent(e);
        if (editor.isOpen()) return super.dispatchGenericMotionEvent(e);
        float y = e.getAxisValue(MotionEvent.AXIS_Y), hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
        float x = e.getAxisValue(MotionEvent.AXIS_X), hx = e.getAxisValue(MotionEvent.AXIS_HAT_X);
        String d = y < -.6f || hy < -.5f ? "up" : y > .6f || hy > .5f ? "down" : x < -.6f || hx < -.5f ? "left" : x > .6f || hx > .5f ? "right" : "";
        if (!d.equals(stick)) {
            stick = d;
            ui.removeCallbacks(stickRepeat);
            if (!d.isEmpty()) { key(d); ui.postDelayed(stickRepeat, 380); }
        }
        return true;
    }

    // ---- The window ----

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
        if (web == null) return;
        web.onResume();
        try { event(new JSONObject().put("game", true).put("info", true)); } catch (org.json.JSONException ignored) { }
        if (!bridge.importFromObbIfPresent()) makeArt();             /* the permission may have just been granted */
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        stick = "";
        ui.removeCallbacks(stickRepeat);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }

    // ---- What the system pickers return ----

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (request == PICK_FOLDER) {
            if (uri != null) {
                File dir = GameFiles.treeToPath(uri);               /* read where it is: no copy of 16 GB */
                if (GameFiles.isGame(dir)) { files.setGameDir(dir); say(Texts.get(this, "folderSet")); makeArt(); }
                else { say(Texts.get(this, "notGameShort")); alert(Texts.get(this, "notGame") + "\n\n" + dir.getPath()); }
            }
            try { event(new JSONObject().put("game", true).put("info", true)); } catch (org.json.JSONException ignored) { }
            return;
        }
        if (uri != null) bridge.picked(request, uri);
    }
}
