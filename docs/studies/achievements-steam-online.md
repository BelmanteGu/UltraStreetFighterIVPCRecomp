# Achievements, the Steam layer and online play (2026-11-27)

**Questions:** (1) how does the game report achievements, and can we keep them (locally, on real Steam, on Google
Play Games)? (2) which Steamworks interfaces and methods does SSFIV.exe use, which ones does our offline layer
answer, and how should a clean interception layer look? (3) how does USF4 PC play online, and what could the port do
(real Steam on Linux, our own transport for PC <-> Android, LAN / direct IP, emulator ideas)?

This is a study: no code was changed. Evidence is either our code (`file:line`) or the game's own files, read with
`strings` / `objdump` only (addresses are virtual addresses in SSFIV.exe; string offsets are file offsets).
Ground rules kept throughout: no protection is bypassed, nothing here lets anyone play without owning the game (the
port still needs the user's own Steam install), and no game content goes into git.

## Summary of the recommendations

| Topic | Recommendation |
|---|---|
| Achievements | Now: local achievements in the offline layer (a file under `g_data_dir`, unlock toasts drawn by our own present hook on PC and Android, a list in the launcher), with names and descriptions read at run time from the user's own Steam cache. Later, opt-in on Linux: forward to a real `libsteam_api.so` when Steam runs and the user owns the game. Google Play Games: not viable for this port. |
| Interception | Split `hle_steam.c` into per-interface files with named, table-driven vtables (method name + exact argument count + handler), a real call-result queue, a backend switch (offline / real Steam / our network), and readable logs. Fix the callback slot (see 2.5). |
| Online | First LAN / direct IP over our own UDP transport that emulates `ISteamNetworking005` + a minimal `ISteamMatchmaking009`, our builds only (PC <-> Android). Then a small rendezvous + relay server. Gate all of it on a per-frame determinism check using the game's own replays. Real Steam lobbies with Windows players: research only, last, opt-in. |

---

## 1. Achievements

### 1.1 What the game does

The game has one achievement class, `Dimps::CsSys::AchievementEngine_Steam` (RTTI strings), with three Steam
callbacks: `CCallback<AchievementEngine_Steam, UserStatsReceived_t>`, `..., UserStatsStored_t>`,
`..., UserAchievementStored_t>`. The engine keeps the `ISteamUserStats` pointer in a member (`[this+0x18]`, written
from `SteamUserStats()` at 0x409b92) and calls it through the vtable. Read from the code:

| Where | What | Steam method (ISteamUserStats011 slot) |
|---|---|---|
| 0x409ac5 | game id for the callbacks' check | `ISteamUtils::GetAppID` (slot 9) |
| 0x409640 | `OnUserStatsReceived`: checks game id and `m_eResult == 1`, logs "Received stats and achievements from Steam", then loops **0x43 = 67** times | per achievement: `GetAchievement(name, &bAchieved)` (slot 6), `GetAchievementDisplayAttribute(name, "name")` and `(name, "desc")` (slot 12, copied into 0x80/0x100 buffers), then tells its listener `(id, achieved)` |
| 0x409600 | unlock: marks the entry and sets a "dirty" flag | `SetAchievement(name)` (slot 7) |
| 0x4098f3..0x409910 | a state machine: when dirty, store | `StoreStats()` (slot 10) |
| 0x4097a0 / 0x4098a8 / 0x409a00 | `UserAchievementStored_t` / `UserStatsStored_t` handlers | logs "Achievement '%s' unlocked!", "Achievement '%s' progress callback, (%d,%d)", "StoreStats - success / failed, %d / some failed to validate" |

So the game unlocks achievements itself (its own conditions) and only reports them; it reads back the unlocked
state once, at start-up. **It uses no numeric stats**: no call site reaches `GetStat`/`SetStat` (slots 1-4), and
the Steam schema for app 45760 has no stat other than the achievement bit fields (see 1.2).

Achievement identifiers in the exe (67, table at file offset 0x532614..0x532a50, the API names):

```
ACH_ID_COMPLETE ACH_ID_GOOLD_OLD_TIMES ACH_ID_ULTRA_EFFECTIVE ACH_ID_ALL_FOR_ONE ACH_ID_DOUBLE_FEATURE
ACH_ID_ARCADE_CLEAR_0 ACH_ID_ARCADE_CLEAR_1 ACH_ID_ARCADE_CLEAR_CHARA_0..3 ACH_ID_ARCADE_CLEAR_DCP
ACH_ID_ARCADE_CLEAR_HUG ACH_ID_ARCADE_CLEAR_PSN ACH_ID_ARCADE_CLEAR_ELN ACH_ID_ARCADE_CLEAR_RLN
ACH_ID_ARCADE_CLEAR_HARDEST_0..3 ACH_ID_ARCADE_CLEAR_NOCONTINUE ACH_ID_ARCADE_CLEAR_RAPID_TIME
ACH_ID_ARCADE_CLEAR_RIVAL ACH_ID_BONUS_CLEAR_0..1 ACH_ID_CUSTOMIZE ACH_ID_CUSTOMIZE_TU3
ACH_ID_ENDLESSBATTLE_LOBBY ACH_ID_ENDLESSBATTLE_PLAY ACH_ID_ENDLESSBATTLE_WIN_0..1 ACH_ID_FINISH_AKEBONO
ACH_ID_FINISH_PERFECT ACH_ID_FINISH_SC ACH_ID_FINISH_UC ACH_ID_HIT_EX ACH_ID_HIT_SAVING ACH_ID_HIT_SC
ACH_ID_HIT_SM ACH_ID_HIT_UC ACH_ID_NETBATTLE_INTRUDE ACH_ID_NETBATTLE_PLAY_0..2 ACH_ID_NETBATTLE_WIN_0..2
ACH_ID_RANKING_FOLLOW ACH_ID_RANKMATCH_RANKUP_0..2 ACH_ID_RANKMATCH_WIN_0..3 ACH_ID_TEAMBATTLE_LOBBY
ACH_ID_TEAMBATTLE_PLAY ACH_ID_TEAMBATTLE_WIN_0..1 ACH_ID_TRIAL_CLEAR_0..2 ACH_ID_UNLOCK_APPEAL
ACH_ID_UNLOCK_COLOR ACH_ID_UNLOCK_ICON ACH_ID_UNLOCK_TITLE ACH_ID_WATCH_REPLAY
```

About 23 of them (`NETBATTLE_*`, `RANKMATCH_*`, `ENDLESSBATTLE_*`, `TEAMBATTLE_*`, `RANKING_FOLLOW`, and
`COMPLETE`, which needs all) can only be earned online; offline the reachable set is about 44.

**GFWL remnants.** Only UI strings of the old Games for Windows Live build: `ID_DLG_TRANSFER_GFWL_PROFILE`,
`ID_DLG_FAILED_TO_TRANSFER_GFWL_PROFILE`, `ID_DLG_XBOXLIVE_SIGNIN_REQUIRED` and the save state
`transfer_gfwl_profile_to_steam_start` (the one-time move of a GFWL save into the Steam save). No `xlive.dll`
import, no `XUser*` names: achievements are Steam-only.

### 1.2 What our layer does today

- `hle_steam.c:8-9`: "achievements (accepted and dropped)".
- `RequestCurrentStats` posts `UserStatsReceived_t` (callback 1101, `m_eResult = 1`) for the next
  `SteamAPI_RunCallbacks` (`hle_steam.c:94-102`), which starts the 67-entry loop above.
- `GetAchievement` always answers "not achieved" (`hle_steam.c:104`); `SetAchievement` (7), `ClearAchievement` (8)
  and `StoreStats` (10) return 1 and do nothing (`hle_steam.c:209-211`).
- `GetAchievementDisplayAttribute` (slot 12) is **not implemented**: it returns 0 (a NULL `char *`) 134 times per
  boot; the game formats it with `"%s"` into its buffers, so names and descriptions are empty or "(null)"
  (harmless today, nothing shows them).
- No `UserStatsStored_t` (1102) / `UserAchievementStored_t` (1103) is ever posted after `StoreStats`, so the game's
  "unlocked!" path never runs.

The names and descriptions exist on the user's machine without shipping anything: Steam caches the schema in
`~/.local/share/Steam/appcache/stats/UserGameStatsSchema_45760.bin` (binary KeyValues, 140 KB here). It holds all
67 `ACH_ID_*` entries with `display/name` and `display/desc` in 13+ languages including `english` and `brazilian`,
`hidden`, `icon` / `icon_gray` (hashes of icon files), packed as 5 `bits` stats of type 4 (achievement bits). The
user's own unlock state is in `UserGameStats_<accountid>_45760.bin` next to it.

### 1.3 Option (a): local achievements in the offline layer (recommended first)

What it takes, all in our code:

1. **Store.** `g_data_dir/achievements.txt` (one line per unlocked id: `ACH_ID_HIT_EX 1764240000`), loaded at
   `SteamAPI_Init`, rewritten on `StoreStats`. `GetAchievement` / `GetAchievementAndUnlockTime` answer from it;
   `SetAchievement` marks it and remembers "new"; `ClearAchievement` and a `--reset-achievements` launcher button for
   testing.
2. **Callbacks the game expects.** After `StoreStats`: `UserStatsStored_t` (1102, result 1) and for each newly set
   one `UserAchievementStored_t` (1103: game id, group-achievement flag 0, name[128], cur/max progress 0). This makes
   the game's own log line "Achievement '%s' unlocked!" appear: a free test oracle.
3. **Names.** `GetAchievementDisplayAttribute(name, "name" | "desc" | "hidden")`: parse the user's Steam schema
   file when it is there (a ~100-line binary-KeyValues reader; the language follows `GetCurrentGameLanguage`, with
   `brazilian` for pt-BR); otherwise return the id itself (`ACH_ID_HIT_EX`) so nothing is NULL. On Android there is
   no Steam cache: the launcher can import the schema file from the PC copy of the game the user packs
   (`tools/pack_game.py` already copies the user's install; the schema would come from the same user's Steam
   folder, never from git).
4. **Toasts.** One small overlay drawn by us after the game's frame and before Present, in the same place the
   DirectShow movies are drawn over the back buffer (`runtime/src/d3d9/dxvk_present.c` / `dxvk_bridge.c`), so the
   same code works on PC and Android (no SDL window overlay needed: we own the swap chain). A 4 s banner, top right,
   "Achievement unlocked: <name>", queued; text from a tiny built-in bitmap font (no game assets). Android may also
   post a system notification from Java when the app is in the background, but in-game the overlay is better
   (notifications pull the shade down over a fullscreen game).
5. **List.** The launcher (Android `android/java`, PC: a `--achievements` CLI listing, later the PC launcher)
   reads `achievements.txt` + the schema and shows unlocked / locked / hidden, with the icons only if the user's
   Steam cache has them.

Cost: about 2-3 days. Risk: none for gameplay (only the achievement path changes).

### 1.4 Option (b): real Steam achievements on Linux

Possible and legitimate when the user runs Steam and owns USF4 (Steam enforces ownership; we bypass nothing):

- Load a native `libsteam_api.so` with `dlopen` (Steamworks SDK redistributable; it is meant to ship with a game,
  but we are not the publisher: do not commit it; let the user point to one, or take one already installed on their
  machine). Set `SteamAppId=45760` (environment, or `steam_appid.txt` in our data dir) before `SteamAPI_Init`.
  `SteamAPI_RestartAppIfNecessary` keeps returning false (we are not the Windows exe).
- Steam still serves old interface versions: ask for exactly what the game was built with
  (`STEAMUSERSTATS_INTERFACE_VERSION011` etc.) through `SteamInternal_FindOrCreateUserInterface` (or the flat
  `SteamAPI_ISteamUserStats_*` functions of a modern SDK for the few methods we need: `RequestCurrentStats`,
  `GetAchievement`, `SetAchievement`, `StoreStats`, `GetAchievementDisplayAttribute`).
- Host-side only: the guest still talks to our thunks; our handler calls the host Steam object (Linux x86-64 /
  arm64 ABI: `this` in the first register, `CSteamID` returned in a register, not via the MSVC hidden pointer), and
  our callback pump copies Steam's `UserStatsReceived_t` etc. into guest memory before calling the game's
  `CCallback`.
- Steam then shows "playing Ultra Street Fighter IV", the Steam overlay toast (or ours), and the unlocks are the
  same Steam achievements Windows players have.
- Design: backend "steam" next to "offline" (see 2.4); on start, merge local unlocks into Steam (`SetAchievement`
  for each local one not set on Steam, then `StoreStats`) so offline progress is not lost.

Limits: Linux PC only (no Steam client on Android; `libsteam_api.so` exists for x86-64 Linux, there is no arm64
Linux Steam client in general use). Cost: 2-3 days once the per-interface layer exists.

### 1.5 Option (c): Google Play Games achievements on Android

What it would take:

- A Google Play Console developer account, an app with its own package name and signing key registered as a Play
  Games Services project (SHA-1 of the signing certificate), the Play Games Services v2 SDK in the app, and the 67
  achievements re-created in the console (names, descriptions, icons, points; the SDK unlocks them by the console's
  generated ids, so we would map `ACH_ID_*` -> PGS id).
- Testers can use an unpublished project (tester list), but for anyone else the Games Services project must be
  published, which in practice means a Play Store listing.

Why it is not viable: the names, descriptions and icons are Capcom's (Steam schema) content, and a published Play
listing of a Street Fighter port by a third party would hit Play's intellectual-property and impersonation policy.
Inventing our own neutral names would avoid copying text but not the trademark problem. **Recommendation: no.**
The local list (1.3) gives the same experience without any account.

### 1.6 Step plan (achievements)

1. Per-interface split of the Steam layer (2.4 steps 1-3), so achievements live in `steam_stats.c`.
2. Local store + `GetAchievement`/`SetAchievement`/`StoreStats` + callbacks 1102/1103. Test: clear a trial
   (`ACH_ID_TRIAL_CLEAR_0`) in a scripted run (`USF_INPUT`, headless and muted) and look for the game's own
   "Achievement 'ACH_ID_TRIAL_CLEAR_0' unlocked!" in the log; reboot, check it reads back as achieved.
3. Schema reader + `GetAchievementDisplayAttribute`.
4. Toast overlay (PC and Android), screenshot it.
5. Launcher list (Android first).
6. Optional, later: Steam backend on Linux (1.4).

---

## 2. Interception: the Steamworks surface

### 2.1 How a call from lifted code reaches host code

1. The exe imports 17 functions from `steam_api.dll` (`runtime/src/imports_list.h:68-74`; IAT 0x9316a4..0x9316e4).
   The loader fills each IAT slot with a thunk address from `usf_thunk` (`dispatch.c:48-57`); `hle_tables.c`
   binds `x_<name>` as weak cdecl functions (the `C(...)` entries), so a missing one is NULL and is reported.
2. Lifted code does `call [0x9316e4]` -> `usf_icall` (`dispatch.c:99-107`) -> `usf_thunk_call`
   (`dispatch.c:59-77`): runs `x_SteamNetworking(c, a)` with `a` = guest address of the stack arguments, result
   in `eax`.
3. `x_SteamNetworking` returns a guest object built by `obj_new` (`objects.c:52-66`): a guest vtable whose 96
   slots (`NSLOTS`, `hle_steam.c:106`) are thunks labelled `"ISteamNetworking005::<index>"`.
4. The game calls `mov edx,[eax]; mov edx,[edx+off]; call edx` -> again a thunk -> our `HleFn` with `this` in
   `c->ecx`. Steam methods are MSVC `thiscall`; since `obj_new` passes no argument counts, every method pops what
   its call site pushed (`CONV_CALLSITE`, `dispatch.c:74`, from `callsite_args`, `objects.c:41-50`).
5. A slot with no handler logs once `usf: NOT IMPLEMENTED ISteamMatchmaking009::15 (called from ...)`
   (`dispatch.c:70-71`) and returns 0.
6. Back into the game: `SteamAPI_RunCallbacks` calls the registered `CCallback` objects with `guest_thiscall`
   (`hle_steam.c:52-66`, `dispatch.c:129-...`).
7. ABI details that matter: a `CSteamID` return is a hidden pointer as the first stack argument
   (`hle_steam.c:77-82`); 64-bit returns (`SteamAPICall_t`, timestamps) go in `edx:eax` (`hle_steam.c:163-165`).

### 2.2 Interfaces (versions from `steam_api.dll`)

The versions are not in SSFIV.exe (the accessors `SteamUser()` etc. live in the DLL); the DLL's strings give the
SDK of 2013: `SteamClient012`, `SteamUser017`, `SteamFriends014`, `SteamUtils006`,
`STEAMAPPS_INTERFACE_VERSION006`, `STEAMUSERSTATS_INTERFACE_VERSION011`, `STEAMREMOTESTORAGE_INTERFACE_VERSION012`,
`SteamMatchMaking009`, `SteamNetworking005` (also present but not exported to the game: `SteamMatchMakingServers002`,
`STEAMHTTP_INTERFACE_VERSION002`, `STEAMSCREENSHOTS_INTERFACE_VERSION002`, `STEAMUGC_INTERFACE_VERSION001`,
`STEAMUNIFIEDMESSAGES_INTERFACE_VERSION001`, `SteamGameServer011`). These match the header of `hle_steam.c:1-2`.

### 2.3 Methods the exe calls

Method: an `objdump` pass that follows each `call [IAT accessor]` to the next `call [vtable+off]`, plus the
argument pushes, checked against the SDK slot order (argument counts confirm the mapping: e.g. slot 0 of
Networking pushes 6 dwords = `SendP2PPacket(CSteamID, data, size, type, channel)`). 159 of 185 accessor call sites
resolved; the rest (and the achievement engine, the voice code, the lobby finder) keep the interface pointer in a
member and call it later, so a few more slots are used than listed (marked "+ cached" where seen). Status: **yes**
= our table has a handler, **no** = `NOT IMPLEMENTED`, returns 0.

| Interface | Slot: method (call sites) | Ours |
|---|---|---|
| ISteamUser017 | 1 BLoggedOn (3) | yes, 1 |
| | 2 GetSteamID (32 + many cached) | yes, fixed id `0x0110000100000001` (`hle_steam.c:21-22`) |
| | 6 GetUserDataFolder (2) | no |
| | 8 StopVoiceRecording (1); 11 DecompressVoice (1, 22000-byte buffer, 11000 Hz) + cached 7/9/10 (Start / GetAvailable / GetVoice, voice chat) | no |
| ISteamFriends014 | 0 GetPersonaName (3) | yes, "Player" |
| | 7 GetFriendPersonaName (4), 20 IsUserInSource (2), 25 ActivateGameOverlayToStore(45760) (1), 26 ActivateGameOverlayInviteDialog (1), 31 RequestUserInformation (1), 37 SetRichPresence (2) | no (names of slots >= 8 inferred from argument counts, one slot later than the public 1.2x header order; check against the SDK header) |
| ISteamUtils006 | 4 GetIPCountry (1), 9 GetAppID (3) | yes ("US", 45760); 3 GetServerRealTime also answered |
| | 10 SetOverlayNotificationPosition (1), 20 ShowGamepadTextInput (1), 22 GetEnteredGamepadTextInput (1) | no (text entry: the game falls back to its own `[QLOC] SoftwareKeyboard_PC`) |
| ISteamApps006 | 6 BIsSubscribedApp(209120) (3), 7 BIsDlcInstalled (1) | yes, 1 (the header says "every DLC folder that is installed counts as owned" but the code answers 1 for any id: worth making it check the folder, as documented) |
| ISteamUserStats011 | cached 0 RequestCurrentStats, 6 GetAchievement, 7 SetAchievement, 10 StoreStats | yes (see 1.2) |
| | cached 12 GetAchievementDisplayAttribute | **no** (NULL strings) |
| | 22 FindOrCreateLeaderboard (3), 24 GetLeaderboardName (2), 25 GetLeaderboardEntryCount (1), 28 DownloadLeaderboardEntries (1), 29 ...ForUsers (2), 30 GetDownloadedLeaderboardEntry (2), 31 UploadLeaderboardScore (1), 32 AttachLeaderboardUGC (1) | no (leaderboards: `LEADER_BOARD_SKILL_RANKED_ONLINE_BATTLE`, `..._STANDARD_ONLINE_BATTLE`, `BATTLE_POINT`, `PLAYER_POINT`) |
| ISteamRemoteStorage012 | 0 FileWrite, 1 FileRead, 12 GetFileSize, 17 GetQuota, 18/19 IsCloudEnabled... (+ 2, 3, 10, 11, 13, 15, 16 in our table) | yes, local files `g_data_dir/remote/` (`hle_steam.c:112-206`) |
| | 4 FileShare, 21 UGCDownload, 24 UGCRead, 28 CreatePublishedFileUpdateRequest, 29 UpdatePublishedFileFile, 35 CommitPublishedFileUpdate, 36 GetPublishedFileDetails, 38 EnumerateUserPublishedFiles, 50 EnumeratePublishedWorkshopFiles | no (shared replays: `StorageStream_Steam`, "StreetFighter4_Arcade_Edition Shared Replay file %d") |
| ISteamMatchmaking009 | 6 AddRequestLobbyListNumericalFilter (5, keys `SearchKey5`, `SearchKey6`, `SearchKey%d`), 9 AddRequestLobbyListDistanceFilter(1) (1), 13 CreateLobby (2, types 2 public / 3 invisible), 14 JoinLobby (1), 15 LeaveLobby (8), 19 GetLobbyData (3, key `OwnerId`), 20 SetLobbyData (7: `OwnerId`, `SlotPublicMax/Open`, `SlotPrivateMax/Open`, `SearchKey%d`), 35 GetLobbyOwner (6) + cached RequestLobbyList / GetLobbyByIndex / members | **none** (`t_none`, `hle_steam.c:224`) |
| ISteamNetworking005 | 0 SendP2PPacket (9), 1 IsP2PPacketAvailable (5), 2 ReadP2PPacket (3), 3 AcceptP2PSessionWithUser (2), 5 CloseP2PChannelWithUser (2) | **none** (`hle_steam.c:225`) |
| ISteamClient012 | 21 SetWarningMessageHook (1) | none (harmless) |

Callbacks the game registers (ids pushed before `SteamAPI_RegisterCallback`): 304 PersonaStateChange, 331
GameOverlayActivated, 333 GameLobbyJoinRequested, 505 LobbyDataUpdate, 506 LobbyChatUpdate, 714
GamepadTextInputDismissed, 1202 P2PSessionRequest, and 1101/1102/1103 (user stats). Call results (RTTI
`CCallResult<...>`): LobbyMatchList_t, LobbyCreated_t, LobbyEnter_t, LeaderboardFindResult_t,
LeaderboardScoresDownloaded_t, LeaderboardScoreUploaded_t, LeaderboardUGCSet_t and the RemoteStorage UGC results.
`SteamAPI_RegisterCallResult` is a no-op today (`hle_steam.c:45`), so no asynchronous Steam call ever completes,
which is what keeps the online menus on their "not available" path (`ID_STEAM_NOT_AVAILABLE_IN_OFFLINE_MODE`).

### 2.4 Plan for a clean layer

`runtime/src/steam/` (each file well under 700 lines):

| File | Contents |
|---|---|
| `steam_core.c` | `SteamAPI_*` exports, callback registry, **call-result queue** (`SteamAPICall_t` handles, `RegisterCallResult` map, delivery), backend selection |
| `steam_abi.h` | helpers: read a `CSteamID` argument, write a hidden-pointer `CSteamID` return, return `uint64` in `edx:eax`, copy guest strings, `post_callback(id, struct, size)` |
| `steam_user.c`, `steam_friends.c`, `steam_utils.c`, `steam_apps.c` | small |
| `steam_stats.c` | achievements (1.3), leaderboards answering "not found" quickly through call results |
| `steam_storage.c` | today's Remote Storage files (moved from `hle_steam.c:112-206`), UGC calls failing through call results |
| `steam_mm.c`, `steam_net.c` | lobbies and P2P (part 3), on top of a backend |

1. **Named tables.** Per interface, one array `{slot, "SendP2PPacket", nargs, handler}` written from the SDK header
   order (all slots, handlers optional). Build the guest object with `obj_new_n` (`objects.c:52`) using the exact
   argument dwords (stdcall pops for thiscall), not `CONV_CALLSITE`: the call-site table stays as a cross-check
   (log a mismatch), and methods called from places the table does not know still pop correctly. Thunk labels
   become `ISteamMatchmaking009::SetLobbyData`, so the `NOT IMPLEMENTED` line names the method.
2. **Logging.** `USF_STEAM_LOG=1`: one line per call with decoded arguments (`SendP2PPacket(to=..., 22 bytes,
   reliable, ch 1001) -> 1`), plus a per-method call counter dumped at exit (which methods matter in a session).
3. **Backends.** The ABI layer decodes guest arguments and calls a host-side interface
   (`struct SteamBackend { bool (*send_p2p)(uint64 to, const void *, uint32, int type, int ch); ... }`):
   `offline` (today's behaviour), `steam` (Linux, real `libsteam_api.so`, 1.4 / 3.2), `net` (our transport, 3.3).
   Selected by `USF_STEAM_BACKEND=offline|steam|net`, default offline.
4. **Callbacks correct.** See 2.5. Call results delivered with `Run(pvParam, bIOFailure, hSteamAPICall)`.
5. **Thread safety.** Network backends receive on their own thread; the guest only sees data when it polls
   (`IsP2PPacketAvailable`/`ReadP2PPacket`) or in `SteamAPI_RunCallbacks`, which keeps all guest calls on the
   game's thread.
6. **Test.** A headless boot to the main menu with `USF_STEAM_LOG=1` must show the same sequence as today; then
   achievements (1.6).

### 2.5 A finding: the callback slot

In MSVC, `CCallbackBase`'s two overloaded virtuals `Run(void *)` and `Run(void *, bool, SteamAPICall_t)` are laid
out in **reverse** declaration order. The game's `CCallback` vtable for `P2PSessionRequest_t` (0x94b4cc, set up at
0x4fcaf6) is `[0] 0x4f5850 ... ret 0x10` (3 arguments: `Run(p, bool, hCall)`), `[1] 0x4f5830` (`Run(p)`),
`[2] 0x8944f0` (`GetCallbackSizeBytes`, returns 8). Our pump calls slot 0 with one argument
(`hle_steam.c:63`), so the callee pops 16 bytes where 4 were pushed; it works only because `guest_thiscall`
restores `esp` afterwards (`dispatch.c:123-125`, with a "stack moved" log) and the game ignores the extra
arguments. For callbacks the right slot is 1; for call results slot 0 with real arguments. Fix this when moving to
`steam_core.c`.

---

## 3. Online

*Done since (2026-11-28): option (c), LAN / direct IP, between two instances on one PC through a Ranked Match:
[online-play-2811.md](online-play-2811.md).*

### 3.1 How USF4 PC plays online

Everything goes through Steam; the game has no LAN mode and no own sockets for matches.

- **Session layer** (`Dimps::Ssnsys`): `SessionSystem_Steam`, `Session_Steam`, `SessionFinder_Steam`,
  `Room_Steam`, `Player_Steam`, `StatsWriter_Steam`, `VoiceProcessor_Steam`, with the state names "SESSION JOIN",
  "SESSION LEAVE", "HOST MIGRATION", "ROOM SEARCH", "STATS UPLOAD", "VOICE STATE CHECK". Matches are **Steam
  lobbies**: `CreateLobby` (public or invisible), `SetLobbyData` with `OwnerId`, slot counts and numeric
  `SearchKey<n>` values (mode, rank, region, version...), searched with numerical and distance filters, joined with
  `JoinLobby`; invites through `GameLobbyJoinRequested_t` and the overlay invite dialog.
- **Transport** (`Dimps::Comsys`): `CommSystem_Steam`, `Peer_Steam`, `LocalPeer_Steam`, `RemotePeer_Steam` over
  `ISteamNetworking005` P2P packets, accepted on `P2PSessionRequest_t`. Channels seen at the `SendP2PPacket` sites:
  1001 (game data, reliable or unreliable by a flag: 0x4e6e48), 1002 (reliable, 22 bytes: 0x4e7be8), 1003 (QoS
  text messages, unreliable: `SteamQosReq`, `SteamQosAns`, `SteamQosConnReqOpen`, `SteamQosConnAccOpen`,
  `SteamQosConnCloseReq`), 1010 (unreliable-no-delay: 0x4e6bd5). The QoS exchange measures ping before and during a
  match.
- **Netcode:** delay-based lockstep (as on consoles: each side sends its inputs, a frame is simulated only when
  both inputs for it are there; the input delay is chosen from the measured ping). No rollback code was looked for
  in detail here; finding the input-exchange routine in `Comsys` (from the channel 1001 sender at 0x4e6e48) is the
  first reading task before any online work.
- `ws2_32.dll` is imported (`socket`, `sendto`, `recv`, `gethostbyname`...) but used in one small module around
  0x6dd4b7..0x6de1b3, not by the match code; ours answers "network down" (`hle_net.c:1-5`, `hle_net.c:41-48`).
  `curllib.dll` is the YouTube replay upload (OAuth device-code URLs in the strings).

### 3.2 Option (a): real Steam online on Linux PC

Same idea as 1.4: forward `ISteamMatchmaking009` and `ISteamNetworking005` to the real Steam client through a native
`libsteam_api.so`, with app id 45760. Since lobbies are per app id, our players would see **the same lobbies as
Windows players**, and the P2P packets would go through Steam's NAT traversal and relays (old `ISteamNetworking`
is deprecated but still served).

What has to be true for it to work with Windows players:

- **Bit-identical simulation** with the real x86 build (3.6). A desync in a ranked match against a real player is
  the worst outcome for them, so this must be proven before it is ever enabled.
- **Same game version**: lobby `SearchKey` values and the first reliable packets probably carry a version; we run
  the same exe, so they should match.
- Voice (slots 7-11), the overlay, and rich presence: can be stubbed ("no voice").
- It is legitimate (the user's own Steam account and licence), but it touches other people's matches: opt-in only,
  and only after weeks of our-build-vs-our-build testing.

PC <-> Android is impossible this way (no Steam client on Android). **Verdict:** last, research-grade.

### 3.3 Option (b): our own transport for PC <-> Android

Emulate the two interfaces on our own network, between our builds only:

- **P2P.** `SendP2PPacket` / `IsP2PPacketAvailable` / `ReadP2PPacket` / `Accept...` / `Close...` over UDP with
  per-channel queues. Send types: 0 unreliable and 1 unreliable-no-delay map straight to datagrams; 2 reliable and
  3 reliable-with-buffering need ordering, acks and retransmit. Rather than writing that, use a library with both:
  **ENet** (MIT, small, plain UDP) or Valve's **GameNetworkingSockets** (BSD-3; reliable + unreliable messages,
  ICE/STUN/TURN NAT traversal through WebRTC's ICE; its `ISteamNetworkingMessages` is the modern equivalent of P2P
  packets). Players get synthetic `CSteamID`s (individual account type, a random 32-bit id saved in the data dir).
- **Lobbies.** A small rendezvous server (one process, a few hundred lines; UDP or WebSocket) that stores lobbies
  with their key/value data and members, answers `RequestLobbyList` with the game's numeric filters applied, and
  sends `LobbyDataUpdate_t` / `LobbyChatUpdate_t` / `LobbyEnter_t` / `LobbyCreated_t` / `LobbyMatchList_t`
  through our call-result queue. Leaderboards: "not found" (or our own, much later).
- **NAT.** Home routers: UDP hole punching through the rendezvous server works for most cone NATs. Phones on 4G/5G
  are usually behind carrier-grade NAT, often symmetric: plan a **relay** (TURN-like, or GNS's relay) from day
  one, otherwise many mobile matches will not connect. A relay adds its own latency (choose one near both
  players).
- **WebRTC** brings ICE and DTLS but is heavy to embed on both platforms; worth it only through GNS (which uses
  only the ICE part).
- Hosting: someone has to run the rendezvous / relay server. A self-hostable binary plus a configurable address is
  enough for a fan port; no accounts.
- Ownership: each side still runs from its own install of the game; our network never connects to Steam, so it
  cannot be used to reach Steam matches or to stand in for a licence.

### 3.4 Option (c): LAN / direct IP (recommended first)

The same `steam_net.c` / `steam_mm.c` backend, without a server:

- **LAN:** the host's `CreateLobby` also answers UDP broadcast discovery on a fixed port; `RequestLobbyList` on the
  other device broadcasts and lists the answers. PC and phone on the same Wi-Fi find each other.
- **Direct IP:** a launcher field / `USF_NET_CONNECT=192.168.0.10:27015`: `RequestLobbyList` returns that host's
  lobby only (also works over the Internet with a forwarded port or a VPN such as Tailscale/ZeroTier, which solve
  NAT for free).

This is the smallest useful step, needs no infrastructure, and is the test bed for determinism (3.6) and latency
(3.5). The game's own menus (Endless Battle / Team Battle lobbies, which create invisible or public lobbies) should
work unchanged once lobbies and P2P answer.

### 3.5 Latency and input delay on mobile

- 60 fps: one frame = 16.7 ms. In delay-based lockstep a frame waits for the remote input, so the input delay must
  cover half the round trip plus jitter: RTT 30 ms (same city, cable) -> 1-2 frames; 60 ms -> 2-3 frames;
  100 ms -> 4+ frames, where it starts to feel heavy.
- Wi-Fi adds 2-10 ms and occasional 50-200 ms spikes (power saving, scans, 2.4 GHz interference); 4G/5G adds 20-60
  ms RTT and more jitter. Delay-based netcode turns jitter into **slowdown or stutter for both players**, unlike
  rollback, so a stable link matters more than a low one. Advice for players: 5 GHz Wi-Fi or Ethernet on the PC,
  phone close to the router.
- Frame time is part of the latency: both machines must hold 60 fps steadily. A phone that drops to 50 fps in a
  fight slows the whole match. Measure on the phones in power-saver mode (project rule), and make the online
  option refuse or warn when the local frame time is not stable.
- Android-specific: Wi-Fi power save (`WifiManager.WifiLock` with `WIFI_MODE_FULL_LOW_LATENCY` on Android 10+),
  sustained performance mode, and keeping the network thread out of the big-core contention with the game thread.

### 3.6 Determinism (the condition for any online play)

Lockstep requires both machines to compute exactly the same game state from the same inputs, every frame. What our
lifted code does with floating point:

- **SSE** (about 14,000 scalar SSE arithmetic instructions in .text: most of the game's float math). Emitted as
  plain C float/double operations; the build uses `-ffp-contract=off`, no fast-math (`tools/lift/emit_sse.py:6`,
  `tools/android/build_native.sh:33,41`). IEEE add/sub/mul/div/sqrt are correctly rounded, so x86-64 and arm64
  give the **same bits**, and the same bits as the Windows build. Exception: `rcpss` (1 site) is emitted as an
  exact `1.0f / v` (`emit_sse.py:166-168`); real hardware returns a 12-bit approximation, so that one site differs
  from Windows (not between our builds).
- **x87** (about 7,500 arithmetic instructions, 892 `fldcw`). Emulated on a stack of doubles; with 24-bit precision
  every result is rounded to float (`runtime/include/usf/x87.h:1-9,23-25`), and Direct3D sets 24-bit precision
  (`dxvk_bridge.c:448`; start-up word 0x27F, `process.c:76`). Between our PC and ARM builds this is the same C
  code, so identical **except** where the emitter calls the host's libm: `fsin`, `fcos`, `fptan`, `fpatan`,
  `f2xm1`, `fyl2x` (`emit_x87.py:21` and following; 5 + 6 + 5 + 8 + 3 + 9 instructions in the exe). glibc and
  Android's bionic do not promise the same last bit for `sin`/`cos`/`atan`/`exp2`/`log2`; after rounding to float
  most differences vanish, but not all. Fix for our-build cross-play: our own portable, correctly rounded
  implementations for these few operations (e.g. CORE-MATH, MIT, or a small table-free routine of our own), used on
  both platforms. Note the C library's `sin()`/`cos()` the game calls are MSVC CRT code that we lifted, so they
  are deterministic already.
- **Versus Windows hardware** (only for 3.2): basic x87 operations match in 24-bit mode (double then float rounding
  equals direct float rounding for + - * / sqrt, because 53 >= 2*24 + 2), but the hardware keeps the 15-bit
  exponent range inside registers (overflow/denormal edge cases differ), 53/64-bit modes are not exact, and the
  hardware's `fsin`/`fcos`/`fpatan` values are not libm's. Plus `rcpss`. Unknown whether any of these sites are in
  the battle simulation.
- **Other sources of divergence:** uninitialised memory read by the simulation (our heap is not Windows' heap), time
  or frame-rate dependent code, thread timing (the loading threads), and the RNG seed exchange.

**How to verify (cheap, and before any network code):** the game's replays are input recordings
(`replays-swan.dat`, `%llu_REPLAY_%d.dat`). Add a `USF_STATE_HASH=1` option that hashes the battle state each
frame (the two fighters' structures, timer, RNG) and writes it to a file. Play the same replay on the PC and on a
phone and diff the hashes; then play a replay recorded by the Windows game (for 3.2). The project's difftest
tools (`docs/studies/difftest-1411.md`: original 32-bit code vs lifted code) can then pinpoint the first function
whose float result differs.

### 3.7 Option (d): Goldberg-style emulators (concepts only)

Goldberg's Steam emulator and similar projects replace `steam_api.dll` with their own implementation: interfaces
answered locally, the user id and name from a settings file, achievements and stats kept as local JSON, lobbies and
P2P emulated over UDP broadcast on a LAN (peers announce themselves, lobby data is gossiped, P2P packets travel over
UDP/TCP between the peers), and optionally a custom "lobby connect" by IP. Our offline layer is the same idea at
the HLE level (we answer the vtables directly instead of replacing a DLL), and 3.3/3.4 are its LAN design plus a
server. We do not vendor any of that code. The part we must not copy is the use such tools are often put to:
running a game without the Steam licence. Our port keeps needing the user's own installed files, and our network is
separate from Steam.

### 3.8 Step plan (online)

1. Read the `Comsys` input exchange (from the channel 1001 sender at 0x4e6e48) and the delay selection; write what
   the packets contain and how the delay is chosen (no code change).
2. `USF_STATE_HASH=1` + replay comparison PC vs phone (3.6). Fix libm-backed x87 operations if hashes diverge.
3. `steam_net.c` with an in-process loopback backend (two instances on one PC, `USF_DATA` separate): P2P channels,
   reliable/unreliable, `P2PSessionRequest_t`.
4. `steam_mm.c` with LAN discovery and direct IP; call results for lobby create / enter / list; Endless Battle
   between two PC instances, then PC <-> phone on the same Wi-Fi. Measure ping, delay frames, stutters, in
   power-saver.
5. Rendezvous + relay server (or GameNetworkingSockets), optional and self-hostable.
6. Only then, and opt-in: the real Steam backend on Linux (3.2), first against our own Linux build, then a Windows
   build under Proton on the same PC with the state hashes compared.

---

## Evidence index

- Our code: `runtime/src/hle_steam.c` (whole file, 226 lines), `runtime/src/dispatch.c:30-77,99-140`,
  `runtime/src/objects.c:41-66`, `runtime/src/hle.h:18-35,78-85`, `runtime/src/imports_list.h:68-74`,
  `runtime/src/hle_net.c:1-5,41-48`, `runtime/include/usf/x87.h:1-26`, `tools/lift/emit_x87.py:21`,
  `tools/lift/emit_sse.py:6,166-168`, `runtime/src/d3d9/dxvk_bridge.c:448`, `runtime/src/process.c:76`.
- SSFIV.exe strings (file offsets): `ACH_ID_GOOLD_OLD_TIMES` 0x532614, `ACH_ID_TRIAL_CLEAR_2` 0x532a50,
  `SteamUserStats()->RequestCurrentStats() - failed, %d` 0x532c74, `Received stats and achievements from Steam`
  0x532cbc, `Achievement '%s' unlocked!` 0x532d18, `StoreStats - success` 0x532d78, `SteamQosReq` 0x5494ac,
  `LEADER_BOARD_SKILL_RANKED_ONLINE_BATTLE` 0x54a584; RTTI names `AchievementEngine_Steam`, `Session_Steam`,
  `CommSystem_Steam`, `Peer_Steam`, `StorageStream_Steam`, `VoiceProcessor_Steam`; GFWL: `ID_DLG_TRANSFER_GFWL_PROFILE`.
- SSFIV.exe code: 0x409600 (SetAchievement), 0x409640 (stats received, 67-entry loop), 0x4098f3 (StoreStats),
  0x4e6bd5 / 0x4e6e48 / 0x4e7be8 / 0x4e881f (SendP2PPacket sites), 0x4fcaf6 + vtable 0x94b4cc (CCallback layout).
- steam_api.dll strings: the interface version list in 2.2.
- User's Steam cache (read, not copied): `appcache/stats/UserGameStatsSchema_45760.bin` (67 achievements, names and
  descriptions per language, icons, hidden flags).
