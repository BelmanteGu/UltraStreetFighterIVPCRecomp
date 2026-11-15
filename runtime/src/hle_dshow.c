/* DirectShow (quartz) for the game's WMV movies, as a filter graph whose movies end at once.
 *
 * Why: the game plays its opening and ending movies (movie\...\*.wmv) through CLSID_FilterGraph. Decoding WMV is a
 * later step; until then the graph exists, every query gets an object, and the movie is reported finished
 * (IMediaEvent gives EC_COMPLETE, WaitForCompletion returns at once), so the game goes on to the next screen.
 * What it does not do: decode or show video. Methods not listed answer S_OK and pop what their call site pushed.
 */
#include <string.h>

#include "hle.h"

#define NSLOTS 48
static uint32_t graph, control, event, seeking, other;
static int completes;

static uint32_t ok(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }
static uint32_t addref(CPU *c, uint32_t a) { (void)c; (void)a; return 1; }

static int guid_is(uint32_t g, uint32_t d1) { return R32(g) == d1; }

static uint32_t qi(CPU *c, uint32_t a) {
    (void)c;
    uint32_t iid = ARG(1), out = ARG(2), r;
    if (guid_is(iid, 0x56a868b1u)) r = control;                              /* IMediaControl */
    else if (guid_is(iid, 0x56a868b6u) || guid_is(iid, 0x56a868c0u)) r = event;   /* IMediaEvent(Ex) */
    else if (guid_is(iid, 0x36b73880u)) r = seeking;                          /* IMediaSeeking */
    else if (guid_is(iid, 0x56a868a9u) || guid_is(iid, 0x56a8689fu) || guid_is(iid, 0x00000000u)) r = graph;
    else r = other;                                                           /* IBasicAudio, IVideoWindow... */
    W32(out, r);
    return 0;
}

static uint32_t render_file(CPU *c, uint32_t a) {
    (void)c;
    char name[512] = "";
    if (ARG(1)) w2utf8(ARG(1), name, sizeof name);
    fprintf(stderr, "usf: movie %s: skipped (WMV playback not implemented yet)\n", name);
    completes = 1;
    return 0;
}
static uint32_t get_state(CPU *c, uint32_t a) { (void)c; if (ARG(2)) W32(ARG(2), 0); return 0; }   /* State_Stopped */
static uint32_t get_event(CPU *c, uint32_t a) {
    (void)c;
    if (!completes) return 0x80004004u;                                        /* E_ABORT: no event */
    completes = 0;
    W32(ARG(1), 1); W32(ARG(2), 0); W32(ARG(3), 0);                            /* EC_COMPLETE */
    return 0;
}
static uint32_t wait_completion(CPU *c, uint32_t a) { (void)c; if (ARG(2)) W32(ARG(2), 1); return 0; }
static uint32_t get_handle(CPU *c, uint32_t a) {
    (void)c;
    extern uint32_t k32_CreateEventA(CPU *, uint32_t);
    uint32_t args = gmalloc(16);
    W32(args, 0); W32(args + 4, 1); W32(args + 8, 1); W32(args + 12, 0);     /* manual reset, signaled */
    W32(ARG(1), k32_CreateEventA(c, args));
    gfree(args);
    return 0;
}
/* a finished movie: duration = stop = current position = 1 (100 ns units) */
static uint32_t one_out1(CPU *c, uint32_t a) { (void)c; if (ARG(1)) W64(ARG(1), 1); return 0; }
static uint32_t one_out2(CPU *c, uint32_t a) { (void)c; if (ARG(1)) W64(ARG(1), 1); if (ARG(2)) W64(ARG(2), 1); return 0; }

static HleFn t_graph[NSLOTS] = {[0] = qi, [1] = addref, [2] = addref, [13] = render_file};   /* IGraphBuilder::RenderFile */
static HleFn t_control[NSLOTS] = {[0] = qi, [1] = addref, [2] = addref, [11] = render_file, [10] = get_state};
static HleFn t_event[NSLOTS] = {[0] = qi, [1] = addref, [2] = addref, [7] = get_handle, [8] = get_event,
                                [9] = wait_completion};
static HleFn t_seeking[NSLOTS] = {[0] = qi, [1] = addref, [2] = addref, [10] = one_out1, [11] = one_out1, [12] = one_out1,
                                  [15] = one_out2};   /* GetDuration, GetStopPosition, GetCurrentPosition, GetPositions */
static HleFn t_other[NSLOTS] = {[0] = qi, [1] = addref, [2] = addref};

static void fill(HleFn *t) { for (int i = 0; i < NSLOTS; i++) if (!t[i]) t[i] = ok; }

uint32_t dshow_create(uint32_t clsid, uint32_t out);
uint32_t dshow_create(uint32_t clsid, uint32_t out) {
    if (R32(clsid) != 0xe436ebb3u) return 0x80040154u;                        /* only CLSID_FilterGraph */
    if (!graph) {
        fill(t_graph); fill(t_control); fill(t_event); fill(t_seeking); fill(t_other);
        graph = obj_new("IGraphBuilder", NSLOTS, t_graph, 16);
        control = obj_new("IMediaControl", NSLOTS, t_control, 16);
        event = obj_new("IMediaEventEx", NSLOTS, t_event, 16);
        seeking = obj_new("IMediaSeeking", NSLOTS, t_seeking, 16);
        other = obj_new("IDirectShowOther", NSLOTS, t_other, 16);
    }
    W32(out, graph);
    return 0;
}
