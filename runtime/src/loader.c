/* Maps SSFIV.exe into guest memory at its own base and binds its imports to thunks.
 *
 * What it does: reads the executable from the Steam folder, copies the headers and every section to
 * 0x00400000 + RVA (the image has no relocations, so this is the only place it can go), and fills every import
 * address table slot with the thunk of that import (usf_thunk). Ordinal imports are named "#<n>".
 * What it does not do: run DllMain-like code (the game has no TLS callbacks) or load the DLLs shipped next to the
 * executable (their functions are answered by the runtime).
 */
#include <ctype.h>
#include <stdlib.h>
#include <string.h>

#include "hle.h"

static uint32_t rd32(const uint8_t *p) { uint32_t v; memcpy(&v, p, 4); return v; }

uint32_t g_image_base, g_image_size, g_entry;

static void lower(char *s) { for (; *s; s++) *s = (char)tolower((unsigned char)*s); }

int load_image(const char *path) {
    FILE *f = fopen(path, "rb");
    if (!f) return -1;
    fseek(f, 0, SEEK_END);
    long n = ftell(f);
    fseek(f, 0, SEEK_SET);
    uint8_t *file = malloc((size_t)n);
    if (!file || fread(file, 1, (size_t)n, f) != (size_t)n) { fclose(f); return -2; }
    fclose(f);
    uint32_t pe = rd32(file + 0x3C);
    uint32_t nsec = file[pe + 6] | file[pe + 7] << 8;
    uint32_t opt = pe + 24, optsize = file[pe + 20] | file[pe + 21] << 8;
    g_image_base = rd32(file + opt + 28);
    g_image_size = rd32(file + opt + 56);
    g_entry = g_image_base + rd32(file + opt + 16);
    uint32_t hdr = rd32(file + opt + 60);
    memcpy(HOST(g_image_base), file, hdr);
    for (uint32_t i = 0; i < nsec; i++) {
        const uint8_t *s = file + opt + optsize + 40 * i;
        uint32_t vsize = rd32(s + 8), va = rd32(s + 12), raw = rd32(s + 16), off = rd32(s + 20);
        memcpy(HOST(g_image_base + va), file + off, raw < vsize ? raw : vsize);
    }
    free(file);

    uint32_t dir = g_image_base + rd32(HOST(g_image_base + opt + 104));
    int bound = 0;
    for (uint32_t d = dir; R32(d + 12); d += 20) {
        char dll[64];
        snprintf(dll, sizeof dll, "%s", STR(g_image_base + R32(d + 12)));
        lower(dll);
        uint32_t names = R32(d) ? R32(d) : R32(d + 16);
        for (uint32_t k = 0;; k++) {
            uint32_t ent = R32(g_image_base + names + 4 * k);
            if (!ent) break;
            char name[128];
            if (ent & 0x80000000u) snprintf(name, sizeof name, "#%u", ent & 0xFFFFu);
            else snprintf(name, sizeof name, "%s", STR(g_image_base + ent + 2));
            W32(g_image_base + R32(d + 16) + 4 * k, usf_thunk(dll, name));
            bound++;
        }
    }
    usf_log("image %08x..%08x entry %08x, %d imports bound\n", g_image_base, g_image_base + g_image_size, g_entry, bound);
    return 0;
}
