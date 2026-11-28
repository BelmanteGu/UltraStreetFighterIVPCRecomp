/* The achievement toast: "Conquista desbloqueada" / "Achievement unlocked" + the name, at the top centre, ~4 s.
 *
 * What it does: steam_stats.c queues a toast at the game's StoreStats (ach_toast_push, any thread); before each
 * Present, dxb_toast_draw puts it over the game's picture. The panel is drawn on the CPU once per toast, at the
 * back buffer's own scale (its height ~8.5% of the screen's): a dark panel with a thin gold edge, the icon (the
 * achievement pack's decoded copy <data>/achievements/icons/<sha1>.ppm, when present) and two lines of text in the
 * game's fonts when the user generated them (<data>/fonts/FOT-RodinNTLG_Pro_M.ttf for the header,
 * FOT-RodinNTLG_Pro_B.ttf for the name; tools/font_extract.py), else the built-in font. It goes into one off-screen
 * DXVK surface, which StretchRect copies 1:1 onto the back buffer each frame (sliding in from the top edge during
 * 0.25 s, out during the last 0.25 s); toasts that arrive together are shown one after another.
 * Why this way: StretchRect touches none of the game's render states (a blended quad would need a state block
 * around the game's frame); the panel is opaque, so it needs no read-back of the picture.
 * Cost: one atomic read per frame when no toast is shown or queued.
 * What it does not do: transparency or rounded corners (StretchRect copies opaque rectangles), sound.
 */
#include <math.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "d3d9.h"
#include "dxvk_bridge.h"
#include "font.h"
#include "../ach.h"

extern char g_data_dir[1024];
uint32_t usf_ms(void);

#define SHOW_MS 4000u
#define SLIDE_MS 250u
#define QMAX 8

typedef struct { char header[64], title[192], icon[1400]; } Toast;
static Toast q[QMAX], cur;
static int qn;
static atomic_int busy;                     /* queued + shown: the per-frame test */
static pthread_mutex_t mu = PTHREAD_MUTEX_INITIALIZER;

void ach_toast_push(const char *header, const char *title, const char *icon_ppm) {
    pthread_mutex_lock(&mu);
    if (qn < QMAX) {
        Toast *t = &q[qn++];
        snprintf(t->header, sizeof t->header, "%s", header ? header : "");
        snprintf(t->title, sizeof t->title, "%s", title ? title : "");
        snprintf(t->icon, sizeof t->icon, "%s", icon_ppm ? icon_ppm : "");
        atomic_fetch_add(&busy, 1);
    }
    pthread_mutex_unlock(&mu);
    fprintf(stderr, "usf: toast: %s: %s\n", header, title);
}

/* ---- the panel picture ---- */
static uint8_t *read_ppm(const char *path, int *w, int *h) {   /* binary P6, 8 bits; BGRA out */
    FILE *f = path[0] ? fopen(path, "rb") : NULL;
    if (!f) return NULL;
    int mx = 0;
    uint8_t *out = NULL;
    if (fscanf(f, "P6 %d %d %d", w, h, &mx) == 3 && mx == 255 && *w > 0 && *h > 0 && *w <= 512 && *h <= 512 && fgetc(f) != EOF) {
        size_t n = (size_t)*w * (size_t)*h;
        uint8_t *rgb = malloc(n * 3);
        out = malloc(n * 4);
        if (rgb && out && fread(rgb, 3, n, f) == n)
            for (size_t i = 0; i < n; i++) { out[4 * i] = rgb[3 * i + 2]; out[4 * i + 1] = rgb[3 * i + 1]; out[4 * i + 2] = rgb[3 * i]; out[4 * i + 3] = 255; }
        else { free(out); out = NULL; }
        free(rgb);
    }
    fclose(f);
    return out;
}
static void fill(uint8_t *img, int w, int x0, int y0, int x1, int y1, uint32_t rgb) {
    for (int y = y0; y < y1; y++)
        for (int x = x0; x < x1; x++) {
            uint8_t *p = img + ((size_t)y * (size_t)w + (size_t)x) * 4;
            p[0] = (uint8_t)(rgb & 0xFF); p[1] = (uint8_t)(rgb >> 8 & 0xFF); p[2] = (uint8_t)(rgb >> 16 & 0xFF); p[3] = 255;
        }
}
static Font *font_hdr, *font_title;
static void load_fonts(void) {
    static int done;
    if (done) return;
    done = 1;
    char p[1200];
    snprintf(p, sizeof p, "%s/fonts/FOT-RodinNTLG_Pro_B.ttf", g_data_dir);
    font_title = font_load(p);
    snprintf(p, sizeof p, "%s/fonts/FOT-RodinNTLG_Pro_M.ttf", g_data_dir);
    font_hdr = font_load(p);
    if (!font_hdr) font_hdr = font_title;
    if (!font_title) font_title = font_hdr;
    fprintf(stderr, "usf: toast: %s\n", font_title ? "the game's fonts (<data>/fonts)" : "the built-in font");
}
/* the panel for `t` at a back buffer `bh` lines high (width at most `maxw`); BGRA, *pw x *ph */
static uint8_t *render(const Toast *t, int bh, int maxw, int *pw, int *ph) {
    load_fonts();
    int h = (int)lroundf((float)bh * 0.085f);
    if (h < 40) h = 40;
    if (h > 200) h = 200;
    float pad = (float)h * 0.14f, hpx = (float)h * 0.25f, tpx = (float)h * 0.31f;
    int iw = 0, ih = 0, isz = h - 2 * (int)pad;
    uint8_t *icon = read_ppm(t->icon, &iw, &ih);
    int tx = (int)pad + 4 + (icon ? isz + (int)pad : 0);
    char title[192];
    snprintf(title, sizeof title, "%s", t->title);
    int wh = font_draw(font_hdr, t->header, hpx, NULL, 0, 0, 0, 0, 0);
    int wt = font_draw(font_title, title, tpx, NULL, 0, 0, 0, 0, 0);
    int maxtext = maxw - tx - (int)(pad * 1.6f);
    while (wt > maxtext && strlen(title) > 4) {         /* too long: cut at a character and add "..." */
        size_t n = strlen(title) - 4;
        while (n > 0 && ((uint8_t)title[n] & 0xC0) == 0x80) n--;
        title[n] = 0;
        strcat(title, "...");
        wt = font_draw(font_title, title, tpx, NULL, 0, 0, 0, 0, 0);
    }
    int w = tx + (wh > wt ? wh : wt) + (int)(pad * 1.6f);
    if (w < h * 3) w = h * 3;
    if (w > maxw) w = maxw;
    uint8_t *img = malloc((size_t)w * (size_t)h * 4);
    if (!img) { free(icon); return NULL; }
    for (int y = 0; y < h; y++) {                       /* a dark panel, lighter at the top */
        int v = 0x2A - (0x2A - 0x16) * y / h;
        fill(img, w, 0, y, w, y + 1, (uint32_t)(v << 16 | v << 8 | (v + 6)));
    }
    uint32_t edge = 0xD9A93A;
    fill(img, w, 0, 0, w, 1, edge); fill(img, w, 0, h - 1, w, h, edge);
    fill(img, w, 0, 0, 1, h, edge); fill(img, w, w - 1, 0, w, h, edge);
    fill(img, w, 1, 1, 4, h - 1, edge);                 /* the accent bar on the left */
    if (icon) {                                         /* the icon, bilinear into a square */
        int ox = (int)pad + 4, oy = (h - isz) / 2;
        for (int y = 0; y < isz; y++)
            for (int x = 0; x < isz; x++) {
                float sx = ((float)x + 0.5f) * (float)iw / (float)isz - 0.5f, sy = ((float)y + 0.5f) * (float)ih / (float)isz - 0.5f;
                int x0 = (int)floorf(sx), y0 = (int)floorf(sy);
                float fx = sx - (float)x0, fy = sy - (float)y0;
                uint8_t *d = img + ((size_t)(oy + y) * (size_t)w + (size_t)(ox + x)) * 4;
                for (int ch = 0; ch < 3; ch++) {
                    float acc = 0;
                    for (int k = 0; k < 4; k++) {
                        int xx = x0 + (k & 1), yy = y0 + (k >> 1);
                        xx = xx < 0 ? 0 : xx >= iw ? iw - 1 : xx;
                        yy = yy < 0 ? 0 : yy >= ih ? ih - 1 : yy;
                        acc += (float)icon[((size_t)yy * (size_t)iw + (size_t)xx) * 4 + (size_t)ch] * ((k & 1) ? fx : 1 - fx) * ((k >> 1) ? fy : 1 - fy);
                    }
                    d[ch] = (uint8_t)(acc + 0.5f);
                }
            }
        free(icon);
    }
    font_draw(font_hdr, t->header, hpx, img, w, h, (float)tx, (int)lroundf((float)h * 0.40f), 0xF2C04E);
    font_draw(font_title, title, tpx, img, w, h, (float)tx, (int)lroundf((float)h * 0.79f), 0xF4F4F4);
    *pw = w; *ph = h;
    return img;
}

/* ---- before Present ---- */
void dxb_toast_draw(void *dev, void *chain) {
    static void *surf;
    static int sw, sh, shown, rendered_bh, rendered_bw;
    static uint32_t t0;
    if (!dev || !atomic_load_explicit(&busy, memory_order_relaxed)) return;
    if (!shown) {                                       /* the next toast */
        pthread_mutex_lock(&mu);
        cur = q[0];
        memmove(q, q + 1, sizeof(Toast) * (size_t)(qn - 1));
        qn--;
        pthread_mutex_unlock(&mu);
        shown = 1;
        t0 = usf_ms();
        rendered_bh = 0;
    }
    void *bb = NULL;
    if (chain ? (int32_t)dxb_method(chain, 5)(chain, 0, 0, (uint64_t)(uintptr_t)&bb, 0, 0, 0, 0, 0, 0, 0, 0) < 0
              : (int32_t)dxb_method(dev, 18)(dev, 0, 0, 0, (uint64_t)(uintptr_t)&bb, 0, 0, 0, 0, 0, 0, 0) < 0)
        return;
    if (!bb) return;
    uint32_t desc[8];
    dxb_method(bb, 12)(bb, (uint64_t)(uintptr_t)desc, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    int bw = (int)desc[6], bh = (int)desc[7];
    uint32_t el = usf_ms() - t0;
    if (bh != rendered_bh || bw != rendered_bw) {       /* draw the panel (once per toast, or a new screen size) */
        int w = 0, h = 0;
        uint8_t *img = render(&cur, bh, bw * 9 / 10, &w, &h);
        if (surf && (w != sw || h != sh)) { dxb_method(surf, 2)(surf, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0); surf = NULL; }
        if (img && !surf) {                             /* CreateOffscreenPlainSurface(w, h, A8R8G8B8, DEFAULT) */
            if ((int32_t)dxb_method(dev, 36)(dev, (uint64_t)w, (uint64_t)h, 21, 0, (uint64_t)(uintptr_t)&surf, 0, 0, 0, 0, 0, 0) < 0) surf = NULL;
            sw = w; sh = h;
        }
        struct { int32_t pitch; int32_t pad; uint8_t *bits; } lr = {0};
        if (img && surf && (int32_t)dxb_method(surf, 13)(surf, (uint64_t)(uintptr_t)&lr, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) >= 0) {
            for (int y = 0; y < h; y++) memcpy(lr.bits + (size_t)y * (uint32_t)lr.pitch, img + (size_t)y * (size_t)w * 4, (size_t)w * 4);
            dxb_method(surf, 14)(surf, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        free(img);
        rendered_bh = bh; rendered_bw = bw;
    }
    if (surf && sw <= bw && sh < bh) {
        int top = (int)lroundf((float)bh * 0.03f), travel = sh + top, y = top;
        if (el < SLIDE_MS) y = top - (int)((float)travel * (1.0f - (float)el / SLIDE_MS));
        else if (el > SHOW_MS - SLIDE_MS) y = top - (int)((float)travel * (float)(el - (SHOW_MS - SLIDE_MS)) / SLIDE_MS);
        int cut = y < 0 ? -y : 0;                       /* the part above the screen's edge */
        if (cut < sh) {
            int32_t src[4] = {0, cut, sw, sh}, dst[4] = {(bw - sw) / 2, y + cut, (bw - sw) / 2 + sw, y + sh};
            dxb_method(dev, 34)(dev, (uint64_t)(uintptr_t)surf, (uint64_t)(uintptr_t)src, (uint64_t)(uintptr_t)bb,
                                (uint64_t)(uintptr_t)dst, 1 /* D3DTEXF_POINT */, 0, 0, 0, 0, 0, 0);   /* StretchRect */
        }
    }
    dxb_method(bb, 2)(bb, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    if (el >= SHOW_MS) { shown = 0; atomic_fetch_sub(&busy, 1); }
}
