package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import io.github.belmantegu.ds.android.PerfLog;
import io.github.belmantegu.ds.core.SessionStats;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Statistics (the mockup's): the back button and the title, four tiles (play time, sessions, the last session's
 * average and 1% low fps) and the last session's frame-rate graph. The numbers are the design system's PerfLog:
 * the [perf] lines the runtime writes under the log tag UsfPerf every 2 s while the game runs.
 */
final class StatsView extends View {
    private final Look k;
    private final Runnable onClose;
    private final RectF backHit = new RectF();
    private final List<Look.Hint> hints = new ArrayList<>();

    StatsView(Context c, Runnable onClose) {
        super(c);
        k = Look.of(c);
        this.onClose = onClose;
        setVisibility(GONE);
        setClickable(true);
    }

    boolean isOpen() { return getVisibility() == VISIBLE; }
    void open() { setVisibility(VISIBLE); bringToFront(); invalidate(); }
    void close() { setVisibility(GONE); onClose.run(); }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float W = getWidth(), H = getHeight(), L = k.px(46);
        c.drawColor(0xF50A0708);
        RectF back = new RectF(L, k.px(28), L + k.px(52), k.px(80));
        backHit.set(back);
        k.plate(c, back, 0xFF231A1C);
        Paint arrow = k.text(k.m800, 24, 0xFFFFFFFF, false);
        arrow.setTextAlign(Paint.Align.CENTER);
        Look.centred(c, "‹", back.centerX() - arrow.measureText("‹") / 2, back.centerY(), arrow);
        Look.centred(c, Texts.get(ctx, "statsTitle"), back.right + k.px(20), back.centerY(), k.text(k.anton, 38, Look.FG, false));

        List<SessionStats.Session> hist = PerfLog.history(ctx);
        SessionStats.Session last = hist.isEmpty() ? null : hist.get(hist.size() - 1);
        long pt = PerfLog.playTime(ctx);
        String[] values = {String.format(Locale.ROOT, "%d h %02d", pt / 3600, pt / 60 % 60), String.valueOf(PerfLog.sessions(ctx)),
                last != null && last.hasFrames() ? String.format(Locale.ROOT, "%.1f", last.avg) : "—",
                last != null && last.hasFrames() ? String.format(Locale.ROOT, "%.1f", last.low) : "—"};
        String[] labels = {Texts.get(ctx, "playtime"), Texts.get(ctx, "sessions"), Texts.get(ctx, "avg"), Texts.get(ctx, "low")};
        int[] colors = {Look.FG, Look.FG, Look.OK, Look.WARN};
        float tw = (W - 2 * L - 3 * k.px(14)) / 4, ty = k.px(100), th = k.px(84);
        Paint big = k.text(k.anton, 34, Look.FG, false), small = k.text(k.barlow, 15, Look.DIM, false);
        for (int i = 0; i < 4; i++) {
            RectF t = new RectF(L + i * (tw + k.px(14)), ty, L + i * (tw + k.px(14)) + tw, ty + th);
            k.plate(c, t, 0xFF231A1C);
            big.setColor(colors[i]);
            c.drawText(values[i], t.left + k.px(18), t.top + k.px(48), big);
            c.drawText(labels[i], t.left + k.px(18), t.top + k.px(72), small);
        }
        float gy = ty + th + k.px(22);
        c.drawText(Texts.get(ctx, "fpsGraph"), L, gy, small);
        RectF g = new RectF(L, gy + k.px(10), W - L, Math.min(H - k.px(84), gy + k.px(170)));
        k.plate(c, g, 0xFF151012);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(k.px(1));
        line.setColor(0xFF3B3236);
        line.setPathEffect(new DashPathEffect(new float[] {k.px(6), k.px(6)}, 0));
        float y60 = g.bottom - (g.height() - k.px(20)) * 60 / 70f - k.px(10);
        c.drawLine(g.left, y60, g.right, y60, line);
        if (last != null && last.graph.length > 1) {
            Path p = new Path();
            for (int i = 0; i < last.graph.length; i++) {
                float x = g.left + k.px(10) + (g.width() - k.px(20)) * i / (last.graph.length - 1);
                float y = g.bottom - k.px(10) - (g.height() - k.px(20)) * Math.min(70, last.graph[i]) / 70f;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            fp.setStyle(Paint.Style.STROKE);
            fp.setStrokeWidth(k.px(3));
            fp.setColor(0xFFF7931E);
            c.drawPath(p, fp);
        } else {
            Paint e = k.text(k.m300, 16, Look.DIM, false);
            Look.centred(c, Texts.get(ctx, "noData"), g.left + k.px(20), g.centerY(), e);
        }
        hints.clear();
        hints.add(new Look.Hint(Texts.get(ctx, "back"), this::close, new String[] {"b", "B"}));
        k.hints(c, hints, W - k.px(30), H - k.px(30));
    }

    boolean onKey(int code) {
        if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_BACK
                || code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_ENTER) close();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        if (backHit.contains(x, y)) close();
        for (Look.Hint h : hints) if (h.hit.contains(x, y)) h.action.run();
        return true;
    }
}
