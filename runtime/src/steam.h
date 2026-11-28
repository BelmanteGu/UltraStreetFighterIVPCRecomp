/* The Steam layer's shared pieces (hle_steam.c: the steam_api.dll functions, the callback queue and the interfaces;
 * steam_stats.c: ISteamUserStats011).
 *
 * What it is for: the interfaces live in separate files, each a table of named slots, and post their results through
 * one callback queue delivered by SteamAPI_RunCallbacks, the way Steam does. A later backend (real Steam, our own
 * network) plugs in at the same places.
 * What it does not do: call results (SteamAPICall_t): the game's offline paths do not wait for one.
 */
#ifndef USF_STEAM_H
#define USF_STEAM_H

#include <stdint.h>

#include "hle.h"

#define STEAM_APP_ID 45760u                 /* Ultra Street Fighter IV */
#define STEAM_ID_LO 0x00000001u
#define STEAM_ID_HI 0x01100001u             /* individual account, public universe */

/* queue a callback: `data` is guest memory from gcalloc, freed once delivered */
void steam_post_callback(int id, uint32_t data);
/* the guest CCallback object registered for a callback id (0 when none) */
uint32_t steam_callback_obj(int id);
/* run by SteamAPI_RunCallbacks after the queue was delivered (the game thread) */
void steam_stats_tick(CPU *c);

/* one named method of an interface: the table a vtable is built from (unknown slots are logged once) */
typedef struct { int slot; const char *name; HleFn fn; } SteamMethod;
uint32_t steam_interface(uint32_t *obj, const char *iface, const SteamMethod *m, int n);

#endif
