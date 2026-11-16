package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * The touch layout editor (Options, Controls, Button positions; the pause menu's BUTTON POSITIONS): the arcade
 * stick's controls (docs/mockups/touchpad.html: the lever on its gate, the eight red buttons, START / BACK / MENU)
 * with a dashed ring over the dimmed screen, dragged with a finger; RESET puts them back, CANCEL leaves,
 * SAVE writes them (TouchLayout: fractions of the screen) and the pad picks them up.
 */
final class EditorView extends View {
    interface Host { void onEditorClosed(boolean saved); }

    private static final String[] X = {"", "X", "Y", "RB", "LB", "A", "B", "RT", "LT", "", "", ""};

    private final Look k;
    private final Host host;
    private final float[][] pos = new float[TouchLayout.NAMES.length][];
    private int dragging = -1;
    private float grabX, grabY;
    private final RectF resetHit = new RectF(), cancelHit = new RectF(), saveHit = new RectF();

    EditorView(Context c, Host host) {
        super(c);
        k = Look.of(c);
        this.host = host;
        setVisibility(GONE);
        setClickable(true);
    }

    boolean isOpen() { return getVisibility() == VISIBLE; }

    void open() {
        setVisibility(VISIBLE);
        bringToFront();
        post(() -> { load(false); invalidate(); });
    }

    private void load(boolean defaults) {
        int w = getWidth(), h = getHeight();
        for (int i = 0; i < pos.length; i++)
            pos[i] = defaults ? TouchLayout.defaultPx(TouchLayout.NAMES[i], w, h) : TouchLayout.px(getContext(), TouchLayout.NAMES[i], w, h);
    }

    /** Gate 94 units, buttons 38 (the bezel), START / BACK / MENU about 30; the lever and buttons follow Controls size. */
    private float radius(int i) {
        float s = TouchLayout.scale(getContext()) / 100f;
        if (i == 0) return k.px(94) * s;
        if (i <= 8) return k.px(38) * s;
        return k.px(30);
    }

    private void close(boolean save) {
        if (save) TouchLayout.save(getContext(), pos, getWidth(), getHeight());
        setVisibility(GONE);
        host.onEditorClosed(save);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (pos[0] == null) return;
        Context ctx = getContext();
        float W = getWidth(), H = getHeight();
        c.drawColor(0x73000000);
        Paint dash = k.dashed(), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint label = k.text(k.m800, 15, 0xFFFFFFFF, true);
        Paint small = k.text(k.m800, 10, 0xD9FFFFFF, true);
        boolean letters = TouchLayout.letters(ctx);
        for (int i = 0; i < pos.length; i++) {
            float x = pos[i][0], y = pos[i][1], r = radius(i), sc = r / k.px(i == 0 ? 94 : 38);
            fill.setColor(0xFFFFFFFF);
            if (i == 0) {                                             /* the gate, the shaft, the bat top */
                fill.setShader(new RadialGradient(x, y, r, new int[] {0x6BEBEBE6, 0x6BEBEBE6, 0x52C8C8C4, 0x52C8C8C4, 0x38969696, 0x38969696},
                        new float[] {0, .46f, .47f, .62f, .63f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, fill);
                fill.setShader(null);
                fill.setColor(0xFFBFC3C8);
                c.drawCircle(x, y, k.px(7) * sc, fill);
                float br = k.px(38) * sc;
                fill.setShader(new RadialGradient(x - br * .28f, y - br * .4f, br * 1.4f, new int[] {0xFF8A8D93, 0xFF2A2B2F, 0xFF0B0B0D, 0xFF000000},
                        new float[] {0, .28f, .62f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, br, fill);
            } else if (i <= 8) {                                      /* the bezel and the red cap */
                fill.setShader(new RadialGradient(x, y, r, new int[] {0xFF5A0508, 0xFF5A0508, 0xFF3A0305, 0xFF3A0305},
                        new float[] {0, .64f, .65f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, fill);
                float cr = k.px(31) * sc;
                fill.setShader(new RadialGradient(x - cr * .2f, y - cr * .4f, cr * 1.3f, new int[] {0xFFFF8A84, 0xFFEE2A2E, 0xFFC4121A, 0xFF8E0A10},
                        new float[] {0, .26f, .6f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, cr, fill);
                label.setTextSize(k.px(15) * sc);
                Look.centred(c, TouchLayout.NAMES[i], x - label.measureText(TouchLayout.NAMES[i]) / 2, y - (letters ? k.px(5) * sc : 0), label);
                if (letters) { small.setTextSize(k.px(10) * sc); Look.centred(c, X[i], x - small.measureText(X[i]) / 2, y + k.px(9) * sc, small); }
            } else {                                                  /* the keys: grey START / BACK, red MENU */
                Paint kp = k.text(k.m800, 11, i == 11 ? 0xFFFFFFFF : 0xFF222222, false);
                kp.setLetterSpacing(0.06f);
                String n = TouchLayout.NAMES[i];
                float w = kp.measureText(n) + k.px(32);
                RectF kr = new RectF(x - w / 2, y - k.px(14), x + w / 2, y + k.px(14));
                fill.setShader(new LinearGradient(0, kr.top, 0, kr.bottom, i == 11 ? 0xFFE0262A : 0xFFF2F2EE, i == 11 ? 0xFF8A0B0E : 0xFFC9CAC6, Shader.TileMode.CLAMP));
                c.drawRoundRect(kr, k.px(14), k.px(14), fill);
                Look.centred(c, n, kr.left + k.px(16), y, kp);
                fill.setShader(null);
                c.drawRoundRect(new RectF(kr.left - k.px(4), kr.top - k.px(4), kr.right + k.px(4), kr.bottom + k.px(4)), k.px(18), k.px(18), dash);
                continue;
            }
            c.drawCircle(x, y, r + k.px(3), dash);
        }
        // the banner and the bar
        Paint bp = k.text(k.m800, 18, 0xFFFFFFFF, false);
        bp.setLetterSpacing(0.04f);
        String banner = Texts.get(ctx, "drag").toUpperCase();
        float bw = bp.measureText(banner) + k.px(44);
        RectF br = new RectF(W / 2 - bw / 2, k.px(120), W / 2 + bw / 2, k.px(120 + 38));
        k.plate(c, br, Look.PLATE);
        Look.centred(c, banner, br.left + k.px(22), br.centerY(), bp);
        Paint btn = k.text(k.m800, 16, 0xFFFFFFFF, false);
        String[] names = {Texts.get(ctx, "reset").toUpperCase(), Texts.get(ctx, "cancel").toUpperCase(), Texts.get(ctx, "save").toUpperCase()};
        RectF[] hits = {resetHit, cancelHit, saveHit};
        float total = 0;
        for (String n : names) total += btn.measureText(n) + k.px(44);
        total += k.px(24);
        float x = W / 2 - total / 2, top = H - k.px(22) - k.px(38);
        for (int i = 0; i < 3; i++) {
            float w = btn.measureText(names[i]) + k.px(44);
            hits[i].set(x, top, x + w, top + k.px(38));
            if (i == 2) {
                Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
                g.setShader(new LinearGradient(x, 0, x + w, 0, 0xFFC8141A, 0xFF8A0B0E, Shader.TileMode.CLAMP));
                c.drawRoundRect(hits[i], k.px(Look.R), k.px(Look.R), g);
            } else k.plate(c, hits[i], Look.PLATE);
            Look.centred(c, names[i], x + k.px(22), hits[i].centerY(), btn);
            x += w + k.px(12);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                dragging = -1;
                float best = Float.MAX_VALUE;
                for (int i = 0; i < pos.length; i++) {
                    float d = (float) Math.hypot(x - pos[i][0], y - pos[i][1]);
                    if (d < radius(i) * 1.3f && d < best) { best = d; dragging = i; }
                }
                if (dragging >= 0) { grabX = x - pos[dragging][0]; grabY = y - pos[dragging][1]; }
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (dragging >= 0) {
                    float r = radius(dragging);
                    pos[dragging][0] = Math.max(r, Math.min(getWidth() - r, x - grabX));
                    pos[dragging][1] = Math.max(r, Math.min(getHeight() - r, y - grabY));
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging < 0) {
                    if (resetHit.contains(x, y)) { load(true); invalidate(); }
                    else if (cancelHit.contains(x, y)) close(false);
                    else if (saveHit.contains(x, y)) close(true);
                }
                dragging = -1;
                return true;
            default: return true;
        }
    }

    boolean onKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE: case KeyEvent.KEYCODE_BACK: close(false); return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_ENTER: close(true); return true;
            case KeyEvent.KEYCODE_BUTTON_X: load(true); invalidate(); return true;
            default: return true;
        }
    }
}
