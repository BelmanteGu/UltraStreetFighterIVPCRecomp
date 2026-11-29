# Station-Z cloud saves and achievements in the Android port (2026-11-29)

**Question:** what does the port need so that players with a Station-Z plan get their save and achievements kept in
the Station-Z cloud, and get them back on another phone?

**Answer:** the Station-Z library `br.com.stationz.cloud` (Java, no dependencies, from the StationZ repository's
`sdk/android/stationz-cloud`), declared in the manifest, plus one call before the game starts. The library does the
rest: it asks the Station-Z app (a ContentProvider that checks this APK's package and signing certificate) whether the
cloud's save differs, asks the player which one to use, and hands the save and `conquistas.json` to the app when the
game leaves the screen. Without Station-Z, without a login or without a plan nothing changes for the game.

The design on the Station-Z side (server, limits, conflicts, plan rules): StationZ `docs/NUVEM_SAVES.md`. The visual
guide for the achievement toast: StationZ `sdk/GUIA-VISUAL-CONQUISTAS.md`.

## 1. What changed in this repository

| File | Change |
|---|---|
| `android/java/br/com/stationz/cloud/*.java` | The library, copied as is (6 files: `StationCloud`, `StationCloudGate`, `StationCloudInit`, `SaveFolders`, `CloudChoiceDialog`, `AchievementIcons`). The build has no Gradle, so `build_apk.sh` compiles them with the rest of `android/java`. To update: copy the files again from StationZ `sdk/android/stationz-cloud/src/main/java/br/com/stationz/cloud`. |
| `android/java/io/github/belmantegu/usfivpc/CloudLink.java` | New. After the player takes the cloud's save, adds back the achievements of the save that was on the phone: the union of both `achievements/state.json`, each id with its earliest time (the phone's copy comes from the library's backup zip, `StationCloud.lastBackup`). Restoring an older save never takes an achievement away. |
| `android/java/io/github/belmantegu/usfivpc/LauncherActivity.java` | `startGame` opens `StationCloudGate.intent(this)` for a result (request `CLOUD` = 16) instead of `GameActivity`; `onActivityResult(CLOUD)` calls `CloudLink.mergeAfterRestore` when `EXTRA_RESTORED` is true, then opens `GameActivity` as before (`launchGame`). If the gate cannot start, the game opens directly. |
| `android/AndroidManifest.xml` | `<queries>` for the two Station-Z providers (`com.stationz.cloudsaves`, and `com.stationz.testeoff.cloudsaves` for the test build); the library's provider `StationCloudInit` (authority `io.github.belmantegu.usfivpc.stationzcloudinit`) and activity `StationCloudGate` (not exported, landscape, translucent); the five `br.com.stationz.cloud.*` meta-data below. |

The launcher stays the LAUNCHER activity; nothing in the runtime (C) changed.

## 2. What is the save, what are the achievements

```xml
<meta-data android:name="br.com.stationz.cloud.SAVE_DIR" android:value="external:data" />
<meta-data android:name="br.com.stationz.cloud.SAVE_PATHS"
    android:value="remote;drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV;achievements/state.json" />
<meta-data android:name="br.com.stationz.cloud.SAVE_EXCLUDE"
    android:value="drive_c/Users/player/Documents/CAPCOM/SUPERSTREETFIGHTERIV/raw_video" />
<meta-data android:name="br.com.stationz.cloud.ACHIEVEMENTS_DIR"
    android:value="documents:Stationz/ultra-street-fighter-iv/conquistas.json;external:data/export/conquistas.json" />
<meta-data android:name="br.com.stationz.cloud.GAME_ACTIVITY" android:value="io.github.belmantegu.usfivpc.GameActivity" />
```

- The save: Steam's remote storage folder (`remote/`, ~16 MB in ~630 files on the S23), the game's options folder
  without the replays' raw video, and our achievements store. The zip sent goes out at maximum compression (16.1 MB
  became 9.6 MB in the earlier measurement).
- The achievements: `conquistas.json` as `ach_export.c` writes it, in `Documents/Stationz/...` when the app holds
  "all files access", else in `data/export/`. The library takes the first of the two that exists (the list form and
  the `documents:` prefix were added to the library for this port).
- When the game "leaves the screen": `GameActivity` stopping (the library watches it), so the save is handed over
  even if the launcher comes back.

## 3. Publishing (Station-Z side)

In the Station-Z portal, the game's entry needs the package `io.github.belmantegu.usfivpc`, "Save na nuvem" on and the
SHA-256 of the APK's signing certificate:

```bash
apksigner verify --print-certs private/android/usfiv-pc.apk | grep SHA-256
```

The APK built today is signed with `private/android/debug.keystore`: SHA-256
`e8b1a9f517888ec7b7b687b9a4ef5343739290d56a3985259010ad8bd207046e`. A release signed with another key needs that
key's digest too (the portal keeps up to 5).

## 4. Tests

See section 5 (filled in as each check runs). Verified so far: the APK builds with the library (javac + d8, no
warnings shown) and installs over the previous build on the Galaxy S23 keeping its save (2026-11-29).

## 5. Results (Galaxy S23, Station-Z test build against the Station-Z test Supabase, 2026-11-29)

A script on the PC played a second device of the same account (`register_device`, `upload_url`, `commit`, as the
Station-Z app does), so every case below ran against a real conflict.

| Case | Verified |
|---|---|
| First open, save only on the phone | Pushed without asking: 16 MB in 630 files became a ~840 KB zip. |
| Achievements | 11 unlocked achievements stored by the server. |
| Another device uploaded a save | The game asked, with each save's date and device (`CloudChoiceDialog`, Station-Z look). |
| "Use the cloud save", the cloud having one more achievement | Save replaced; `CloudLink` log "achievements merged after restore: 7" (the phone's 6 + the cloud's 1). |
| "Use the cloud save", the cloud **missing** one the phone had (`ACH_ID_HIT_SM`) | Still unlocked after the restore: the union kept it. |
| "Keep this phone's" | The phone's save stayed (the cloud's extra achievement did not come in); the upload went to the retry queue after a Wi-Fi drop. The gate then asked again on the next start; Station-Z now remembers the declined cloud save (`keptOver`) and pushes without asking until another device uploads. |

Not verified: a release-signed APK, Android 10 (no "all files access", `data/export` path), two real phones.

## 6. Online between the PC and the S23 over a virtual LAN (same day)

Not part of the cloud saves, recorded here because it ran with this build. The Station-Z online rooms
(StationZ `docs/ONLINE_SALAS.md`) put the players on a virtual LAN (EasyTier, 10.144.0.0/24). Test: the S23 with
EasyTier's own Android app (VPN, 10.144.0.2); the PC rootless in a user + network namespace with `easytier-core`
on a TUN (10.144.0.1), linked to the S23 through a relay over a Unix socket. The S23 created a Ranked Match (best of
1), the PC found it with Quick Match using only `USF_NET_PEER=10.144.0.2`, both READY, Juri (S23) vs Hakan (PC),
the fight ran in step (same timer, positions and meter on both screens) **to the result screen**, which was the same
on both: 1P WIN (S23, 50 BP / 64 PP), 2P LOSE (PC). ~124 packets/s each way during the fight; EasyTier direct
(p2p), 6.9 ms, 0% loss.

![S23 (left) and PC (right): the fight at 64 and the same result screen](../media/m21-online-pc-s23-easytier.jpg)

Found on the way: the PC binary run from another working directory crashes at boot (SIGSEGV in `f_006B01B0` from
`f_0041A480`) because `private/analysis/callsite_args.bin` is opened by a relative path ("no call-site table" in the
log); running from the repository root, or with `USF_CALLSITES=<absolute path>`, fixes it.
