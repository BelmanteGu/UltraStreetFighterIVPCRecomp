package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The home screen over the background (docs/mockups/launcher.html, "Launcher"): the logo, the PROJETO BELMANTE box
 * above the status plate on the left, the menu in the game's style on the right with the item's description under
 * it, the CONFIRM / BACK pill and the version. Selection 0 is the creator box, 1..5 the menu.
 */
final class HomeView extends View {
    interface Listener {
        void onItem(String key);     /* "creator", "play", "options", "stats", "files", "quit" */
        void onBack();
    }

    static final String[] ITEMS = {"play", "options", "stats", "files", "quit"};

    private final Look k;
    private final Listener listener;
    private final Bitmap logo, creator;
    private int sel = 1;
    private boolean ready;
    private String meta = "", busy;
    private float progress = -1;
    private String version = "";
    private final RectF[] itemHit = new RectF[ITEMS.length];
    private final RectF creatorHit = new RectF();
    private final List<Look.Hint> hints = new ArrayList<>();

    HomeView(Context c, Listener listener) {
        super(c);
        this.k = Look.of(c);
        this.listener = listener;
        logo = asset(c, "launcher/logo.png");
        creator = asset(c, "channels/belmante.jpg");
        for (int i = 0; i < itemHit.length; i++) itemHit[i] = new RectF();
        setFocusable(false);
    }

    private static Bitmap asset(Context c, String path) {
        try (InputStream in = c.getAssets().open(path)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    void setState(boolean ready, String meta) { this.ready = ready; this.meta = meta; busy = null; invalidate(); }
    void setBusy(String title, float progress) { busy = title; this.progress = progress; invalidate(); }
    void setVersion(String v) { version = v; invalidate(); }
    int selected() { return sel; }
    void select(int i) { sel = Math.max(0, Math.min(ITEMS.length, i)); invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float W = getWidth(), H = getHeight();
        // the shade over the background (dark on the left and right, and at the bottom)
        Paint sh = new Paint();
        sh.setShader(new LinearGradient(0, 0, W, 0, new int[] {0xC70A0506, 0x730A0506, 0x0D0A0506, 0x590A0506, 0xCC0A0506},
                new float[] {0, .34f, .55f, .78f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, sh);
        sh.setShader(new LinearGradient(0, H, 0, H * .74f, 0xBF080405, 0x00080405, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, sh);

        if (logo != null) {                                               /* contain, left-top, in 470 x 290 */
            float bw = k.px(470), bh = k.px(290), s = Math.min(bw / logo.getWidth(), bh / logo.getHeight());
            RectF r = new RectF(k.px(44), k.px(30), k.px(44) + logo.getWidth() * s, k.px(30) + logo.getHeight() * s);
            c.drawBitmap(logo, null, r, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        }

        // the status plate, then the creator box above it
        float left = k.px(46), statusH = k.px(44), statusTop = H - k.px(30) - statusH;
        Paint b = k.text(k.barlow, 21, Look.FG, false), s = k.text(k.barlow, 16, Look.DIM, false);
        String title = busy != null ? busy : Texts.get(ctx, ready ? "ready" : "missing");
        String line = busy != null ? "" : ready ? meta : Texts.get(ctx, "metaMissing");
        float sw = k.px(12 + 26 + 12) + b.measureText(title) + (line.isEmpty() ? 0 : k.px(12) + s.measureText(line)) + k.px(22);
        RectF st = new RectF(left, statusTop, left + sw, statusTop + statusH);
        k.plate(c, st, Look.PLATE);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(k.px(2.5f));
        int ic = busy != null ? Look.FOCUS : ready ? Look.OK : Look.WARN;
        ring.setColor(ic);
        float cx = left + k.px(12 + 13), cy = st.centerY();
        c.drawCircle(cx, cy, k.px(12), ring);
        Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);                    /* the mark drawn, not a font glyph */
        mark.setStyle(Paint.Style.STROKE);
        mark.setStrokeWidth(k.px(2.2f));
        mark.setStrokeCap(Paint.Cap.ROUND);
        mark.setStrokeJoin(Paint.Join.ROUND);
        mark.setColor(ic);
        android.graphics.Path mp = new android.graphics.Path();
        if (busy != null) { for (int d = -1; d <= 1; d++) c.drawPoint(cx + d * k.px(4.5f), cy, mark); }
        else if (ready) { mp.moveTo(cx - k.px(5), cy); mp.lineTo(cx - k.px(1.5f), cy + k.px(3.8f)); mp.lineTo(cx + k.px(5.5f), cy - k.px(4)); c.drawPath(mp, mark); }
        else { c.drawLine(cx, cy - k.px(5), cx, cy + k.px(1.5f), mark); c.drawPoint(cx, cy + k.px(5), mark); }
        float tx = left + k.px(12 + 26 + 12);
        Look.centred(c, title, tx, cy, b);
        if (!line.isEmpty()) Look.centred(c, line, tx + b.measureText(title) + k.px(12), cy, s);
        if (busy != null && progress >= 0) {                              /* the import's progress, under the text */
            Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
            bar.setColor(0x33FFFFFF);
            RectF pr = new RectF(tx, st.bottom - k.px(9), st.right - k.px(22), st.bottom - k.px(6));
            c.drawRoundRect(pr, k.px(2), k.px(2), bar);
            bar.setColor(Look.FOCUS);
            c.drawRoundRect(new RectF(pr.left, pr.top, pr.left + pr.width() * Math.min(1, progress), pr.bottom), k.px(2), k.px(2), bar);
        }

        Paint ct = k.text(k.anton, 26, Look.FG, false);
        ct.setLetterSpacing(0.06f);
        Paint cs = k.text(k.barlow, 13, Look.DIM, false);
        String chan = Texts.get(ctx, "channel");
        float cw = k.px(10 + 56 + 14) + Math.max(ct.measureText("PROJETO BELMANTE"), k.px(26) + cs.measureText(chan)) + k.px(22);
        RectF cr = new RectF(left, st.top - k.px(12) - k.px(76), left + cw, st.top - k.px(12));
        creatorHit.set(cr);
        c.save();
        if (sel == 0) c.scale(1.03f, 1.03f, cr.left, cr.centerY());
        k.plate(c, cr, Look.PLATE);
        if (sel == 0) {
            Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
            f.setStyle(Paint.Style.STROKE);
            f.setStrokeWidth(k.px(2));
            f.setColor(Look.FOCUS);
            c.drawRoundRect(cr, k.px(Look.R), k.px(Look.R), f);
        }
        RectF img = new RectF(cr.left + k.px(10), cr.top + k.px(10), cr.left + k.px(66), cr.top + k.px(66));
        if (creator != null) {
            Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            BitmapShader bs = new BitmapShader(creator, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setRectToRect(new RectF(0, 0, creator.getWidth(), creator.getHeight()), img, Matrix.ScaleToFit.FILL);
            bs.setLocalMatrix(m);
            ip.setShader(bs);
            c.drawRoundRect(img, k.px(Look.R - 8), k.px(Look.R - 8), ip);
        }
        float tx2 = img.right + k.px(14);
        c.drawText("PROJETO BELMANTE", tx2, cr.top + k.px(10 + 30), ct);
        RectF yt = new RectF(tx2, cr.top + k.px(50), tx2 + k.px(20), cr.top + k.px(64));
        Paint yp = new Paint(Paint.ANTI_ALIAS_FLAG);
        yp.setColor(0xFFFF0033);
        c.drawRoundRect(yt, k.px(4), k.px(4), yp);
        yp.setColor(0xFFFFFFFF);
        android.graphics.Path tri = new android.graphics.Path();
        tri.moveTo(yt.left + k.px(8), yt.top + k.px(4));
        tri.lineTo(yt.left + k.px(13), yt.centerY());
        tri.lineTo(yt.left + k.px(8), yt.bottom - k.px(4));
        tri.close();
        c.drawPath(tri, yp);
        Look.centred(c, chan, yt.right + k.px(6), yt.centerY(), cs);
        c.restore();

        // the menu, right-anchored, in the game's style
        float mr = W - k.px(30), ml = mr - k.px(330), top = k.px(58);
        Paint it = k.text(k.m800, 30, 0xFFFFFFFF, true);
        it.setLetterSpacing(0.01f);
        Paint hint = k.text(k.m500, 15, 0xFFDDDDDD, true);
        for (int i = 0; i < ITEMS.length; i++) {
            float y = top + i * k.px(50);
            itemHit[i].set(ml - k.px(20), y, W, y + k.px(46));
            if (sel == i + 1) k.brush(c, new RectF(ml - k.px(70), y - k.px(3), mr + k.px(60), y + k.px(49)));
            String label = Texts.get(ctx, ITEMS[i]);
            it.setAlpha(ITEMS[i].equals("play") && !ready ? 128 : 255);
            Look.centred(c, label, ml + k.px(8), y + k.px(23), it);
            float hx = ml + k.px(8) + it.measureText(label) + k.px(12);
            if (ITEMS[i].equals("files") && hx + hint.measureText(".zip") < W - k.px(16)) Look.centred(c, ".zip", hx, y + k.px(25), hint);
        }
        Paint d = k.text(k.m300, 16, 0xFFFFFFFF, true);
        String desc = Texts.get(ctx, sel == 0 ? "dcreator" : "d" + ITEMS[sel - 1]);
        float dy = k.px(332) - d.ascent();
        for (String l : Look.wrap(desc, d, k.px(330))) { c.drawText(l, ml, dy, d); dy += k.px(16 * 1.45f); }

        hints.clear();
        hints.add(new Look.Hint(Texts.get(ctx, "confirm"), () -> activate(), new String[] {"a", "A"}));
        hints.add(new Look.Hint(Texts.get(ctx, "back"), listener::onBack, new String[] {"b", "B"}));
        k.hints(c, hints, W - k.px(30), H - k.px(30));

        Paint vp = k.text(k.barlow, 17, Look.FG, false);
        float vw = vp.measureText(version) + k.px(32);
        RectF vr = new RectF(W - k.px(30) - vw, k.px(16), W - k.px(30), k.px(16 + 38));
        k.plate(c, vr, Look.PLATE);
        Look.centred(c, version, vr.left + k.px(16), vr.centerY(), vp);
    }

    void activate() { listener.onItem(sel == 0 ? "creator" : ITEMS[sel - 1]); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        for (Look.Hint h : hints) if (h.hit.contains(x, y)) { h.action.run(); return true; }
        if (creatorHit.contains(x, y)) { select(0); activate(); return true; }
        for (int i = 0; i < itemHit.length; i++) if (itemHit[i].contains(x, y)) { select(i + 1); activate(); return true; }
        return true;
    }
}
