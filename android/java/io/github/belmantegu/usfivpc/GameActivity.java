package io.github.belmantegu.usfivpc;

import android.content.Intent;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import io.github.belmantegu.ds.android.PerfLog;
import io.github.belmantegu.ds.core.AutoStart;

import org.libsdl.app.SDLActivity;

/**
 * The game: SDL3 runs libmain.so (the recompiled game + the runtime) with the game folder and the data folder as
 * arguments. Over it: the touch pad (TouchPad), the FPS counter (FpsView), and the mockup's "In game" screens: the
 * pause (PauseView), the in-game Options (OptionsView: GAME and CONTROLS) and the button editor (EditorView).
 *
 * The Options values the runtime needs at start become environment variables here, before the libraries load:
 * USF_LINES (Resolution scale: 270 ... 1080 lines in the screen's shape) and USF_NO_MOVIES (Anime movies off). The
 * runtime also reads <data>/env.txt itself. The MENU button, BACK and a controller's Guide open the pause; while it
 * is open every input goes to it.
 */
public class GameActivity extends SDLActivity implements TouchPad.SettingsListener, PauseView.Host, OptionsView.Host,
        EditorView.Host, InputManager.InputDeviceListener {
    private static final String TAG = "usfiv";
    /** Set by the launcher when "Open game directly" started this game. */
    static final String EXTRA_AUTOSTART = "autostart";

    private TouchPad pad;
    private FpsView fps;
    private PauseView pause;
    private OptionsView options;
    private EditorView editor;
    private long foregroundSince;
    private boolean autoStarted;
    /** The restart-only values the running game started with (Options marks a change RESTART). */
    private String startMovies, startScale;

    @Override
    protected String[] getLibraries() { return new String[] {"SDL3", "main"}; }

    @Override
    protected String[] getArguments() {
        GameFiles files = new GameFiles(this);
        return new String[] {files.gameDir().getPath(), files.saveDir().getPath()};
    }

    private static void setenv(String name, String value) {
        try {
            if (value == null) Os.unsetenv(name); else Os.setenv(name, value, true);
            Log.i(TAG, "env " + name + "=" + value);
        } catch (ErrnoException e) {
            Log.w(TAG, "setenv " + name, e);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        startMovies = Settings.get(this, "movies");
        startScale = Settings.get(this, "scale");
        setenv("USF_NO_MOVIES", "false".equals(startMovies) ? "1" : null);
        setenv("USF_LINES", String.valueOf(Settings.lines(this)));
        for (String[] e : Graphics.env(this)) setenv(e[0], e[1]);   /* Options, Graphics (Graphics.java) */
        super.onCreate(savedInstanceState);
        if (mLayout == null) return;                // SDL failed to load and is showing its error dialog
        pad = new TouchPad(this);
        pad.setSettingsListener(this);
        mLayout.addView(pad, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // our layers in a FrameLayout of their own (SDL's mLayout is a RelativeLayout)
        FrameLayout overlay = new FrameLayout(this);
        mLayout.addView(overlay, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fps = new FpsView(this);
        overlay.addView(fps, new FrameLayout.LayoutParams(-1, -1));
        pause = new PauseView(this, this);
        overlay.addView(pause, new FrameLayout.LayoutParams(-1, -1));
        options = new OptionsView(this, true, this);
        overlay.addView(options, new FrameLayout.LayoutParams(-1, -1));
        editor = new EditorView(this, this);
        overlay.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        ((InputManager) getSystemService(INPUT_SERVICE)).registerInputDeviceListener(this, null);
        applyLive();
        PerfLog.sessionStarted(this);
        PerfLog.start(Game.manifest(this).perfTag);
        autoStarted = getIntent().getBooleanExtra(EXTRA_AUTOSTART, false);
    }

    /** What applies at once: the touch pad (shown, hidden with a controller, opacity, size, positions) and the counter. */
    private void applyLive() {
        if (pad == null) return;
        boolean controller = false;
        for (int id : InputDevice.getDeviceIds())
            if (isController(InputDevice.getDevice(id))) controller = true;
        boolean show = TouchLayout.visible(this) && !(controller && TouchLayout.autoHide(this)) && !pause.isOpen() && !options.isOpen() && !editor.isOpen();
        pad.setVisibility(show ? View.VISIBLE : View.GONE);
        pad.applyPreferences();
        String f = Settings.get(this, "fps");
        fps.setMode(f.equals("full") ? 2 : f.equals("simple") ? 1 : 0);
    }

    /** A real controller: a gamepad with sticks, or with the A and B buttons. Phones' own sensors can claim the gamepad
     *  source too (the Redmi 10C's fingerprint reader "uinput-silead" does), and must not hide the touch pad. */
    static boolean isController(InputDevice d) {
        if (d == null || d.isVirtual() || (d.getSources() & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) return false;
        if (d.getName() != null && d.getName().startsWith("uinput")) return false;
        if ((d.getSources() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) return true;
        boolean[] k = d.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B);
        return k[0] && k[1];
    }

    @Override public void onInputDeviceAdded(int id) { applyLive(); }
    @Override public void onInputDeviceRemoved(int id) { applyLive(); }
    @Override public void onInputDeviceChanged(int id) { applyLive(); }

    // ---- "Open game directly": the launcher's mark is cleared once the game has run for a while ----

    private final Runnable confirmAutoStart = () -> { autoStarted = false; LauncherActivity.clearAutoStartMark(this); };

    @Override
    protected void onResume() {
        super.onResume();
        foregroundSince = android.os.SystemClock.elapsedRealtime();
        if (autoStarted && mLayout != null) mLayout.postDelayed(confirmAutoStart, AutoStart.CONFIRM_MS);
    }

    private void endForeground() {
        if (foregroundSince == 0) return;
        PerfLog.addPlayTime(this, (android.os.SystemClock.elapsedRealtime() - foregroundSince) / 1000);
        foregroundSince = 0;
    }

    // ---- The pause (PauseView.Host) ----

    @Override
    public void onOpenSettings() { openPause(); }

    private void openPause() {
        if (pause == null || pause.isOpen() || options.isOpen() || editor.isOpen()) return;
        if (pad != null) pad.releaseAll();
        pause.open();
        applyLive();
    }

    @Override
    public void onPauseItem(String key) {
        switch (key) {
            case "resume": pause.close(); applyLive(); break;
            case "poptions": pause.close(); options.open(); break;
            case "pedit": pause.close(); editor.open(); applyLive(); break;
            case "prestart": leaveGame(true); break;
            case "phome": leaveGame(false); break;
            default: break;
        }
    }

    @Override
    public boolean restartNeeded() {
        return !Settings.get(this, "movies").equals(startMovies) || !Settings.get(this, "scale").equals(startScale);
    }

    // ---- In-game Options (OptionsView.Host) and the editor ----

    @Override public void onAction(String key) {
        if (key.equals("edit")) { options.setVisibility(View.GONE); editor.open(); }
        else if (key.equals("reset")) { TouchLayout.reset(this); applyLive(); }
    }

    @Override public void onChanged(String key) { applyLive(); pause.invalidate(); }

    @Override public void onClose() { pause.open(); }

    @Override public String external(String key) { return null; }

    @Override public String started(String key) { return key.equals("movies") ? startMovies : key.equals("scale") ? startScale : null; }

    @Override public void onEditorClosed(boolean saved) {
        if (pad != null) pad.applyPreferences();
        pause.open();
        applyLive();
    }

    // ---- Keys: the open screen takes them all; otherwise BACK and Guide open the pause ----

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (pause == null || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(e);
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (editor.isOpen()) { if (down) editor.onKey(k); return true; }
        if (options.isOpen()) { if (down) options.onKey(k); return true; }
        if (pause.isOpen()) { if (down && e.getRepeatCount() == 0) pause.onKey(k); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_BACK) {
            if (down && e.getRepeatCount() == 0) openPause();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private int lastStick;

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        boolean menu = pause != null && (pause.isOpen() || options.isOpen() || editor.isOpen());
        if (!menu) return super.dispatchGenericMotionEvent(e);
        if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) != 0 && e.getAction() == MotionEvent.ACTION_MOVE) {
            float y = e.getAxisValue(MotionEvent.AXIS_Y), hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
            float x = e.getAxisValue(MotionEvent.AXIS_X), hx = e.getAxisValue(MotionEvent.AXIS_HAT_X);
            int code = y < -.6f || hy < -.5f ? KeyEvent.KEYCODE_DPAD_UP : y > .6f || hy > .5f ? KeyEvent.KEYCODE_DPAD_DOWN
                    : x < -.6f || hx < -.5f ? KeyEvent.KEYCODE_DPAD_LEFT : x > .6f || hx > .5f ? KeyEvent.KEYCODE_DPAD_RIGHT : 0;
            if (code != lastStick && code != 0) {
                if (options.isOpen()) options.onKey(code); else if (pause.isOpen()) pause.onKey(code);
            }
            lastStick = code;
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        if (editor != null && editor.isOpen()) editor.onKey(KeyEvent.KEYCODE_BACK);
        else if (options != null && options.isOpen()) options.close();
        else if (pause != null && pause.isOpen()) onPauseItem("resume");
        else openPause();
    }

    /** Ends the game's process (the native game cannot be unloaded) and opens the launcher, which starts it again when play is set. */
    private void leaveGame(boolean play) {
        endForeground();
        PerfLog.saveSession(this);
        PerfLog.stop();
        LauncherActivity.clearAutoStartMark(this);
        startActivity(new Intent(this, RestartActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(RestartActivity.EXTRA_PID, android.os.Process.myPid())
            .putExtra(LauncherActivity.EXTRA_PLAY, play)
            .putExtra(LauncherActivity.EXTRA_HOME, !play));
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
            () -> android.os.Process.killProcess(android.os.Process.myPid()), 400);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus && pad != null) pad.releaseAll();
        if (hasFocus) hideSystemBars();
    }

    /** The status and navigation bars stay hidden (MIUI shows them again over SDL's surface otherwise); a swipe
     *  shows them for a moment. */
    private void hideSystemBars() {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        android.view.WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(android.view.WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    @Override
    protected void onPause() {
        if (mLayout != null) mLayout.removeCallbacks(confirmAutoStart);
        endForeground();
        PerfLog.saveSession(this);
        if (pad != null) pad.releaseAll();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        ((InputManager) getSystemService(INPUT_SERVICE)).unregisterInputDeviceListener(this);
        super.onDestroy();
    }
}
