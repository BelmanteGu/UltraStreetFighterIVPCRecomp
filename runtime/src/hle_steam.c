/* Steam, offline: the steam_api.dll functions and the Steam interfaces (SDK of 2013: SteamUser017, SteamFriends014,
 * SteamUtils006, STEAMAPPS006, STEAMUSERSTATS011, STEAMREMOTESTORAGE012, SteamMatchMaking009, SteamNetworking005).
 *
 * Why: there is no Steam client on Android, and the port plays offline. The game is still read from the user's own
 * Steam installation. SteamAPI_Init succeeds, the user is "logged on" with a fixed local id, every DLC folder that
 * is installed counts as owned, stats are "received" (the game waits for that callback), and everything that would
 * need the network answers "no" or "not available".
 * What it does not do: online play, leaderboards, cloud saves (STEAMREMOTESTORAGE answers "disabled"), achievements
 * (accepted and dropped). Unknown methods are logged once with their index (methods pop what their caller pushed).
 */
#include <dirent.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

#include "hle.h"

#define APP_ID 45760u                 /* Ultra Street Fighter IV */
#define STEAM_ID_LO 0x00000001u
#define STEAM_ID_HI 0x01100001u       /* individual account, public universe */

static uint32_t o_user, o_friends, o_utils, o_apps, o_stats, o_storage, o_mm, o_net, o_client;

/* ---- callbacks ---- */
typedef struct { uint32_t obj; int id; } Cb;
static Cb cbs[256];
static int ncbs;
typedef struct { int id; uint32_t data; } Pending;
static Pending pend[64];
static int npend;

uint32_t x_SteamAPI_RegisterCallback(CPU *c, uint32_t a) {
    (void)c;
    if (ncbs < 256) cbs[ncbs++] = (Cb){ARG(0), (int)ARG(1)};
    usf_log("Steam RegisterCallback %08x id %d\n", ARG(0), (int)ARG(1));
    return 0;
}
uint32_t x_SteamAPI_UnregisterCallback(CPU *c, uint32_t a) {
    (void)c;
    for (int i = 0; i < ncbs; i++) if (cbs[i].obj == ARG(0)) cbs[i] = cbs[--ncbs];
    return 0;
}
uint32_t x_SteamAPI_RegisterCallResult(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }
uint32_t x_SteamAPI_UnregisterCallResult(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }

static void post_callback(int id, uint32_t data) {
    if (npend < 64) pend[npend++] = (Pending){id, data};
}

uint32_t x_SteamAPI_RunCallbacks(CPU *c, uint32_t a) {
    (void)a;
    int n = npend;
    npend = 0;
    Pending local[64];
    memcpy(local, pend, sizeof(Pending) * (size_t)n);
    for (int k = 0; k < n; k++)
        for (int i = 0; i < ncbs; i++)
            if (cbs[i].id == local[k].id) {
                uint32_t vt = R32(cbs[i].obj);
                usf_log("Steam callback %d -> %08x\n", local[k].id, cbs[i].obj);
                guest_thiscall(c, cbs[i].obj, R32(vt), 1, local[k].data);   /* CCallbackBase::Run(void *) */
            }
    return 0;
}

uint32_t x_SteamAPI_Init(CPU *c, uint32_t a) { (void)c; (void)a; fprintf(stderr, "usf: Steam offline layer up\n"); return 1; }
uint32_t x_SteamAPI_RestartAppIfNecessary(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }
uint32_t x_SteamAPI_Shutdown(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }

/* ---- methods (thiscall: `a` points at the stack arguments, `this` is in ecx) ---- */
static uint32_t ret0(CPU *c, uint32_t a) { (void)c; (void)a; return 0; }
static uint32_t ret1(CPU *c, uint32_t a) { (void)c; (void)a; return 1; }


static uint32_t user_GetSteamID(CPU *c, uint32_t a) {      /* returns CSteamID by hidden pointer (first argument) */
    (void)c;
    W32(ARG(0), STEAM_ID_LO);
    W32(ARG(0) + 4, STEAM_ID_HI);
    return ARG(0);
}

static uint32_t str_player, str_english, str_dir;
static uint32_t guest_str(uint32_t *slot, const char *s) {
    if (!*slot) { *slot = gmalloc((uint32_t)strlen(s) + 1); memcpy(HOST(*slot), s, strlen(s) + 1); }
    return *slot;
}
static uint32_t friends_GetPersonaName(CPU *c, uint32_t a) { (void)c; (void)a; return guest_str(&str_player, "Player"); }
static uint32_t apps_GetCurrentGameLanguage(CPU *c, uint32_t a) { (void)c; (void)a; return guest_str(&str_english, "english"); }
static uint32_t utils_GetAppID(CPU *c, uint32_t a) { (void)c; (void)a; return APP_ID; }
static uint32_t utils_GetIPCountry(CPU *c, uint32_t a) { (void)c; (void)a; return guest_str(&str_dir, "US"); }

static uint32_t stats_RequestCurrentStats(CPU *c, uint32_t a) {
    (void)c; (void)a;
    uint32_t p = gcalloc(24);                                  /* UserStatsReceived_t */
    W32(p, APP_ID); W32(p + 4, 0);                             /* m_nGameID */
    W32(p + 8, 1);                                             /* m_eResult = k_EResultOK */
    W32(p + 12, STEAM_ID_LO); W32(p + 16, STEAM_ID_HI);
    post_callback(1101, p);
    return 1;
}
static uint32_t stats_GetStat(CPU *c, uint32_t a) { (void)c; if (ARG(1)) W32(ARG(1), 0); return 1; }
static uint32_t stats_GetAchievement(CPU *c, uint32_t a) { (void)c; if (ARG(1)) W8(ARG(1), 0); return 1; }

#define NSLOTS 96
static HleFn t_user[NSLOTS] = {[1] = ret1, [2] = user_GetSteamID};                 /* BLoggedOn, GetSteamID */
static HleFn t_friends[NSLOTS] = {[0] = friends_GetPersonaName};
static uint32_t utils_GetServerRealTime(CPU *c, uint32_t a) { (void)c; (void)a; return (uint32_t)time(NULL); }
static HleFn t_utils[NSLOTS] = {[3] = utils_GetServerRealTime, [4] = utils_GetIPCountry, [9] = utils_GetAppID};

/* ---- ISteamRemoteStorage012 as local files (~/.local/share/usfiv-pc/remote/<name>) ---- */
static void rs_path(uint32_t name, char *out, size_t n) {
    char nm[256];
    snprintf(nm, sizeof nm, "%s", STR(name));
    for (char *q = nm; *q; q++) if (*q == '/' || *q == '\\') *q = '_';
    snprintf(out, n, "%s/.local/share/usfiv-pc/remote", getenv("HOME"));
    mkdir(out, 0755);
    size_t l = strlen(out);
    snprintf(out + l, n - l, "/%s", nm);
}
static uint32_t rs_write(CPU *c, uint32_t a) {
    (void)c;
    char p[512];
    rs_path(ARG(0), p, sizeof p);
    FILE *f = fopen(p, "wb");
    if (!f) return 0;
    size_t w = fwrite(HOST(ARG(1)), 1, ARG(2), f);
    fclose(f);
    usf_log("Steam cloud write %s (%u bytes)\n", p, ARG(2));
    return w == ARG(2);
}
static uint32_t rs_read(CPU *c, uint32_t a) {
    (void)c;
    char p[512];
    rs_path(ARG(0), p, sizeof p);
    FILE *f = fopen(p, "rb");
    if (!f) return 0;
    size_t r = fread(HOST(ARG(1)), 1, ARG(2), f);
    fclose(f);
    return (uint32_t)r;
}
static uint32_t rs_size(CPU *c, uint32_t a) {
    (void)c;
    char p[512];
    struct stat st;
    rs_path(ARG(0), p, sizeof p);
    return stat(p, &st) ? 0u : (uint32_t)st.st_size;
}
static uint32_t rs_exists(CPU *c, uint32_t a) {
    (void)c;
    char p[512];
    struct stat st;
    rs_path(ARG(0), p, sizeof p);
    return stat(p, &st) == 0;
}
static uint32_t rs_delete(CPU *c, uint32_t a) { (void)c; char p[512]; rs_path(ARG(0), p, sizeof p); return unlink(p) == 0; }
static uint32_t rs_timestamp(CPU *c, uint32_t a) {
    (void)c;
    char p[512];
    struct stat st;
    rs_path(ARG(0), p, sizeof p);
    if (stat(p, &st)) { c->edx = 0; return 0; }
    c->edx = 0;                                                /* int64: edx:eax */
    return (uint32_t)st.st_mtime;
}
static uint32_t rs_quota(CPU *c, uint32_t a) { (void)c; W32(ARG(0), 100u << 20); W32(ARG(1), 90u << 20); return 1; }
static uint32_t rs_count(CPU *c, uint32_t a) {
    (void)c; (void)a;
    char d[512];
    snprintf(d, sizeof d, "%s/.local/share/usfiv-pc/remote", getenv("HOME"));
    DIR *dir = opendir(d);
    uint32_t n = 0;
    if (dir) { struct dirent *e; while ((e = readdir(dir))) if (e->d_name[0] != '.') n++; closedir(dir); }
    return n;
}
static uint32_t rs_name_and_size(CPU *c, uint32_t a) {
    (void)c;
    static uint32_t buf;
    if (!buf) buf = gmalloc(260);
    char d[512];
    snprintf(d, sizeof d, "%s/.local/share/usfiv-pc/remote", getenv("HOME"));
    DIR *dir = opendir(d);
    uint32_t i = 0;
    W8(buf, 0);
    if (ARG(1)) W32(ARG(1), 0);
    if (dir) {
        struct dirent *e;
        while ((e = readdir(dir))) {
            if (e->d_name[0] == '.') continue;
            if (i++ == ARG(0)) {
                snprintf((char *)HOST(buf), 260, "%s", e->d_name);
                char p[800];
                struct stat st;
                snprintf(p, sizeof p, "%s/%s", d, e->d_name);
                if (ARG(1) && !stat(p, &st)) W32(ARG(1), (uint32_t)st.st_size);
                break;
            }
        }
        closedir(dir);
    }
    return buf;
}
static HleFn t_storage[NSLOTS] = {[0] = rs_write, [1] = rs_read, [2] = ret1, [3] = rs_delete, [10] = rs_exists,
                                  [11] = ret1, [12] = rs_size, [13] = rs_timestamp, [15] = rs_count,
                                  [16] = rs_name_and_size, [17] = rs_quota, [18] = ret1, [19] = ret1};
static HleFn t_apps[NSLOTS] = {[0] = ret1, [1] = ret0, [2] = ret0, [3] = ret0, [4] = apps_GetCurrentGameLanguage,
                               [6] = ret1, [7] = ret1, [19] = ret1};              /* subscribed, DLC installed */
static HleFn t_stats[NSLOTS] = {[0] = stats_RequestCurrentStats, [1] = stats_GetStat, [2] = stats_GetStat,
                                [3] = ret1, [4] = ret1, [6] = stats_GetAchievement, [7] = ret1, [8] = ret1,
                                [10] = ret1};
static HleFn t_none[NSLOTS];

static uint32_t get(uint32_t *slot, const char *name, HleFn *t) {
    if (!*slot) *slot = obj_new(name, NSLOTS, t, 16);
    return *slot;
}
uint32_t x_SteamUser(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_user, "ISteamUser017", t_user); }
uint32_t x_SteamFriends(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_friends, "ISteamFriends014", t_friends); }
uint32_t x_SteamUtils(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_utils, "ISteamUtils006", t_utils); }
uint32_t x_SteamApps(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_apps, "ISteamApps006", t_apps); }
uint32_t x_SteamUserStats(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_stats, "ISteamUserStats011", t_stats); }
uint32_t x_SteamRemoteStorage(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_storage, "ISteamRemoteStorage012", t_storage); }
uint32_t x_SteamMatchmaking(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_mm, "ISteamMatchmaking009", t_none); }
uint32_t x_SteamNetworking(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_net, "ISteamNetworking005", t_none); }
uint32_t x_SteamClient(CPU *c, uint32_t a) { (void)c; (void)a; return get(&o_client, "ISteamClient012", t_none); }
