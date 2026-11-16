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
 * Options in the game's own style (the mockup's): OPTIONS in brush letters at the top right, the LB / RB tabs, the rows
 * LABEL ..... VALUE with the selected one on the red brush and ◀ ▶ around its value, the row's description at the
 * bottom and the hint pill. The launcher's form has GAME, CONTROLS and ABOUT; the in-game form (inGame) only the rows
 * that apply while playing, and a RESTART badge on a changed restart-only row.
 */
final class OptionsView extends View {
    interface Host {
        void onAction(String key);         /* edit, reset, folder, backup, restore, diag */
        void onChanged(String key);        /* a value changed (applied at once where it can be) */
        void onClose();
        String external(String key);       /* the text of an info row (version, saves) */
        String started(String key);        /* in game: the restart-only value the game started with, or null */
    }

    private final Look k;
    private final Host host;
    private final boolean inGame;
    private final List<Settings.Tab> tabs;
    private int tab, row;
    private final List<RectF> rowHit = new ArrayList<>(), tabHit = new ArrayList<>();
    private final RectF lbHit = new RectF(), rbHit = new RectF(), leftArrow = new RectF();
    private final List<Look.Hint> hints = new ArrayList<>();

    OptionsView(Context c, boolean inGame, Host host) {
        super(c);
        this.k = Look.of(c);
        this.host = host;
        this.inGame = inGame;
        this.tabs = Settings.tabs(inGame);
        setVisibility(GONE);
        setClickable(true);
    }

    boolean isOpen() { return getVisibility() == VISIBLE; }

    void open() { tab = 0; row = 0; setVisibility(VISIBLE); bringToFront(); invalidate(); }

    void close() { setVisibility(GONE); host.onClose(); }

    private Settings.Row current() { return tabs.get(tab).rows.get(row); }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float W = getWidth(), H = getHeight();
        Paint sh = new Paint();
        sh.setShader(new LinearGradient(0, 0, W, 0, new int[] {0xE0080405, 0xB3080405, 0x59080405}, new float[] {0, .55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, sh);
        k.title(c, Texts.get(ctx, "optTitle"), W - k.px(40), k.px(14));

        // tabs: LB, names, RB
        Paint tp = k.text(k.m800, 19, 0xFFFFFFFF, false);
        float x = k.px(46), cy = k.px(34 + 18);
        lbHit.set(x - k.px(8), cy - k.px(20), x + k.px(42), cy + k.px(20));
        x += k.glyph(c, "lb", "LB", x, cy) + k.px(22);
        tabHit.clear();
        for (int i = 0; i < tabs.size(); i++) {
            String name = Texts.get(ctx, tabs.get(i).key).toUpperCase();
            tp.setAlpha(i == tab ? 255 : 115);
            Look.centred(c, name, x, cy, tp);
            float w = tp.measureText(name);
            if (i == tab) {
                Paint ul = new Paint();
                ul.setColor(0xFFC8141A);
                c.drawRect(x, cy + k.px(14), x + w, cy + k.px(17), ul);
            }
            tabHit.add(new RectF(x - k.px(8), cy - k.px(20), x + w + k.px(8), cy + k.px(20)));
            x += w + k.px(22);
        }
        rbHit.set(x - k.px(8), cy - k.px(20), x + k.px(42), cy + k.px(20));
        k.glyph(c, "lb", "RB", x, cy);

        // rows
        List<Settings.Row> rows = tabs.get(tab).rows;
        Paint lp = k.text(k.m800, 22, 0xFFFFFFFF, true), arrow = k.text(k.m800, 18, Look.FOCUS, true);
        Paint badge = k.text(k.m800, 11, 0xFFFFFFFF, false);
        badge.setLetterSpacing(0.06f);
        float left = k.px(46), right = left + k.px(620), top = k.px(96);
        rowHit.clear();
        for (int i = 0; i < rows.size(); i++) {
            Settings.Row r = rows.get(i);
            float y = top + i * k.px(42), mid = y + k.px(20);
            rowHit.add(new RectF(0, y, right + k.px(60), y + k.px(40)));
            if (i == row) k.brush(c, new RectF(left - k.px(60), y - k.px(5), right + k.px(90), y + k.px(45)));
            lp.setAlpha(r.type == Settings.Type.INFO ? 140 : 255);
            String label = r.label(ctx).toUpperCase();
            Look.centred(c, label, left + k.px(8), mid, lp);
            String started = inGame && r.restart ? host.started(r.key) : null;
            if (started != null && !started.equals(Settings.get(ctx, r.key))) {      /* RESTART badge */
                String bt = Texts.get(ctx, "restartBadge");
                float bx = left + k.px(8) + lp.measureText(label) + k.px(10), bw = badge.measureText(bt) + k.px(16);
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(0xFFC8141A);
                c.drawRoundRect(new RectF(bx, mid - k.px(9), bx + bw, mid + k.px(9)), k.px(9), k.px(9), bg);
                Look.centred(c, bt, bx + k.px(8), mid, badge);
            }
            String v = Settings.shown(ctx, r, host.external(r.key));
            float vw = lp.measureText(v), vx = right - k.px(8) - vw;
            Look.centred(c, v, vx, mid, lp);
            if (i == row && r.type != Settings.Type.INFO) {
                float ax = vx - k.px(12 + 12);
                k.triangle(c, ax, mid, -1, arrow);
                k.triangle(c, right - k.px(8) + k.px(12), mid, 1, arrow);
                leftArrow.set(ax - k.px(14), y, vx - k.px(4), y + k.px(40));
            }
        }

        Paint d = k.text(k.m300, 16, 0xFFFFFFFF, true);
        List<String> lines = Look.wrap(current().sub(ctx), d, k.px(560));
        float dy = H - k.px(34) - (lines.size() - 1) * k.px(16 * 1.45f) - d.descent();
        for (String l : lines) { c.drawText(l, k.px(54), dy, d); dy += k.px(16 * 1.45f); }

        hints.clear();
        hints.add(new Look.Hint(Texts.get(ctx, "confirm"), () -> step(1), new String[] {"a", "A"}));
        hints.add(new Look.Hint(Texts.get(ctx, "back"), this::close, new String[] {"b", "B"}));
        hints.add(new Look.Hint(Texts.get(ctx, "tab"), () -> switchTab(1), new String[] {"lb", "LB"}, new String[] {"lb", "RB"}));
        k.hints(c, hints, W - k.px(30), H - k.px(30));
    }

    private void switchTab(int d) {
        tab = (tab + d + tabs.size()) % tabs.size();
        row = 0;
        invalidate();
    }

    /** A or Enter or a tap on the selected row: change the value or run the action. */
    private void step(int d) {
        Settings.Row r = current();
        if (r.type == Settings.Type.ACTION) { host.onAction(r.key); return; }
        if (Settings.step(getContext(), r, d)) host.onChanged(r.key);
        invalidate();
    }

    boolean onKey(int code) {
        int n = tabs.get(tab).rows.size();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN: row = (row + 1) % n; break;
            case KeyEvent.KEYCODE_DPAD_UP: row = (row - 1 + n) % n; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: step(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: if (current().type != Settings.Type.ACTION) step(-1); return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                step(1); return true;
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_Q: switchTab(-1); return true;
            case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_E: case KeyEvent.KEYCODE_TAB: switchTab(1); return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE: case KeyEvent.KEYCODE_BACK: close(); return true;
            default: return false;
        }
        invalidate();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        for (Look.Hint h : hints) if (h.hit.contains(x, y)) { h.action.run(); return true; }
        if (lbHit.contains(x, y)) { switchTab(-1); return true; }
        if (rbHit.contains(x, y)) { switchTab(1); return true; }
        for (int i = 0; i < tabHit.size(); i++) if (tabHit.get(i).contains(x, y)) { tab = i; row = 0; invalidate(); return true; }
        for (int i = 0; i < rowHit.size(); i++) {
            if (!rowHit.get(i).contains(x, y)) continue;
            if (i == row) step(leftArrow.contains(x, y) ? -1 : 1);   /* the ◀ goes back, anything else forward */
            else { row = i; invalidate(); }
            return true;
        }
        return true;
    }
}
