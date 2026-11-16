package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * The pause screen over the game (the MENU button, BACK or a controller's Guide; the mockup's "In game"): PAUSE in
 * brush letters, RESUME / OPTIONS / BUTTON POSITIONS / RESTART TO APPLY (only when a restart-only setting changed) /
 * HOME SCREEN in the game's style, the item's description and the CONFIRM / BACK pill.
 */
final class PauseView extends View {
    interface Host {
        void onPauseItem(String key);    /* resume, poptions, pedit, prestart, phome */
        boolean restartNeeded();
    }

    private final Look k;
    private final Host host;
    private int sel;
    private final List<RectF> hit = new ArrayList<>();
    private final List<Look.Hint> hints = new ArrayList<>();

    PauseView(Context c, Host host) {
        super(c);
        k = Look.of(c);
        this.host = host;
        setVisibility(GONE);
        setClickable(true);
    }

    boolean isOpen() { return getVisibility() == VISIBLE; }

    void open() { sel = 0; setVisibility(VISIBLE); bringToFront(); invalidate(); }

    void close() { setVisibility(GONE); }

    private List<String> items() {
        List<String> it = new ArrayList<>();
        it.add("resume");
        it.add("poptions");
        it.add("pedit");
        if (host.restartNeeded()) it.add("prestart");
        it.add("phome");
        return it;
    }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float W = getWidth(), H = getHeight();
        Paint sh = new Paint();
        sh.setShader(new LinearGradient(0, 0, W, 0, new int[] {0xE6080405, 0x99080405, 0x73080405}, new float[] {0, .6f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, sh);
        k.title(c, Texts.get(ctx, "pauseTitle"), W - k.px(40), k.px(14));
        List<String> it = items();
        if (sel >= it.size()) sel = 0;
        Paint p = k.text(k.m800, 26, 0xFFFFFFFF, true);
        float left = k.px(46), top = k.px(110);
        hit.clear();
        for (int i = 0; i < it.size(); i++) {
            float y = top + i * k.px(50);
            if (i == sel) k.brush(c, new RectF(left - k.px(60), y - k.px(3), left + k.px(520) + k.px(90), y + k.px(49)));
            Look.centred(c, Texts.get(ctx, it.get(i)), left + k.px(8), y + k.px(23), p);
            hit.add(new RectF(0, y, left + k.px(520), y + k.px(46)));
        }
        Paint d = k.text(k.m300, 16, 0xFFFFFFFF, true);
        List<String> lines = Look.wrap(Texts.get(ctx, "d" + it.get(sel)), d, k.px(560));
        float dy = H - k.px(34) - (lines.size() - 1) * k.px(16 * 1.45f) - d.descent();
        for (String l : lines) { c.drawText(l, k.px(54), dy, d); dy += k.px(16 * 1.45f); }
        hints.clear();
        hints.add(new Look.Hint(Texts.get(ctx, "confirm"), this::go, new String[] {"a", "A"}));
        hints.add(new Look.Hint(Texts.get(ctx, "back"), () -> host.onPauseItem("resume"), new String[] {"b", "B"}));
        k.hints(c, hints, W - k.px(30), H - k.px(30));
    }

    private void go() { host.onPauseItem(items().get(sel)); }

    boolean onKey(int code) {
        int n = items().size();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN: sel = (sel + 1) % n; break;
            case KeyEvent.KEYCODE_DPAD_UP: sel = (sel - 1 + n) % n; break;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                go(); return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_MODE:
                host.onPauseItem("resume"); return true;
            default: return true;                                   /* nothing reaches the game while paused */
        }
        invalidate();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        for (Look.Hint h : hints) if (h.hit.contains(x, y)) { h.action.run(); return true; }
        for (int i = 0; i < hit.size(); i++) if (hit.get(i).contains(x, y)) { sel = i; invalidate(); go(); return true; }
        return true;
    }
}
