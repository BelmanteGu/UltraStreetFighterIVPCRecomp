package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.SparseArray;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

/**
 * Touch controls over the game, in the colours of its HUD: a stick on the left (8 directions), the six attack
 * buttons on the right (LP MP HP over LK MK HK, as the arcade panel), START and BACK at the top. Each button is a
 * key the runtime already maps for player 1 (arrows, U I O / J K L, Enter, Escape), sent through SDL.
 */
final class TouchPad extends View {
    private static final int[] ATTACK_KEYS = {KeyEvent.KEYCODE_U, KeyEvent.KEYCODE_I, KeyEvent.KEYCODE_O,
                                               KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_L};
    private static final String[] ATTACK_NAMES = {"LP", "MP", "HP", "LK", "MK", "HK"};
    /* the Xbox button each one is (the game's hints show Xbox buttons), with the controller's colours */
    private static final String[] PAD_NAMES = {"X", "Y", "RB", "A", "B", "RT"};
    private static final int[] PAD_COLORS = {Color.rgb(0x2E, 0x6D, 0xE0), Color.rgb(0xE8, 0xB4, 0x10), Color.rgb(0xB8, 0xBA, 0xC0),
                                             Color.rgb(0x2E, 0xA0, 0x3C), Color.rgb(0xD0, 0x22, 0x22), Color.rgb(0xB8, 0xBA, 0xC0)};
    private static final int[] DIR_KEYS = {KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
            label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] bx = new float[8], by = new float[8];   /* 6 attacks, start, back */
    private float br, sx, sy, sr;                                   /* button radius, stick centre and radius */
    private final SparseArray<Integer> owner = new SparseArray<>();  /* pointer -> button index (-1 stick) */
    private final boolean[] down = new boolean[8], dir = new boolean[4];
    private float knobX, knobY;

    TouchPad(Context ctx) {
        super(ctx);
        ring.setStyle(Paint.Style.STROKE);
        label.setColor(Color.WHITE);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
        label.setShadowLayer(4, 1, 2, Color.BLACK);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float u = Math.min(w, h) / 9f;
        br = u * 0.62f;
        sr = u * 1.55f; sx = u * 2.1f; sy = h - u * 2.2f; knobX = sx; knobY = sy;
        float gx = w - u * 4.4f, gy = h - u * 3.0f;
        for (int i = 0; i < 6; i++) { bx[i] = gx + (i % 3) * u * 1.45f + (i / 3) * u * 0.25f; by[i] = gy + (i / 3) * u * 1.45f; }
        bx[6] = w / 2f + u * 1.2f; by[6] = u * 0.75f;      /* START */
        bx[7] = w / 2f - u * 1.2f; by[7] = u * 0.75f;      /* BACK */
        label.setTextSize(u * 0.36f);
        ring.setStrokeWidth(u * 0.06f);
    }

    @Override
    protected void onDraw(Canvas c) {
        /* the stick: a dark base with a silver ring, the knob in the HUD's orange */
        fill.setShader(null);
        fill.setColor(Color.argb(90, 0, 0, 0));
        c.drawCircle(sx, sy, sr, fill);
        ring.setColor(Color.argb(150, 0xC9, 0xCC, 0xD2));
        c.drawCircle(sx, sy, sr, ring);
        fill.setShader(new RadialGradient(knobX, knobY, sr * 0.45f, Color.argb(220, 0xF0, 0x7A, 0x1E), Color.argb(200, 0xC8, 0x1E, 0x12), Shader.TileMode.CLAMP));
        c.drawCircle(knobX, knobY, sr * 0.42f, fill);
        for (int i = 0; i < 8; i++) {
            boolean small = i >= 6;
            float r = small ? br * 0.62f : br;
            int top = i < 3 ? Color.rgb(0x3A, 0x8E, 0xF0) : i < 6 ? Color.rgb(0xF0, 0x7A, 0x1E) : Color.rgb(0x9A, 0x9C, 0xA2);
            int alpha = down[i] ? 235 : 120;
            fill.setShader(new RadialGradient(bx[i], by[i] - r * 0.3f, r * 1.2f,
                    Color.argb(alpha, Color.red(top), Color.green(top), Color.blue(top)), Color.argb(alpha, 10, 10, 14), Shader.TileMode.CLAMP));
            c.drawCircle(bx[i], by[i], r, fill);
            ring.setColor(Color.argb(down[i] ? 255 : 160, 0xC9, 0xCC, 0xD2));
            c.drawCircle(bx[i], by[i], r, ring);
            String t = i < 6 ? ATTACK_NAMES[i] : i == 6 ? "START" : "BACK";
            float ts = label.getTextSize();
            if (small) label.setTextSize(ts * 0.6f);
            c.drawText(t, bx[i], by[i] + (i < 6 ? -r * 0.08f : label.getTextSize() * 0.35f), label);
            if (small) label.setTextSize(ts);
            if (i < 6) {                                       /* the Xbox button, small, under the name */
                label.setTextSize(ts * 0.62f);
                label.setColor(PAD_COLORS[i]);
                c.drawText(PAD_NAMES[i], bx[i], by[i] + r * 0.55f, label);
                label.setColor(Color.WHITE);
                label.setTextSize(ts);
            }
        }
    }

    private int hit(float x, float y) {
        if (Math.hypot(x - sx, y - sy) < sr * 1.4f) return -1;
        for (int i = 0; i < 8; i++) if (Math.hypot(x - bx[i], y - by[i]) < (i >= 6 ? br * 0.8f : br * 1.15f)) return i;
        return -2;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            int b = hit(e.getX(idx), e.getY(idx));
            if (b == -2) return true;
            owner.put(e.getPointerId(idx), b);
            if (b >= 0) press(b, true); else stick(e.getX(idx), e.getY(idx));
        } else if (act == MotionEvent.ACTION_MOVE) {
            for (int p = 0; p < e.getPointerCount(); p++) {
                Integer b = owner.get(e.getPointerId(p));
                if (b != null && b == -1) stick(e.getX(p), e.getY(p));
            }
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) {
            int count = act == MotionEvent.ACTION_CANCEL ? e.getPointerCount() : 1;
            for (int k = 0; k < count; k++) {
                int p = act == MotionEvent.ACTION_CANCEL ? k : idx;
                Integer b = owner.get(e.getPointerId(p));
                owner.remove(e.getPointerId(p));
                if (b == null) continue;
                if (b >= 0) press(b, false); else { knobX = sx; knobY = sy; setDir(false, false, false, false); }
            }
        }
        invalidate();
        return true;
    }

    private void press(int b, boolean on) {
        if (down[b] == on) return;
        down[b] = on;
        int key = b < 6 ? ATTACK_KEYS[b] : b == 6 ? KeyEvent.KEYCODE_ENTER : KeyEvent.KEYCODE_ESCAPE;
        if (on) SDLActivity.onNativeKeyDown(key); else SDLActivity.onNativeKeyUp(key);
        if (on) performHapticFeedback(HAPTIC_FEEDBACK_ENABLED);
    }

    private void stick(float x, float y) {
        float dx = x - sx, dy = y - sy, d = (float) Math.hypot(dx, dy), max = sr * 0.6f;
        if (d > max) { dx *= max / d; dy *= max / d; }
        knobX = sx + dx; knobY = sy + dy;
        float dead = sr * 0.22f;
        setDir(dy < -dead, dy > dead, dx < -dead, dx > dead);
    }

    private void setDir(boolean up, boolean dn, boolean lf, boolean rt) {
        boolean[] want = {up, dn, lf, rt};
        for (int i = 0; i < 4; i++)
            if (want[i] != dir[i]) {
                dir[i] = want[i];
                if (want[i]) SDLActivity.onNativeKeyDown(DIR_KEYS[i]); else SDLActivity.onNativeKeyUp(DIR_KEYS[i]);
            }
    }
}
