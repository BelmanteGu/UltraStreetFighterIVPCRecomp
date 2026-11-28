# Achievements and saves: a stable export for other apps on Android (2026-11-27)

**Goal (user's words, translated):** the achievements must work on Android and be recorded (which ones the player
earned, and when) in a place another app of the user's, **Stationz** (a backup / library app), can read, with names,
descriptions and an image when there is one. The save must have a well-documented location so Stationz can pull it,
upload it to the cloud, and push it back.

This is a study: no code was changed. It builds on [achievements-steam-online.md](achievements-steam-online.md)
(part 1 there: how the game reports achievements). Evidence: our code (`file:line`), SSFIV.exe read with `strings` /
`objdump` only (VA = file offset + 0x401600 for `.rdata`), and the user's own Steam folder (read, never copied).
Rules kept: no game content in git, no protection bypassed, the port still needs the user's own install.

## Summary

| Topic | Recommendation |
|---|---|
| Achievements | Implement `ISteamUserStats011` slots 6/7/8/9/10/12 in a new `steam_stats.c`: a local store, the callbacks 1102/1103 after `StoreStats`, and display names read from the user's own Steam schema file (binary KeyValues). |
| Names / icons source | PC: the Steam schema at `~/.local/share/Steam/appcache/stats/UserGameStatsSchema_45760.bin`. Android: a small **achievement pack** zip made on the user's PC by `tools/achievements_pack.py` (the schema file + the 134 icons fetched from Steam's public CDN), imported by the launcher. Fallback without a pack: the id, made readable. We do not ship or write texts. |
| Export format | **Stationz's own shape, Portuguese keys:** `conquistas.json` = `{"jogo": "ultra-street-fighter-iv", "conquistas": [{"id", "titulo", "texto", "imagem", "desbloqueada_em"}]}` and `saves.json` = `{"jogo", "saves": [{"arquivo", "papel", "modificado_em"}]}`, in `/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/`. `imagem` = absolute path of a local icon in `icones/` when the pack was imported, else the Steam CDN URL derived from the user's schema, else null. Written atomically (temp file + rename). |
| Access by Stationz | First: the fixed folder (Stationz, as a backup app, holds "all files access"). Second: an exported ContentProvider `io.github.belmantegu.usfivpc.stationz` guarded by a signature permission, for when it does not. |
| Saves | The progress is 314 Steam Remote Storage files (each with a 4-byte `.0` checksum twin) in `<data>/remote/`; settings and button maps in `<data>/drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/`. Mirror them to `saves/` in the shared folder on each write; Stationz pushes files back into `restaurar/` + `restaurar/pedido.json`, applied by the launcher while the game is closed, guarded by `jogo.lock`. |

---

## 1. Achievements end to end

### 1.1 How the game calls Steam

The interface is `STEAMUSERSTATS_INTERFACE_VERSION011` (from `steam_api.dll`'s strings; our object is labelled
`ISteamUserStats011`, `hle_steam.c:222`). The game reaches it through the `SteamUserStats` import (IAT 0x9316b8) and
keeps the pointer in `AchievementEngine_Steam` at `[this+0x18]`. SDK 1.2x slot order of v011 (MSVC thiscall; the
overloaded `GetStat`/`SetStat` pairs swap places in an MSVC vtable, irrelevant here because the game never calls
them):

| Slot (vtable offset) | Method | Called by the game? |
|---|---|---|
| 0 (+0x00) | `RequestCurrentStats()` | yes, state 2 of the engine (0x409937) |
| 1-4 | `GetStat` / `SetStat` (int, float) | no |
| 6 (+0x18) | `GetAchievement(name, bool *achieved)` | yes, 67 times when stats arrive (0x4096b2) |
| 7 (+0x1c) | `SetAchievement(name)` | yes, the unlock (0x409626) |
| 8 (+0x20) | `ClearAchievement(name)` | no (we keep it for testing) |
| 9 (+0x24) | `GetAchievementAndUnlockTime(name, bool *, uint32 *time)` | no (we answer it anyway) |
| 10 (+0x28) | `StoreStats()` | yes, state 5 when dirty (0x409910) |
| 11 (+0x2c) | `GetAchievementIcon(name)` -> int image handle | **no** call site: the game never shows icons |
| 12 (+0x30) | `GetAchievementDisplayAttribute(name, key)` | yes, keys `"name"` (0x9342b4) and `"desc"` (0x9342ac), 134 times per boot (0x4096c4, 0x4096ed) |

The engine (`Dimps::CsSys::AchievementEngine_Steam`), read from the code:

- **Table:** 67 entries of 0x18c bytes from `this+0x1c`: `+0` index, `+4` the API name (`ACH_ID_*`), `+8` the display
  name (0x80 bytes), `+0x88` the description (0x100 bytes), `+0x188` the achieved flag. The names are copied with
  `_snprintf(buf, n, "%s", GetAchievementDisplayAttribute(...))` (0x4096d5 / 0x409701): **a NULL return is formatted
  as `(null)`**; our layer must always return a valid string.
- **State machine** (0x4098f0): state 2 calls `RequestCurrentStats` and moves to 3 when it returns true; the
  `UserStatsReceived_t` handler (0x409640) checks `m_nGameID == {45760, 0}` against `[this+9]` and
  `m_eResult == 1`, logs "Received stats and achievements from Steam", loops 67 times (`GetAchievement` + two
  display attributes + the listener's slot 0 `(index, achieved)`), and sets state 4; state 4 calls the listener's
  slot 1 and moves to 5; state 5 calls `StoreStats` whenever the dirty flag `[this+8]` is set, and **keeps the flag
  set while `StoreStats` returns false** (0x409912: `dirty = !result`), so a failing store retries every frame.
- **Unlock** (0x409600, `ret 4`, argument = index): sets the entry's achieved byte, calls `SetAchievement(name)`,
  sets dirty. The game decides when (its own conditions); Steam is only told.
- **`UserStatsStored_t` handler** (0x409950): `m_eResult == 1` -> logs "StoreStats - success" (0x934378); `== 8`
  (invalid param) -> "StoreStats - some failed to validate" and re-runs the received handler; else "StoreStats -
  failed, %d".
- **`UserAchievementStored_t` handler** (0x4097a0): checks the game id; if `m_nMaxProgress` (`+0x90`) is 0, logs
  "Achievement '%s' unlocked!" (name at `+9`), finds the index by `strcmp` and calls the listener's slot 3
  `(index)`; otherwise logs the progress line. Its `GetCallbackSizeBytes` returns 0x98 (0x409a40).
- All these log lines go through `OutputDebugStringA` (IAT 0x931278), which our runtime prints as `[debug] ...` on
  stderr (`hle_k32_misc.c:94`): a free test oracle.

No UI of the game lists achievements (no `.gfx`/`.emz` name refers to them; the PC build relied on the Steam
overlay), so the names copied into the table are only kept in memory. **Showing them is our job** (toast + launcher
list + export).

### 1.2 What our layer must answer

Today (`hle_steam.c:94-104,209-211`): stats "received", `GetAchievement` always false, `SetAchievement` /
`StoreStats` return 1 and drop the data, slot 12 has no handler (NULL), and no 1102/1103 is ever posted.

New behaviour (`steam_stats.c`):

| Call | Answer |
|---|---|
| `RequestCurrentStats` | as today: post 1101 `UserStatsReceived_t` (24 bytes: `m_nGameID` u64 = 45760, `m_eResult` = 1 at `+8`, `CSteamID` at **`+16`**: Steam's callback structs use `pack(8)` on Windows, so today's write at `+12`, `hle_steam.c:99`, is misplaced; harmless because the game reads only `+0..+11`). Return 1. |
| `GetAchievement(name, *b)` | 1 and `*b` = unlocked from the store; 0 for an unknown name. |
| `GetAchievementAndUnlockTime(name, *b, *t)` | same, plus the Unix time. |
| `SetAchievement(name)` | if new: mark unlocked, time = now (UTC), remember it as "pending"; return 1 (0 for an unknown name). |
| `ClearAchievement(name)` | clear (used by the launcher's "reset", never by the game). |
| `StoreStats()` | write the store atomically; post 1102 `UserStatsStored_t` (16 bytes: game id, `m_eResult` = 1) and, for each pending id, 1103 `UserAchievementStored_t` (0x98 bytes: game id, `m_bGroupAchievement` = 0 at `+8`, name at `+9` (128 bytes), `m_nCurProgress` = 0 at `+0x8c`, `m_nMaxProgress` = 0 at `+0x90`); queue a toast and refresh the export (section 3). Return 1. If the write fails, return 0 (the game retries next frame). |
| `GetAchievementDisplayAttribute(name, key)` | `"name"` / `"desc"` in the chosen language, `"hidden"` -> `"0"`/`"1"`; never NULL (`""` for an unknown key, the readable id for a missing name). Strings are allocated once in guest memory and cached (134 calls per boot). |
| `GetAchievementIcon(name)` | 0 (no image handle; the game does not call it). |
| `GetNumAchievements` / `GetAchievementName(i)` (not in v011's game calls) | not needed. |

Language: `ISteamApps::GetCurrentGameLanguage` answers `"english"` (`hle_steam.c:90`) and that keeps the game's
own UI language as it is. The achievement texts use a separate choice: `USF_ACH_LANG` (the Android launcher sets it
from the device locale; `pt-BR` -> Steam's `brazilian`), else `english`.

Callback delivery: post 1102 and 1103 through the existing queue (`post_callback`, `hle_steam.c:48-50`), delivered
in the next `SteamAPI_RunCallbacks` (`hle_steam.c:52-66`). While touching it, call `CCallbackBase::Run(void *)` at
vtable slot **1**, not slot 0 (the MSVC overload order; see 2.5 of the earlier study): today slot 0
`Run(p, bool, hCall)` is called with one argument and only works because `guest_thiscall` restores `esp`.

### 1.3 The unlock moment, as the player sees it

1. The game's condition fires -> 0x409600 -> our `SetAchievement` (store marked, time recorded).
2. Next frame, state 5 -> our `StoreStats` -> store written, export refreshed, toast queued, 1102 + 1103 posted.
3. Next `SteamAPI_RunCallbacks` -> the game logs `StoreStats - success` and `Achievement 'ACH_ID_...' unlocked!`.
4. Our overlay (drawn before Present, `runtime/src/d3d9/dxvk_present.c`, as planned in the earlier study 1.3 step 4)
   shows "Achievement unlocked: <name>" for 4 s with the icon when the pack has it.
5. Next boot: 1101 -> 67 `GetAchievement` calls answer from the store, the game's table matches.

Reachability: 67 achievements; about 23 need online modes (`NETBATTLE_*`, `RANKMATCH_*`, `ENDLESSBATTLE_*`,
`TEAMBATTLE_*`, `RANKING_FOLLOW`, and `COMPLETE`), so offline the player can earn about 44. The export marks the
online ones (`onlineOnly`, our own classification by id prefix).

---

## 2. Names, descriptions and icons without shipping them

### 2.1 What exists where

| Source | Contents | Verdict |
|---|---|---|
| SSFIV.exe | only the 67 API ids (file offsets 0x532614..0x532c64) and the log lines; no names, no descriptions, no images; GFWL remnants are dialog ids only (`ID_DLG_TRANSFER_GFWL_PROFILE`) | ids only |
| Game data (`resource/`, `archive/`, `dlc/`, `patch*/`) | no file named after achievements or trophies (searched names); the Xbox/GFWL builds kept them in the platform's own metadata, not in game data | nothing |
| User's Steam schema `~/.local/share/Steam/appcache/stats/UserGameStatsSchema_45760.bin` (140,337 bytes here) | binary KeyValues; all 67 with names and descriptions in **13 languages, `brazilian` (pt-BR) included, 67/67**, plus `token`, `hidden`, `icon`, `icon_gray` | **the source** |
| Steam's public CDN | the icons, by the file names in the schema: `https://cdn.akamai.steamstatic.com/steamcommunity/public/images/apps/45760/<icon>` (checked: `200 OK`, `image/jpeg`, 3,767 bytes for one 64x64 icon) | icons |
| Steam client cache on disk | `appcache/librarycache/45760/` has only the library art; achievement icons are not cached locally | no |
| User's unlocks `appcache/stats/UserGameStats_<account>_45760.bin` | here 38 bytes (`cache/crc/PendingChanges`, no unlocks on this account) | optional import later |

### 2.2 The schema file format (as read from the user's file)

Binary KeyValues: a stream of `type byte, NUL-terminated key, value`; type 0 = subsection (ends with byte 8),
1 = string (NUL-terminated UTF-8), 2 = int32, 3 = float32, 4 = pointer/uint32, 7 = uint64, 8 = end of section.
The tree here:

```
"45760" {
  "stats" {
    "1" { "bits" {} "type" "ACHIEVEMENTS" }
    "2" { "type" "ACHIEVEMENTS"
          "bits" { "0" { "name" "ACH_ID_COMPLETE"
                         "display" { "name" { "english" "..." "brazilian" "..." ... "token" "NEW_ACHIEVEMENT_2_0_NAME" }
                                     "desc" { ...same languages... }
                                     "hidden" (int32) 0
                                     "icon"      "b8af75a04cd5dab4479e2e250130205e9105088e.jpg"
                                     "icon_gray" "2c9e7bf7f8e8fbfc50bf92fdcfb063e94d1f56c4.jpg" } }
                   "1" { ... } ... 32 bits }
    "3" { 32 bits }  "4" { no bits }  "5" { 3 bits }          -> 32 + 32 + 3 = 67
  }
  "version" (int32) 19
}
```

Languages present: `english german french italian koreana spanish schinese russian japanese polish dutch czech
brazilian` (+ `token`, a Steam localization key, skipped). None is hidden (`hidden` = 0 for all 67). `icon` is the
colour (unlocked) image, `icon_gray` the locked one. Note `type` is the string `"ACHIEVEMENTS"` here, not the int 4
of the older format: a reader must accept both. (The earlier study's "5 `bits` stats of type 4" is corrected by
this.) Steam language -> BCP-47 for the export: english en, german de, french fr, italian it, koreana ko, spanish
es, schinese zh-Hans, russian ru, japanese ja, polish pl, dutch nl, czech cs, brazilian pt-BR.

### 2.3 Options for Android (no Steam client there)

| Option | Pros | Cons |
|---|---|---|
| A. Launcher imports the raw `.bin` (user copies it from the PC) | one file, exact data, all languages | no icons; the user must find a hidden Steam folder |
| B. **Achievement pack** zip from a PC tool: the `.bin` + 134 icons from the CDN | names, descriptions, all languages and icons in one import; made from the user's own Steam login; no new Android permission | needs the PC once (the user already packs the game on the PC: `tools/pack_game.py`) |
| C. Launcher downloads icons itself | no PC step for icons | needs the `INTERNET` permission, which the APK does not have today (`AndroidManifest.xml:17-20`) |
| D. Texts written by us | no dependency | 67 x 2 texts x languages to write; they would differ from what players know; still no icons |
| E. Fallback: readable id (`ACH_ID_TRIAL_CLEAR_0` -> "Trial Clear 0") | always works | not the real names |

**Recommendation: B, with A accepted by the same import button and E as the fallback.** `pack_game.py` can add the
pack automatically when it finds the schema file (opt-in flag `--with-achievements`, so a pack stays the user's own
data and never enters git: `tools/check_repo.py` already refuses game content; add `*.bin` under `stats/` and the
pack zip name to its patterns). D is not worth it; C can come later as an opt-in.

Pack layout (`usfiv-achievements-pack.zip`):

```
pack.json                         {"packVersion":1, "steamAppId":45760, "schemaVersion":19, "createdAt":"...", "icons":134}
UserGameStatsSchema_45760.bin     copied from the user's Steam appcache/stats/
icons/<sha1>.jpg                  134 files (67 icon + 67 icon_gray), about 4 KB each, about 0.5 MB in all
```

The launcher extracts it to `<data>/achievements/` (Android: `/sdcard/Android/data/io.github.belmantegu.usfivpc/
files/data/achievements/`; PC: `~/.local/share/usfiv-pc/achievements/`). On PC the runtime reads the schema directly
from the Steam folder when the pack is absent.

---

## 3. The exported format for other apps

### 3.1 Where: the folder and Android 11+ storage rules

Facts that decide it:

- `/sdcard/Android/data/<pkg>/` (our `g_data_dir` on Android: `GameFiles.java:56`, passed to the runtime as argv[2]
  in `GameActivity.java:53`) is **not readable by other apps on Android 11+**, not even with "all files access" (that
  permission excludes `Android/data` and `Android/obb`), and on Android 13+ not through the system file picker either.
  So the data must be **mirrored** somewhere shared.
- Shared storage `Documents/`: on Android 11+ an app may create files there through plain file paths without any
  permission, but only the creating app (or an app with "all files access") can read non-media files (`.json`,
  `.zip`) another app created; after a reinstall our app no longer owns its old files. Our launcher already declares
  `MANAGE_EXTERNAL_STORAGE` (`AndroidManifest.xml:18`) and asks for it when the game folder is outside the app
  (`GameFiles.java:72-81`); with it granted, ownership does not matter.
- Android 10 (our `minSdkVersion` 29) runs with `requestLegacyExternalStorage` (`AndroidManifest.xml:31`): writing to
  `Documents/` needs `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="29"` (not declared today).
- A backup app like Stationz almost always holds "all files access" (it has to read many apps' exports), so a fixed
  path is the simplest contract; a ContentProvider covers the case where it does not.

**Decision:**

- **Fixed folder:** `/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/`
  (`Environment.getExternalStoragePublicDirectory(DIRECTORY_DOCUMENTS) + "/Stationz/" + jogo`). The folder name is
  the `jogo` value of the JSON files. Stationz discovers every game by scanning `Documents/Stationz/*/conquistas.json`
  and `Documents/Stationz/*/saves.json`; the user's other ports use the same convention with their own `jogo`.
- **Writer:** the runtime (native, same uid as the launcher) writes the files; the launcher passes the folder in
  `USF_EXPORT_DIR` when it can write there (all files access granted, or Android 10 with the write permission), and
  rewrites everything once at each start (reconcile). If the folder is not writable, the same tree exists under
  `<data>/export/` and is served by the provider.
- **ContentProvider (second step):** authority `io.github.belmantegu.usfivpc.stationz`, `exported="true"`, read and
  write guarded by a permission `io.github.belmantegu.permission.GAME_EXPORT` with `protectionLevel="signature"`
  (both apps signed with the user's key). Read-only URIs mirror the folder
  (`content://io.github.belmantegu.usfivpc.stationz/conquistas.json`, `/saves.json`, `/icones/<file>`,
  `/saves/<path>`); `openFile("restaurar/<path>", "w")` accepts pushed files (4.5). Paths inside the JSON stay the
  shared-folder paths; a provider client maps `<folder>/x` to `content://.../x`. Stationz needs
  `<queries><provider android:authorities="io.github.belmantegu.usfivpc.stationz"/></queries>` (package visibility,
  Android 11+). Discovery: `<meta-data android:name="io.github.belmantegu.stationz.jogo"
  android:value="ultra-street-fighter-iv"/>` on the provider, found with `PackageManager.queryContentProviders`.
- PC: the same tree in `~/.local/share/usfiv-pc/export/` (or `USF_EXPORT_DIR`); the JSON then holds PC paths.

### 3.2 Folder layout

```
Documents/Stationz/ultra-street-fighter-iv/
  conquistas.json                  achievements: THE file Stationz reads (3.3)
  saves.json                       which save files to pull / push (4.4)
  icones/ACH_ID_HIT_EX.jpg         unlocked image (copied from the pack's <icon> sha1 file)
  icones/ACH_ID_HIT_EX_bloqueada.jpg   locked image (<icon_gray>)
  saves/...                        mirror of the save set (4.3)
  restaurar/                       files pushed back by Stationz + pedido.json (4.5)
  backups/                         the launcher's automatic pre-restore backups (last 3)
  jogo.lock                        present while the game runs (3.5)
  LEIA-ME.txt                      plain-text description of the folder (pt-BR + English)
```

### 3.3 `conquistas.json` (Stationz's shape)

The shape is the one Stationz expects, with Portuguese keys, exactly:

| Key | Type | Meaning |
|---|---|---|
| `jogo` | string | game id, `"ultra-street-fighter-iv"` (also the folder name) |
| `conquistas` | array | one object per achievement, all 67, in the game's order (the schema's stat/bit order) |
| `conquistas[].id` | string | the Steam API name, stable key (`"ACH_ID_TRIAL_CLEAR_0"`) |
| `conquistas[].titulo` | string | name in the device language (pt-BR -> Steam's `brazilian`; any language the schema lacks -> `english`); without a schema the readable id (`"Trial Clear 0"`) |
| `conquistas[].texto` | string | description, same language rule; `""` without a schema |
| `conquistas[].imagem` | string or null | see below |
| `conquistas[].desbloqueada_em` | string or null | ISO-8601 UTC with `Z` (`"2026-11-29T20:00:00Z"`) when earned; `null` when locked (always present, so a reader needs no "absent" case; a reader should still treat absent as locked) |

**`imagem`, which and why:**

1. **Local file (preferred)**: the absolute path of the copy in the export folder,
   `/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/icones/ACH_ID_X.jpg` (unlocked) or
   `.../icones/ACH_ID_X_bloqueada.jpg` (locked), when the achievement pack was imported (2.3). Works offline,
   loads instantly, and does not depend on a URL staying alive. Absolute, like the save paths, so Stationz needs no
   base-path logic.
2. **Steam CDN URL (fallback)**: when there are no local icons but the schema is there,
   `https://cdn.akamai.steamstatic.com/steamcommunity/public/images/apps/45760/<icon>.jpg` (or `<icon_gray>` when
   locked). Legitimately derivable: the file name is in the user's own Steam schema, and this is the public URL
   Steam's own store and community pages use for these images (checked: one returns `200 image/jpeg`). It needs
   network on Stationz's side; nothing is downloaded by our app.
3. **null**: no schema at all (the fallback `titulo`).

The image follows the state: colour icon once unlocked, grey icon while locked (what Steam shows), so Stationz can
display `imagem` as is.

Extra keys: the file may also carry `"versao": 1` (format version, bumped only for a change of meaning) and
`"atualizado_em"`. **Stationz must ignore keys it does not know**, which lets the format grow without breaking it.

Example (titles and texts are placeholders here on purpose: the real ones come from the user's own schema at run
time and are not written into this repository):

```json
{
  "jogo": "ultra-street-fighter-iv",
  "versao": 1,
  "atualizado_em": "2026-11-29T20:00:02Z",
  "conquistas": [
    {
      "id": "ACH_ID_TRIAL_CLEAR_0",
      "titulo": "<nome em pt-BR, do schema do Steam do usuário>",
      "texto": "<descrição em pt-BR, do schema>",
      "imagem": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/icones/ACH_ID_TRIAL_CLEAR_0.jpg",
      "desbloqueada_em": "2026-11-29T20:00:00Z"
    },
    {
      "id": "ACH_ID_HIT_EX",
      "titulo": "<nome em pt-BR>",
      "texto": "<descrição em pt-BR>",
      "imagem": "https://cdn.akamai.steamstatic.com/steamcommunity/public/images/apps/45760/<sha1 do icon_gray>.jpg",
      "desbloqueada_em": null
    },
    {
      "id": "ACH_ID_NETBATTLE_WIN_0",
      "titulo": "Netbattle Win 0",
      "texto": "",
      "imagem": null,
      "desbloqueada_em": null
    }
  ]
}
```

(The three entries show the three `imagem` cases; a real file uses one case for all entries, the one its data
allows.)

What the format leaves out on purpose (kept in our private store, can be added as extra keys later): the other 12
languages, the hidden flag (0 for all 67), the "online only" mark (23 ids), progress (the game has none, 1.1).

### 3.4 Writing rules

- **Atomic:** write `conquistas.json.tmp` in the same folder, `fflush` + `fsync`, `rename` over the old one (atomic
  within one directory, also on the FUSE-backed `/storage/emulated/0`). Icons are copied before the JSON that names
  them. A reader that gets a parse error retries after 1 s.
- **When:** at boot after the store is loaded (so the file exists once the game ran), after each successful
  `StoreStats` with a change, on the launcher's pack import / reset, and by the launcher at start. Never per frame.
- **Source of truth:** `<data>/achievements/state.json` (private: `{"version":1,"unlocked":{"ACH_ID_X":
  1764446400}}`, Unix seconds), written atomically by `StoreStats`. The export is derived from it + the schema;
  deleting the export loses nothing.
- **Encoding:** UTF-8 without BOM, LF, 2-space indent; JSON escaping for `"`, `\` and control characters; the
  schema's UTF-8 copied as is. Size about 15 KB.

### 3.5 `jogo.lock` (also used by the saves, 4.5)

Written by the runtime at start, removed at a clean exit:
`{"pid":12345,"iniciado_em":"2026-11-29T19:00:00Z","pulso":"2026-11-29T19:59:00Z"}`, `pulso` (heartbeat) rewritten
every 60 s. Stationz treats the game as running when the file exists and `pulso` is under 3 minutes old (it cannot
check another app's pid). A stale lock (crash, process killed by Android) is ignored by readers and replaced at the
next start.

---

## 4. Saves

### 4.1 How the game stores data (traced)

- **Progress = Steam Remote Storage.** The save system is `SaveDataIO_Steam` / `SaveDataControllerWin32` (RTTI
  strings at file offsets 0x64da90, 0x6567bc); the state names `save_start`, `save_doSave`, `load_waitForSteamSync`,
  `ID_Q_SAVE_SYNCING` (0x533268..0x5332e4). It calls `ISteamRemoteStorage012` through the `SteamRemoteStorage`
  import (IAT 0x9316c4): for each file, `FileWrite(name, data, size)` (slot 0) and a 4-byte checksum twin
  `name + ".0"` (suffix string 0x934854 at 0x4136fd): checksum by 0x6c9aa0, `FileDelete` (slot 3) then
  `FileWrite(name.0, &sum, 4)`; on load `FileExists` (slot 10), `GetFileSize` (slot 12), `FileRead` (slot 1) of the
  twin (0x413835..0x41389e). File names come from the prefix `SSF4_SaveData` (0x94a074, used at 0x4dc825) and the
  names `save.dat`, `save-swan.dat`, `replays-swan.dat`, `LIST` (0x9345e0..0x93460c) plus the numbered replay
  slots. Real Steam keeps them as `userdata/<account>/45760/remote/CAPCOM/SUPERSTREETFIGHTERIV/SSF4_SaveData/<name>`
  (seen in the user's Steam folder and its `remotecache.vdf`), so the game passes names containing `/`.
- **Our layer** maps Remote Storage to local files, replacing `/` and `\` with `_` (`hle_steam.c:113-121`), in
  `<data>/remote/`: `rs_write` (`hle_steam.c:122-132`) writes the whole file at once with `fopen("wb")` (not
  atomic today), `rs_read` / size / exists / delete / timestamp / count / list (`hle_steam.c:133-203`), quota
  100 MB (`hle_steam.c:167`), cloud "enabled" (slots 18/19 return 1, `hle_steam.c:206`; the header comment
  `hle_steam.c:8` saying "disabled" is out of date).
- **Settings = Documents.** `SHGetFolderPathA(CSIDL_PERSONAL)` (called at 0x41ac14 with 5 and at 0x780dde with
  0x8005 = `CSIDL_PERSONAL | CSIDL_FLAG_CREATE`) + `CAPCOM\SUPERSTREETFIGHTERIV\config.ini` (string 0x93375c, used
  at 0x404e94), the controller maps `input\<device>#<n>.ctrlsav` (`X_INPUT_DEVICE`, `%s#%d.ctrlsav` at file offset
  0x54b374) and `raw_video\` (0x94a3e0, the YouTube replay recorder). Ours maps `CSIDL_PERSONAL` to
  `C:\Users\player\Documents` (`hle_k32_file.c:433-447`) and any non-game `C:` path to `<data>/drive_c/`
  (`hle_k32_file.c:30-32,55-81`).
- **Other:** `\CAPCOM\SFTK\savedata\` (0x936160, used at 0x41ac5f after the `CSIDL_PERSONAL` call) is the old GFWL
  save location read once by `transfer_gfwl_profile_to_steam_start`; nothing is written there. Writes the game makes
  inside its own folder (`test\system.log`) go to `<data>/game/` (`hle_k32_file.c:83-89`), logs only.

### 4.2 Every file, its role, and what to back up

`<data>` = `~/.local/share/usfiv-pc` on Linux (`process.c:24,370-374`, or `USF_DATA`), and
`/storage/emulated/0/Android/data/io.github.belmantegu.usfivpc/files/data` on Android (`GameFiles.java:56`).
Sizes from this PC's data folder.

| Path under `<data>` | Role | Size | Back up |
|---|---|---|---|
| `remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_save.dat` (+ `.0`) | main progress and options (magic `S41`, an `OPT` chunk) | 74,328 + 4 | **yes** |
| `remote/..._save-swan.dat` (+ `.0`) | Ultra ("swan") progress (magic `US4`) | 51,042 + 4 | **yes** |
| `remote/..._replays-swan.dat` (+ `.0`) | replay list for the Ultra build (magic `SRL`) | 44,070 + 4 | **yes** |
| `remote/..._LIST` (+ `.0`) | replay slot index (300 entries) | 75,958 + 4 | **yes** |
| `remote/..._0` .. `..._309` (+ `.0`) | replay slots, 51,200 bytes each (all written when the save is created) | 15.9 MB | yes (replays; all 310 must match `LIST`) |
| `drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/config.ini` | display / graphics settings | 480 | yes (settings) |
| `.../SUPERSTREETFIGHTERIV/input/*.ctrlsav` | button mapping per controller | 616 each | yes (settings) |
| `.../SUPERSTREETFIGHTERIV/raw_video/` | replay video capture scratch | empty | no |
| `achievements/state.json` (new) | our unlock store | < 4 KB | **yes** |
| `achievements/` pack files (new) | schema + icons, re-importable | ~0.6 MB | no (re-import) |
| `game/` | copies of files the game wrote in its own folder (logs) | small | no |
| `env.txt`, `gpu_driver/` (Android) | developer settings, an imported GPU driver | varies | no |
| app files outside `data/`: `files/usfiv_settings.ini` (launcher options, `Game.java:45-47`), SharedPreferences (touch layout) | the port's own settings | small | optional (export as `saves/port/`) |

So the **save set** = all of `remote/` + `drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/` (without
`raw_video/`) + `achievements/state.json`: about 16.3 MB, 640 files. Every file and its `.0` twin must travel
together (the checksum is checked on load). The layout is the same on PC and Android, so a set moves between them
unchanged. Importing a real Steam save = copying `SSF4_SaveData/<name>` to `remote/CAPCOM_SUPERSTREETFIGHTERIV_
SSF4_SaveData_<name>` (the user's Steam and our `save.dat` have the same size, 74,328; whether the save embeds the
Steam id was not checked: test before promising it).

Today's launcher backup (`LauncherActivity.java:220-221,435-442`, `GameFiles.java:260-281`, `SaveBackup.java:18-89`)
zips the **whole** `data/` folder (also `gpu_driver/`, `game/`, `env.txt`) through the system file picker and
restores it with an atomic folder swap. It works but is broader than the save set; it should use the set above.

### 4.3 Mirror for Stationz

`saves/` in the export folder keeps the save set with the same relative paths as `<data>`:

```
saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_save.dat      (+ .0, and the others)
saves/drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/config.ini
saves/drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/input/X_INPUT_DEVICE#0.ctrlsav
saves/achievements/state.json
```

- The runtime mirrors a file right after the game writes it (`rs_write`, and `CloseHandle` of a file under the
  settings folder): copy to `name.tmp`, rename; then rewrites `saves.json`. A burst (the first save writes 628
  files) is coalesced: a small worker thread mirrors 2 s after the last write, so the game thread never waits on
  `/sdcard`.
- The launcher does a full reconcile at start (copy what differs by size/mtime, delete what is gone).
- `rs_write` itself should become atomic too (write `name.tmp`, rename), so a crash mid-save cannot leave a torn
  `save.dat` in `<data>`.

### 4.4 `saves.json` (same spirit as `conquistas.json`)

| Key | Type | Meaning |
|---|---|---|
| `jogo` | string | `"ultra-street-fighter-iv"` |
| `restaurar` | string | absolute path of the folder where Stationz puts files to push back (4.5) |
| `saves` | array | every file of the save set, one object each |
| `saves[].arquivo` | string | absolute path of the mirrored file, the one to pull (`.../saves/<relative path>`) |
| `saves[].papel` | string | `progresso`, `checksum`, `indice-replays`, `replay`, `configuracao`, `controles`, `conquistas` |
| `saves[].modificado_em` | string | ISO-8601 UTC of the last write |
| `saves[].tamanho`, `saves[].sha256` | int, string | optional: lets Stationz upload only what changed and verify a download |

The path to push a file back is `restaurar` + the part of `arquivo` after `/saves/` (same relative path), so one
list serves both directions. Extra keys `versao` / `atualizado_em` as in 3.3; unknown keys ignored.

```json
{
  "jogo": "ultra-street-fighter-iv",
  "versao": 1,
  "atualizado_em": "2026-11-29T20:00:03Z",
  "restaurar": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/restaurar",
  "saves": [
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_save.dat",
      "papel": "progresso", "modificado_em": "2026-11-29T19:58:41Z", "tamanho": 74328, "sha256": "<hex>" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_save.dat.0",
      "papel": "checksum", "modificado_em": "2026-11-29T19:58:41Z", "tamanho": 4 },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_save-swan.dat",
      "papel": "progresso", "modificado_em": "2026-11-29T19:58:41Z" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_LIST",
      "papel": "indice-replays", "modificado_em": "2026-11-22T12:31:39Z" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/remote/CAPCOM_SUPERSTREETFIGHTERIV_SSF4_SaveData_17",
      "papel": "replay", "modificado_em": "2026-11-22T12:31:23Z" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/config.ini",
      "papel": "configuracao", "modificado_em": "2026-11-27T19:43:00Z" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/input/X_INPUT_DEVICE#0.ctrlsav",
      "papel": "controles", "modificado_em": "2026-11-15T22:20:00Z" },
    { "arquivo": "/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/saves/achievements/state.json",
      "papel": "conquistas", "modificado_em": "2026-11-29T20:00:00Z" }
  ]
}
```

(Shortened: the real list has all 640 files, every data file followed by its `.0` twin.)

### 4.5 Restore semantics (push from Stationz)

- **Never while running.** The game reads the save once at boot and rewrites it at any time; a file replaced under
  it is lost or overwritten. Restore is safe when the game is closed (`jogo.lock` absent or stale, 3.5).
- **Stationz never writes `saves/` or `<data>`.** It copies the files to restore into `restaurar/` with the same
  relative paths as under `saves/`, then writes `restaurar/pedido.json` **last**:
  `{"jogo":"ultra-street-fighter-iv","criado_em":"2026-11-29T21:00:00Z","origem":"stationz","modo":"substituir"}`.
  Through the provider: `openFile("restaurar/<path>", "w")` for each. (Files Stationz creates in `Documents/` are
  owned by Stationz: our launcher can read them only with "all files access"; without it, the provider is the only
  way in.)
- **The launcher applies it** at its next start, before the game can start (and refuses while `jogo.lock` is fresh):
  checks `pedido.json`, that every file is inside the save set and every data file comes with its `.0` twin (sizes
  and, when given, the SHA-256 Stationz recorded); writes `backups/antes-de-restaurar-<time>.zip` of the current set
  (keeps 3); stages into `<data>.restore/` and swaps per top folder (the pattern of `SaveBackup.restore`,
  `SaveBackup.java:48-89`, limited to `remote/`, the settings folder and `achievements/state.json`); empties
  `restaurar/` and writes `restaurar/resultado.json` (`{"resultado":"ok"|"erro","mensagem":...,"aplicado_em":...}`);
  asks once with a dialog ("Restore the saves sent by Stationz on <date>?") so a restore is never silent. Then the
  mirror and both JSON files are rewritten.
- **Achievements on restore:** the save files are replaced, but the unlock store is **merged** (union of unlocks,
  earliest time kept), so restoring an older save never removes an achievement already earned.
- **Version check:** a `pedido.json` or `state.json` with a `versao` newer than the launcher knows is refused with a
  clear message.

---

## 5. Implementation plan

Each file stays under 700 lines (project rule). Sizes are estimates.

| Step | Files | Size | What |
|---|---|---|---|
| 1 | `runtime/src/steam_schema.c` + `.h` (new) | ~200 | binary KeyValues reader (types 0/1/2/3/4/7/8, bounds-checked), walks `stats/*/bits/*`, builds 67 records `{id, statId, bit, hidden, icon, iconGray, names[13], descs[13]}`; looks in `<data>/achievements/` then `~/.local/share/Steam/appcache/stats/` (Linux) |
| 2 | `runtime/src/steam_stats.c` (new), `hle_steam.c` (~-20/+15) | ~300 | the store (`state.json`, atomic), slots 6/7/8/9/10/12 (1.2), callbacks 1102/1103, UserStatsReceived_t layout fix, callback slot 1 fix, `USF_ACH_LANG`, `USF_ACH_RESET=1` for tests; table `t_stats` moves here |
| 3 | `runtime/src/ach_export.c` (new) | ~250 | writes `conquistas.json` (3.3), copies icons to `icones/<id>[_bloqueada].jpg`, `jogo.lock` + heartbeat, atomic writes, `USF_EXPORT_DIR` (default `<data>/export`) |
| 4 | `runtime/src/save_mirror.c` (new), `hle_steam.c` `rs_write` (~+15), `hle_k32_file.c` close hook (~+10) | ~250 | atomic `rs_write`; debounced mirror of the save set; `saves.json` with SHA-256 (a small public-domain SHA-256, ~120 lines, or the one DXVK/etcpak may already bring: check) |
| 5 | `runtime/src/d3d9/ach_toast.c` (new), hook in `dxvk_present.c` | ~250 | the toast (earlier study 1.3 step 4), icon from the pack (JPEG decode: `stb_image`, already vendored? else draw text only) |
| 6 | `tools/achievements_pack.py` (new), `tools/pack_game.py` (+~20), `tools/check_repo.py` (+2 patterns) | ~150 | the pack (2.3): copies the user's schema, `--icons` fetches the 134 images from the CDN into the zip; output outside the repo |
| 7 | `android/java/.../usfivpc/Achievements.java` (new) | ~250 | import a pack or a raw `.bin` (SAF picker), list screen with the ds widgets (unlocked / locked, icons, time), reset (debug only) |
| 8 | `android/java/.../usfivpc/ExportFolder.java` (new), `GameActivity.java` (+~10: `USF_EXPORT_DIR`, `USF_ACH_LANG`), `LauncherActivity.java` (+~30) | ~250 | folder writable check / permission flow, start-up reconcile, `LEIA-ME.txt`, the `restaurar/` restore (4.5), backup of the save set only |
| 9 | `android/java/.../usfivpc/StationzProvider.java` (new), `AndroidManifest.xml` (+~15: provider, permission, `WRITE_EXTERNAL_STORAGE` max 29) | ~200 | the provider (3.1) |
| 10 | `docs/SAVES.md` (new, short: 4.2 + 3.3 + 4.4 for Stationz's side), `docs/BUILDING.md` (env table +3), `docs/PROGRESS.md` | - | the save locations for the user and for Stationz's developer; screenshots of the toast and list |

Order: 1-3 (achievements work and export on PC) -> 6-7 (Android names/icons) -> 4 and 8 (saves) -> 5 (toast) -> 9
(provider). Steps 1-4 are pure runtime and testable headless on the PC.

## 6. Test plan

Rules: headless and muted (`USF_HEADLESS=1`), `nice -n 19`, at most 4 build jobs, runs of at most 60 s, a separate
`USF_DATA` per test so the user's own data folder is never touched.

**PC**

1. Schema reader: a unit run against the user's `UserGameStatsSchema_45760.bin` (read in place): 67 records, 13
   languages each, 134 icon names, ids equal to the exe's 67 strings; a truncated copy (in the scratch folder) must
   fail cleanly.
2. Boot to the menu: the log shows 134 `GetAchievementDisplayAttribute` calls returning non-empty strings, no `NOT
   IMPLEMENTED ISteamUserStats011::12`; `export/conquistas.json` exists, parses (`python3 -I -m json.tool`), has 67
   entries, every `desbloqueada_em` null.
3. Unlock: a scripted Trial run (`USF_INPUT`) that clears the first trial, or `USF_ACH_TEST=ACH_ID_TRIAL_CLEAR_0`
   (debug hook calling the game's own unlock 0x409600 with that index); the log shows `[debug] StoreStats - success`
   and `[debug] Achievement 'ACH_ID_TRIAL_CLEAR_0' unlocked!`; `conquistas.json` has a `desbloqueada_em` within
   the run and the unlocked `imagem`; a screenshot of the toast.
4. Persistence: reboot, the game's 67 `GetAchievement` calls report it achieved; `state.json` unchanged.
5. Atomicity: kill -9 the process in a loop while `StoreStats` and the save run (a test option writing every
   frame): the JSON and `save.dat` always parse / load; no `.tmp` left after a clean exit.
6. Saves: create a save, compare `saves/` with `<data>` by SHA-256 against `saves.json`; restore through `restaurar/` + `pedido.json`
   with no lock (applied, pre-restore backup made), with a fresh `jogo.lock` (refused), with a truncated file (refused,
   current saves intact), with a missing `.0` twin (refused); after a restore the game boots straight to the main
   menu with the restored progress.
7. Cross-platform: a save set from the PC restored on Android and back loads on both.

**Android** (Galaxy Tab S6 Lite and the other test phone; Android 10, 11, 13/14 behaviours differ)

1. Without all files access: export only under `<data>/export`, the provider serves it; `adb shell content read
   --uri content://io.github.belmantegu.usfivpc.stationz/conquistas.json` works only in a debug build that
   relaxes the permission for the shell (release keeps the signature check).
2. With all files access: `/storage/emulated/0/Documents/Stationz/ultra-street-fighter-iv/conquistas.json` appears after the
   first boot; `adb shell cat` shows valid JSON; `imagem` is a local `icones/` path after a pack import, the CDN
   URL without icons; every `arquivo` of `saves.json` exists.
3. Import the pack, set the device to pt-BR: names and descriptions in Portuguese in the list, the toast and the
   JSON (`titulo` / `texto`); English device: English.
4. Unlock a trial on the tablet: toast, list, JSON updated within 1 s; power-saver mode: no frame-time spike when
   the export / mirror runs (check the perf overlay).
5. Reinstall the APK (keeping the Documents folder): the export is rewritten (ownership case on Android 11+).
6. A minimal test app (or Stationz itself) signed with the same key reads the folder and the provider, writes a
   restore request; the launcher applies it at the next start after the confirmation dialog.
7. Game killed by Android mid-session: the stale `jogo.lock` is ignored after 3 minutes and replaced at the next
   start.

## Evidence index

- Our code: `runtime/src/hle_steam.c:1-10,20-22,48-66,84-104,112-211,222`, `runtime/src/hle_k32_file.c:1-13,30-32,
  55-89,433-447`, `runtime/src/hle_k32_misc.c:69,94`, `runtime/src/process.c:24,370-374`,
  `android/AndroidManifest.xml:17-20,28,31,64-68`, `android/java/io/github/belmantegu/usfivpc/GameFiles.java:42,56,
  72-81,255-281`, `GameActivity.java:50-54`, `LauncherActivity.java:220-221,386-390,435-442`,
  `SaveBackup.java:18-89,97-113`, `Game.java:45-47`, `android/assets/game/usfiv.json:19-23`.
- SSFIV.exe code: 0x409600 (unlock), 0x409640 (stats received loop, slots 6/12, `%s` into 0x80/0x100 buffers),
  0x4097a0 (achievement stored, name `+9`, max progress `+0x90`), 0x4098f0 (state machine, slots 0/10, retry while
  false), 0x409950 (stats stored, results 1/8), 0x409a40 (callback size 0x98), 0x4136fd / 0x413835 (`.0` checksum
  twins, Remote Storage slots 0/1/3/10/12), 0x4dc825 (`SSF4_SaveData`), 0x404e94 (`config.ini`), 0x41ac14 /
  0x780dde (`SHGetFolderPathA` 5 / 0x8005), 0x41ac5f (`\CAPCOM\SFTK\savedata\`).
- SSFIV.exe strings (file offsets): `CAPCOM\SUPERSTREETFIGHTERIV\config.ini` 0x53215c, `replays-swan.dat`
  0x532fe0, `save-swan.dat` 0x532ff4, `LIST` 0x533004, `save.dat` 0x53300c, `remote` 0x53324c, `.0` 0x533254,
  `ID_Q_SAVE_SYNCING` 0x533268, `transfer_gfwl_profile_to_steam_start` 0x5332f4, `\CAPCOM\SFTK\savedata\` 0x534b60,
  `SSF4_SaveData` 0x548a74, `raw_video\` 0x548de0, `%s#%d.ctrlsav` 0x54b374, `desc`/`name` 0x532cac/0x532cb4,
  `Achievement '%s' unlocked!` 0x532d18, `StoreStats - success` 0x532d78; RTTI `SaveDataIO_Steam`,
  `SaveDataControllerWin32`, `AchievementEngine_Steam`.
- IAT: `SteamUserStats` 0x9316b8, `SteamRemoteStorage` 0x9316c4, `OutputDebugStringA` 0x931278,
  `SHGetFolderPathA` 0x93129c.
- User's machine (read only): `~/.local/share/Steam/appcache/stats/UserGameStatsSchema_45760.bin` (structure in
  2.2), `~/.local/share/Steam/userdata/<account>/45760/remote/CAPCOM/SUPERSTREETFIGHTERIV/SSF4_SaveData/` (628
  files) and `remotecache.vdf`, `~/.local/share/usfiv-pc/remote/` (628 files, 18 MB) and `drive_c/.../config.ini`;
  one CDN icon checked with a HEAD request.
