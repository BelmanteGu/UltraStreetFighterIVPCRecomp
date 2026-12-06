# Progress

Dated entries, newest first. Each entry says what was done, what was verified (and where) and links its study and
screenshots.

## 2026-12-06: hitches on a Mali phone with 11 GB; DXT as RGBA8 where memory allows

- A Xiaomi (Dimensity 8300, Mali-G615, 11 GB) that earlier had another SSFIV.exe now plays with the Steam one:
  9 minutes, ~49 fps average at 720 lines (Balanced), but frames of 0.3-2.3 s now and then. Its GPU has no BC: each
  DXT texture the game loads was re-encoded as ETC2 on the CPU while it loaded (etcpak), the likely cause.
- `dxvk_bcemu.c`: ETC2 only under 6 GB of RAM (the 4 GB phones it was made for: A32, Tab S6 Lite, Redmi 10C);
  with more, RGBA8 (a plain decode). `USF_ETC2=1 / 0` forces one. Not yet measured on such a phone.
- Its "SIGNALED 9" exits (about 1 GB in use, 4 GB free) came after the app went to the background: the system's,
  not a crash.

## 2026-12-04: players' reports: another SSFIV.exe; costumes the phone package leaves out

![Character customize with the phone package: no costume row](media/m23-customize-without-costume-packs.jpg)

- **Two Xiaomi phones (Dimensity 8300 / 8450) closed at once**: their `SSFIV.exe` is another build (entry 0x4C522B;
  the Steam build of April 2015 is PE timestamp 0x5536698C, entry 0x4CCC2B), from folders like "PC Games" / "xapkz".
  The recompiled code is that one build's: the game stopped at its first instruction. The launcher now reads the
  executable's header (`GameFiles.exeSupported`) and refuses another build with a message.
- **Costumes that crashed the game**: with the costume packs reported not owned when their folders are missing
  (2026-12-02), the game itself hides the costume row (checked on the PC with the phone package, Arcade, Juri:
  CHARACTER CUSTOMIZE shows color, personal action and win quote only). Trade-off: the costume row is gone, also for
  the base alternate costumes.
- A Galaxy A07 (Helio G99, Mali-G57, 3.5 GB) crashed natively (SIGSEGV); the diagnostics' 16 KB trace stops before
  the crashing thread. Not found yet.
- Test tooling: `USF_INPUT_CMD` presses are counted in frames (the game polls the pad several times a frame).
- `build_apk.sh`: the JDK from `~/.local/jdk` (the folder it came from is gone).

## 2026-12-02: online matches hung loading some characters (Akuma): costume packs the phone does not have

- Reported: online, some characters (Akuma) never finished loading. Cause: the runtime told the game every DLC was
  owned, but the phone package leaves out the costume packs (`dlc/02_costume`: costume 4, `dlc/04_costume`:
  costumes 5-7; costumes 1-3 are in `resource/`). An opponent in such a costume made the game load files it does not
  have. The game asks for 39 app ids at start (table at 0xA4FE40); the handler at 0x4165B0 shows each costume pack
  unlocking one costume number for a list of characters: 45790-45798 the 4th, 308261-308269 / 331350-331358 /
  344170-344178 the 5th-7th.
- `hle_steam.c` `apps_owned`: those ids are owned only when their folder is in the game folder. Checked on the PC:
  the Steam folder says owned for both, the phone package (`USFIV_GAME=private/pack/USFIV`) says not in the game
  folder, and the attract demo's fight runs at 60 fps with either. Not yet checked in an online match.

## 2026-12-01: Graphics options: frame rate, vsync, GPU compatibility; the long page scrolls

![The Graphics page on the Galaxy S23 with the new rows](media/m22-graphics-options-s23.jpg)

- **TAXA DE QUADROS 60 / 30**: the game stays FIXED (its logic at 60 steps a second; at 30 it runs 2 per frame:
  checked on the PC, the attract demo's fight starts at the same second at 30 and 60). On a 60 Hz panel each frame is
  shown for 2 vblanks (present interval 2), not paced by the time limiter (28.4 fps, uneven, on the A32).
- **VSYNC on / off**: off paces the frames with DXVK's time limiter (`USF_VSYNC_OFF`), not the panel.
- **COMPATIBILIDADE DA GPU** (off by default): `DXVK_FRAG_BARRIERS=0` and `DXVK_FB_CACHE=0`. For a noise seen on a
  Galaxy S23 over the online RECORDS screen (the background, a copy of the last fight frame, garbled and changing each
  frame). That S23 runs the Turnip driver: the first thing to try is GPU DRIVER = DO CELULAR. Not reproduced here yet.
- The CONQUISTAS page's test rows are gone (release).
- Options pages show at most 11 rows above the description and scroll with the selection (▲ / ▼).
- SDL3 (source and arm64 build) now in `private/deps` (the Castlevania folders it came from were reorganised).

## 2026-11-30: MULTIPLAYER BATTLE no longer stops the game the first time (GetProductInfo)

- Two players (a nubia NX769J, Adreno 750, and a Xiaomi 25053PC47G, Adreno 825) saw the app close after the game's
  "Please test your machine before playing multiplayer game" and NOW LOADING; their diagnostics showed EXIT_SELF
  status 70, the runtime's stop. Reproduced on the PC with a fresh save: `STOP at 00000000`, called from 0x4293bc.
  The machine test names the Windows edition: `GetProcAddress(GetModuleHandleW("kernel32"), "GetProductInfo")`, then
  calls the result unchecked; the runtime had no GetProductInfo, so the game called address 0. A player whose save
  already passed the test never reaches it (the owner's S23).
- `k32_GetProductInfo` (hle_k32_misc.c) answers PRODUCT_PROFESSIONAL, matching GetVersionExW's Windows 7 SP1, and
  is in the GetProcAddress table (hle_tables.c). Verified on the PC, fresh save: the test runs to its RESULT screen
  (rank A, "Microsoft Windows 7 Professional, 32-bit") and the game goes on. Android libraries and APK rebuilt; not
  yet run on those two phones.

## 2026-11-30: Galaxy A32 (Helio G80: 2 x A75 + 6 x A55, Mali-G52 MC2, 4 GB), branch a32-mali

Measured on the title screen's demo fight with the `[perf]` lines, `simpleperf` and `USF_LOCKSTATS` (Mali's GPU
counters and DXVK's pass timer are not readable on this phone). Step by step:

| Step | What was wrong | Change | Fight at 540 lines |
|---|---|---|---|
| start | | | 14-17 fps (12 on the heaviest stage) |
| display | Samsung lists only the 90 Hz mode to apps (60 is its hidden alternative): the panel stayed at 90, 54 fps uneven | `prefer60Hz` asks for the rate alone when no 60 Hz mode is listed | menus 59.5-59.9 |
| threads | threads made by the main thread inherit its affinity: DXVK's command thread and the Mali driver's sat on the 2 fast cores beside the game's main thread | `android_perf.c` sweep: masks that are only the fast cores (inherited) are freed every 2 s | 32-35 |
| code | the game's MSVC memcpy lifted as a 4-byte loop (7.5% of the main thread); lifted functions called each other through the PLT (3%) | `lift.py` NATIVE (`crt_native.c`), `-Bsymbolic-functions`, the draw-call thread on the fast cores | 34-37 |

Not the limit: the GPU at these settings (270 and 540 lines gave the same frame rate in FIXED), shadows, the managed
texture eviction (`USF_EVICT=0`: no change). The game's own `[DISPLAY] FrameRate=VARIABLE` (`USF_DISP_FrameRate`,
commit 641a2d6) made the fight run **too fast** (seen by the user): it is not used; the 42 fps measured with it do not
count. In FIXED (the default) the game keeps real time by running several logic steps in one frame when it is late
(`USF_FRAMELOG=1`: the slow frames are 50-70 ms of game work): below 60 fps the fight jerks. The goal stays 60 fps
in FIXED. At 270 lines the fight is ~50 fps.

## 2026-11-29: the launcher finds the game's folder by itself

- A player on a POCO F7 (HyperOS) could not choose the game's folder: the system's folder picker opened on the
  storage's root, showed it empty and refused it ("Não é possível usar essa pasta"; Android 11+ refuses the root and
  Download). Now ESCOLHER PASTA first looks for a folder with SSFIV.exe on the phone and memory cards (4 levels down,
  without `Android/` and hidden folders, `GameFiles.findGame`) and uses it; only when none is found the picker opens,
  with a hint to go inside the game's folder. Built and installed on the Redmi 10C (game in `USFIV/`); the search was
  not run on the POCO F7.

## 2026-11-29: 60 fps in fights on Android

- The owner played fights at 60 fps on the Galaxy S23 and on the Galaxy Tab S6 Lite with today's APK (the
  performance work of 2026-11-27 and 2026-11-28: DXVK mobile patches, ETC2 textures, the threads' wake-ups, the 60 Hz
  display mode). The README's "35-40 fps in fights" (2026-11-15) is replaced. Not measured with a counter this time.

## 2026-11-29: the Station-Z library hardened (security review) and checked against the official Station-Z

- The library (`android/java/br/com/stationz/cloud`, copied unchanged from StationZ `sdk/android`) now talks only to the real Station-Z (the provider's package and signing certificate), refuses a restore zip whose names leave the save folder ("zip slip"), remembers what it delivered per Station-Z session (a new login or the official app after the test one gets everything again), and carries `StationOnline` (the online room's addresses).
- Verified on the Galaxy S23 with the official Station-Z 1.1 against its production server: the save and the achievements reached the cloud after leaving the game.

## 2026-11-29: the achievement pack travels with the game (no import by hand)

- `AchPack.autoInstall`: a `conquistas.zip` in the game folder (the zip of `tools/achievements_pack.py --zip`) is
  installed before the game starts when no pack is there yet (one imported by hand is never replaced). The phone
  package's zip carries it as `USFIV/conquistas.zip`. Why not inside the APK: the names and icons are the game's
  content (the APK can be shared; the game zip is the player's own copy).
- Verified on the Galaxy S23: the pack moved aside, the game started from the launcher, the schema and 201 icons put
  back by themselves and `conquistas.json` with the real names ("Overachiever", "Dan the Man").

## 2026-11-29: the Station-Z room hands its addresses to the game; the achievement pack import on Android

- **Station-Z rooms**: before the game starts, the launcher asks Station-Z (`StationOnline.room`, a new class of the
  library, copied unchanged from StationZ `sdk/android`) whether the player is in one of its online rooms. In a room,
  `Online.env` turns online play on, puts the other members' 10.144.0.N addresses in `USF_NET_PEER` (with the typed
  one, if any) and uses the player's Station-Z @ as the lobby name when none was typed. Why: the first test across two
  networks (S23 on mobile data, the tablet on another Wi-Fi) found no match with Quick Match: the lobby search is a LAN
  broadcast, which often does not cross the room's VPN.
- **Achievement pack import** (CONQUISTAS, IMPORTAR PACOTE, `AchPack.java`): the zip of `tools/achievements_pack.py
  --zip` into `<data>/achievements/` (pack.json must name app 45760; only the schema and plain-named .jpg/.ppm icons,
  4 MB each, 64 MB in all; staged, then swapped in). Without it the tablet showed the ids made readable ("Unlock
  Color"), no icons in the toast and none in Station-Z (`conquistas.json` had `"imagem": null`).
- Verified: the APK builds (`tools/android/build_apk.sh`), `tools/check_repo.py` OK. **Not verified on a device**
  (the devices were out for the network test): the import, and a match through a room across two networks.
- Not committed (the owner commits).

## 2026-11-29: Station-Z cloud saves in the Android port; a full online match PC vs S23 over a virtual LAN

- The Station-Z library (`android/java/br/com/stationz/cloud`, 5 files, copied from the StationZ repository) and
  `CloudLink.java`: the launcher asks the cloud before the game starts; restoring a cloud save adds back the phone's
  achievements (union of `achievements/state.json`, earliest time). Manifest: queries, provider, gate, and the
  save / achievements paths. Study: [stationz-cloud-2911](studies/stationz-cloud-2911.md).
- Verified on the Galaxy S23 against the Station-Z test server: push, achievements, the conflict question, "use the
  cloud" (both ways for achievements) and "keep this phone's".
- A full Ranked Match PC vs S23 over EasyTier, to the result screen, the same on both sides (study section 6).
  Screenshot: `media/m21-online-pc-s23-easytier.jpg`.
- Not committed (the owner commits).

## 2026-11-28: the achievement toast at the top centre, bigger and sharp (Android: drawn by the app); the pause no longer holds the game; 60 Hz pacing

- **Android toast**: the runtime no longer draws it into the game's frame (the game renders at 540 lines in
  Performance and the screen enlarges it: the card came out soft and small, and the user saw the game's picture
  glitch under it). `runtime/src/android_ach.c` hands every unlock to `GameActivity.onAchievement` through SDL's JNI
  (texts as UTF-8 bytes, the icon path, gold, language; one call per unlock, no device call); `AchToastView` draws
  the guide's card (no footer, no ring) at the screen's resolution over everything, at the top centre: Poppins from
  the APK's `assets/fonts`, the same timeline, curves and stack (3 + compact "+N", the gold one in its place),
  reduced motion from the system's animator scale, icons from the pack (`.jpg` beside the `.ppm`, else the `.ppm`,
  else the trophy) decoded on a worker first, no frame callbacks when idle. Size: the guide's measures times
  max(height / 720, min(38% of the width / 420, 360 dp / 420)): on the Galaxy S23 (2340 x 1080) the card is 886 px,
  38% of the width (the guide's own scale gave 27%); a tablet keeps the guide's size. `USF_ACH_TOAST=runtime` brings
  the runtime's back to Android (tests).
- **PC toast**: at the top centre (the guide's centred option: it enters 24 px down), 1.3 x the guide's measure
  (819 px wide at 1080 lines), drawn pixel for pixel. Checked for the glitch at the main menu: captures before,
  during and after the toast differ only inside the card's box and the menu's own animated highlight.
- **Pause**: no longer holds the game with SDL's pause (that cut the sound and the game ran fast after it); it opens
  over the running game as the old pause did. Not done: pausing an offline fight with the game's own Start (the
  runtime cannot tell a fight from a menu yet).
- **60 Hz**: the game window asks for the panel's 60 Hz mode (the S23 runs at 120) and tells the runtime
  (`USF_DISPLAY_HZ`); then DXVK's limiter is off and the vsync paces (with both: 55 fps, worst frame 23 ms; vsync
  alone: 59.9). The runtime keeps a loose net on Android: no frame sooner than 15 ms after the previous one.
- Verified: PC headless (`USF_ACH_TEST`, captures at `toast+N`, main menu); Galaxy S23: 5 test unlocks (3 cards +
  "+2"), 59.8-59.9 fps in the menus before, during and after the pause. Not verified on the device: the sound after
  the app goes to the background and back (SDL's own path, unchanged).

## 2026-11-28: the in-game pause drawn natively (the approved mock-up) and an ONLINE settings page

- **The pause** (`PauseMenu`, `PauseScreens`, over SDL's surface in `GameActivity`) is `docs/mockups/pause-game.html`
  drawn with the launcher's own pieces, now shared in `MenuParts` (brush words, lists on the red brush, rows with
  `< value >`, description, hint capsule, tabs, messages, the yes / no question, "now loading"): the brush word of the
  mode (VERSUS for now: the runtime does not tell the mode yet), CONTINUAR, CONFIGURAÇÕES, CONTROLES, POSIÇÃO DOS
  BOTÕES, REINICIAR PARA APLICAR (only after a restart-only change), TELA INICIAL, SAIR DO JOGO, with questions before
  leaving; the settings pages that apply in game (graphics, game, controls, online), restart-only rows marked ↻ with
  the REINICIAR badge; the mock-up's transitions; 16:9 and 21:9 (Hor+). Behind it, the game's last frame
  (`FrameShot`: `PixelCopy` at a quarter of the screen, blurred and darkened once on a small picture, so nothing runs
  per frame on weak phones), and the game thread is really held now (SDL's own pause; the old pause let the fight go
  on), except while an online match is going on (UDP packets at a match's rate). The button editor (`EditorView`)
  has the mock-up's banner and hints, a gold ring on the picked control and pad control (LB / RB, d-pad, X, A, B).
  `PauseView` and `OptionsView` are gone, and `Settings` keeps only the values.
- **ONLINE page** (launcher and pause; the HTML mock-ups too): Online on / off, the name in lobbies (a text dialog in
  the launcher's look, `TextAsk`; default: the device's model), the other player's address (optional, empty = LAN
  search) and this device's addresses. Passed as `USF_NET`, `USF_NET_NAME`, `USF_NET_PEER`, `USF_NET_ID` (one per
  install, kept); a Wi-Fi multicast lock while the game runs for the LAN broadcast.
- **Achievement tests** on CONQUISTAS (TESTE): unlock 1 / 3 / 5 / all still-locked ones (`USF_ACH_TEST`), or reset
  them (`USF_ACH_RESET=1`), by starting the game (`AchTest`).

Verified: the Java compiles and the APK builds (native libraries rebuilt with the new achievement card); the HTML
mock-ups of the ONLINE page rendered in headless Chrome. **Not yet verified on a device**: the Galaxy Tab S6 Lite was
not connected during this work (to do: the pause over a fight, the blur, holding and resuming the game, the editor,
the dialog, the tests, a LAN match with the multicast lock).

## 2026-11-28: the achievement toast redrawn as the Station-Z visual guide says

![The cards of the guide's variants, drawn by ach_card.c (made-up texts, the trophy instead of a game icon)](media/m21-toast-station-z.png)

The toast of 2026-11-28 (top centre, opaque, the game's font) now follows the Station-Z SDK's visual guide
(`GUIA-VISUAL-CONQUISTAS.md`, read-only in that project):

- **The card** (`runtime/src/d3d9/ach_card.c`, `ach_icons.c`): measured at 1280 x 720 and scaled by the screen's
  height; top right, 3% / 3.5% from the edges; 420 wide, padding 12 / 16 / 12 / 12, radius 14, glass `#0E0A14` at
  88% (the guide's no-blur fallback: blurring the game's picture would cost extra passes through the DXVK bridge every
  frame on weak phones), 1 px edge in white at 12%, the shadow (10 down, blur 30, black at 45%, outside the card);
  the 64 px icon cropped to cover with radius 10 and its 2 px `#C000C0` ring, or Lucide's trophy on `#2A1F33`; the
  label with its 7 px dot (11/600, 1.1 px letter spacing), the title (17/600, one line, "…"), the description
  (13/400 at 72%, two lines, "…"), the footer (cloud / phone icon, 11/400 at 72%); the 3 px time bar cut by the
  corners. Texts in pt-BR, en, es. Poppins Regular and SemiBold (SIL OFL, Google Fonts) are shipped in
  `runtime/assets/fonts/` with `OFL.txt`; the APK carries them as `assets/fonts/`.
- **Font rasterizer** (`font.c`): composite glyphs (Poppins' accented letters and "…"), premultiplied blending
  with alpha, letter spacing, the font's vertical metrics; files read with `SDL_LoadFile` (APK assets on Android).
- **On screen** (`ach_toast.c`): each toast's picture goes into one managed texture when it is due; before Present
  every visible toast is three quads (card, icon, bar) in one `DrawPrimitiveUP`, premultiplied alpha blending, fixed
  function. The game's states are kept by a state block recorded once with exactly the states we set (Capture
  before, Apply after), the render targets and depth buffer by hand. No cost when no toast is shown (one atomic read).
- **The timeline** of the guide: slide 40 px + fade in 320 ms (`cubic-bezier(0.2, 0.9, 0.3, 1.2)`), the icon's pop
  60% -> 100% from 120 ms (`cubic-bezier(0.3, 1.6, 0.5, 1.0)`), the bar from 320 ms over 4000 ms, out at 4400 ms
  (8 px up, ease-in, 240 ms); `USF_REDUCED_MOTION=1`: 200 ms fades only.
- **The stack**: 500 ms apart, at most 3 cards, then one compact "+N conquistas desbloqueadas"; the store that
  leaves all 67 unlocked makes its last one gold ("TODAS AS CONQUISTAS · 100%", gold dot, ring, bar, edge at 55%),
  in the compact card's place. The ones below move up when one leaves.
- **Footer** from `USF_ACH_FOOTER=cloud|local|none` (default none; the Android app sets it).

Verified on Linux (headless, muted, 1280 x 720, runs under 35 s, a scratch `USF_DATA` with the achievement pack;
captures with the new `USF_SHOT=toast+N`): 1 achievement through the whole timeline (slide, pop, bar, exit), 3 and 5
at once (3 cards + "+2 achievements unlocked" in English, the stack moving up), all 67 (3 cards + the gold one), the
reduced motion and Spanish ("LOGRO DESBLOQUEADO", "Solo en este teléfono"); the card at 1080 lines (s = 1.5). The
Android library builds (`tools/android/build_native.sh`); not run on a device yet. Differences from the guide: no
blur (its fallback), the label and footer lines use Poppins' own line height (1.4: the guide's ~100 / ~118 heights;
its picture is ~6 px taller), no sound or vibration, the centred position is not offered, "+1 conquista
desbloqueada" in the singular.

## 2026-11-28: online between the PC and a tablet over a USB tether

![PC (left) and Galaxy Tab S6 Lite (right): the tablet's lobby, the VS screen, the fight in step](media/m20-online-pc-tablet.jpg)

The tablet's USB tethering (turned on with `adb shell svc usb setFunctions rndis`) gave the PC a second network
(192.168.128.x) next to its Wi-Fi, which kept the default route. Three things were in the way:
- the app had no `INTERNET` permission: the UDP socket was refused and online stayed off on the phone (added, with
  network state and multicast);
- the Android library predated the online code (rebuilt; `build_native.sh` now runs at most 4 compiles at a time);
- the PC's firewall (ufw) drops UDP that arrives first from the tablet: with the tablet hosting and the PC searching,
  the PC speaks first and the tablet's answers pass as replies. To host on the PC instead, allow the tether:
  `sudo ufw allow in on <usb interface> proto udp to any port 47610:47625`.

Scripted pads by frame number did not fit two machines that load at different speeds, so the menus were driven step
by step with a new remote control, `USF_INPUT_CMD=<file>` (each line added is a press; `SHOT` captures the next
frame; on Android the file is in the data folder and written over adb). Verified: the tablet created a Ranked Match,
the PC found it with Quick Match, both pressed READY, Juri (tablet) vs Hakan (PC), and the fight stayed in step on
both screens for its first ~50 s (same timer, health and positions), ~122 packets/s each way on channel 1001.

## 2026-11-28: the Android launcher drawn natively, like the Rayman Origins port's (no WebView)

- **The look of `docs/mockups/launcher-game.html`, on a Canvas** (`LauncherMenu`, `MenuScreens`, `MenuStyle`,
  `MenuArt`, `MenuAnim`, `MenuPages`, `MenuText`; the structure of the Rayman port's `GameMenu` / `MenuArt` /
  `MenuStyle` / `MenuText`: a stage in the mock-up's 1080p units scaled to the screen, hit areas collected while
  drawing, a `Host` for what the items do): the title screen (the wall and its smudges, the ULTRA logo, APERTE
  START blinking, JOGO PRONTO as a capsule like the import button: a green tick, the words, the folder's name;
  without a game the import box, the logo at .74 and raised, the credits at the bottom), the main
  menu (city, glows, rays, strokes, Ryu, the brush title, barbed wire, the ULTRA badge, the red brush under the
  selected item, the description, the hint bar), Options (wall, bushes, "Opções", the badge with the version) and
  its pages (label < value >, LB / RB tabs, MUDAR / VOLTAR / PADRÃO), Achievements, Statistics, Game files, About
  and the game's "now loading". Every position, size and colour is the CSS's; the game's fonts (RodinB for items,
  Seurat DB for descriptions and hints) through `Typeface.createFromFile`.
- **Transitions as `launcher-game-ui.js` times them** (frames at 60 fps, eased with CSS's curves): the title fades to
  black, the city comes in, Ryu slides from the right, the flash, the strokes, then the list, the title and the
  hints; menu <-> options through black; options -> a page: the wall pans, the rows come in; LB / RB: one page out,
  the next in. The mock-up's pan would show the edge of the wall's part of its atlas (`option_bg_0`): here the same
  move is zoomed from the top right corner so the wall always covers the screen.
- **Wide screens (Hor+):** the stage is 1080 high and as wide as the screen from 16:9 up; the right-hand art and the
  badge follow the right edge, the logo and the hints the centre, the backgrounds are stretched sideways as one
  picture (never tiled, never more of a texture); narrower than 16:9: bars above and below (the Galaxy Tab S6 Lite).
- **Cheap on weak phones:** pictures decoded once at the drawn size (power-of-two `inSampleSize`, the city at half:
  the CSS blur); the CSS filters and masks put into the pictures at load; the `multiply` layers (smudges, paper) made
  into factor maps drawn with `MODULATE` (a plain blend: `multiply` cost 5 ms a frame); the full-screen gradients
  baked once at quarter size; the game folder and the language not read per frame. Frames only while something
  moves: 60 a second at most during transitions, 30 for the title's slow loops, none on a still menu. The pictures
  are released when the game starts.
- **Input:** D-pad, left stick and hat (repeated after 380 ms, every 90 ms), A / Enter, B / Back / Esc, X (defaults),
  LB / RB (tabs), Start; touch: an item is selected, then confirmed; the < > arrows; the tabs; the hints. Back on the
  title screen closes the app.
- **Retired:** the WebView home screen (`android/assets/web/.../launcher-android.js`, the web code in the APK),
  `NativeLauncherActivity`, `HomeView`, `StatsView`; `LauncherBridge` is now `LauncherHost` (the same actions behind
  the `Host` interface). `build_apk.sh` packs no web code and no `Imgs/` art.

Verified on the Galaxy Tab S6 Lite (2026-11-28, `/sdcard/USFIV`, one run at a time): the art made on the phone (32
files), every screen compared with the mock-up rendered in headless Chrome (title, menu, options, Graphics page,
21:9 menu with `wm size 1080x2520` then reset: the same layout); values change and are saved (Mode -> Custom, X ->
defaults, Language -> English at once), LB / RB and the tabs by touch, the button editor from Controls, the
Achievements / Statistics / Game files pages with the app's values, JOGAR -> "now loading" -> `GameActivity` (stopped
after 5 s), the home extra opening on the main menu, the plain title without a game (with and without art).
`dumpsys gfxinfo`: title 30 fps with 13 ms of GPU a frame, the main menu's intro 19 ms a frame median (GPU 14 ms),
no work on a still screen. (The tablet's eye comfort filter tints the screenshots.)

## 2026-11-28: the Android launcher in the game's look (the web page in a WebView, the game's art made on the phone)

![The Statistics page at 21:9, drawn with the pictures and fonts the Java code made](media/m19-android-launcher-21x9.jpg)

- **Home screen** (`LauncherActivity`): `docs/mockups/launcher-game.html` (with its CSS and JS, shipped in the APK as
  code only) full screen in a WebView, landscape, immersive, 16:9 and 21:9 (the page's Hor+ stage). The activity
  answers every request of `https://appassets.androidplatform.net/...`: the page from the assets, with
  `launcher-android.js` added after its scripts; `../../private/ui_extract/...` and `../../private/fonts/...` from
  `files/launcher_art`; anything else 404 (no network). The same HTML works in the browser and in the app.
- **The game's art, made on the phone** (`LauncherArt`, `EmzPictures`, `PngWriter`, `SwfFonts`, `TtfWriter`,
  `GameFile`: pure Java): the list is read from the page's own code (34 files: 31 pictures from 9 `.emz`, 3 fonts);
  `.emz` = `#EMZ` + raw deflate (`Inflater(nowrap)`) → EMB → the n-th DDS (DXT1 / DXT3 / DXT5 decoded as Pillow does,
  or bit masks) → RGBA PNG (our own writer: exact alpha); `resource/ui/fonts/BRA/fonts.gfx` (CFX zlib) → DefineFont3
  → TrueType (glyf / loca, cmap 4, head, hhea, hmtx, maxp, name, OS/2, post), as `tools/font_extract.py` makes them.
  Files are found in any case and as `name.usz` (gzip). Made after the folder is picked (or at start when missing),
  ~3 s on the PC; `stamp.txt` (folder + list) skips it next time and redoes it for another folder or a new APK.
- **Bridge** (`LauncherBridge`, `USF` in JS): every setting through `Settings.java` / `Graphics.java` /
  `TouchLayout` (the page's keys and values), the game folder (system folder picker, "access to all files", the
  XAPK's OBB), JOGAR → `GameActivity` as before, SAIR, button positions → `EditorView` over the page, reset,
  saves backup / restore, diagnostics, achievements (`<data>/achievements/state.json` + the exported
  `conquistas.json`: count, latest, export), Statistics as `StatsView` (play time, sessions, average, 1% low).
  The D-pad, A / B / X, LB / RB, Start, Enter, Back and the left stick / hat go from the activity to the page's
  `input()` (the page's own Gamepad API poll is turned off in the app, so each press counts once).
- **Fallback:** the earlier native launcher is `NativeLauncherActivity`, opened when the phone has no WebView. The
  APK no longer carries `Imgs/Fundo.png` / `Logo.png` (only with `USF_NATIVE_ART=1`).

Verified on the PC (2026-11-28): `tools/android/art_test.sh` against the Steam copy: the 31 PNGs pixel-identical to
`tools/ui_extract.py`'s, the 3 fonts with every glyph (488 each) identical in points, contours, advances and codes to
`tools/font_extract.py`'s; the same from a copy with `.usz` files and changed letter case. The page with
`launcher-android.js`, a mock `USF` and the Java-made art in headless Chromium: the three fonts load (Chromium's font
sanitizer, the WebView's, accepts them), settings change through the bridge (Shadows → custom mode), Statistics /
Achievements show the bridge's values, JOGAR and Back on the title call play / quit, no JS error. The APK builds
(`unzip -l`: the web code in `assets/web`, no game picture or font). Not yet run on a phone.

## 2026-11-28: online play between two instances of the port (Ranked Match, over our own UDP network)

![Both instances: the Ranked Match lobby, the VS screen, the fight](media/m18-online-two-instances.jpg)

Study: [online-play-2811.md](studies/online-play-2811.md) (part 3 of
[achievements-steam-online.md](studies/achievements-steam-online.md), option (c), LAN / direct IP).

- **Transport** (`runtime/src/net_udp.c`): one UDP socket (47610..47625 or `USF_NET_PORT`), a receive thread, a
  small reliable layer (ordered, acknowledged, resent every 40 ms), searches to `USF_NET_PEER`, the other local ports
  and the LAN broadcast. Player id / name `USF_NET_ID` / `USF_NET_NAME`. Off unless `USF_NET=1` (or an id / peer).
- **`ISteamMatchmaking009`** (`steam_matchmaking.c`, `steam_lobbies.c`): lobbies owned by the creating process, the
  whole state sent to the members on each change, searches with the game's filters (invisible lobbies included, as
  in Steam), join / leave / data / member data / chat, callbacks 505 / 506 / 507 and call results 504 / 510 / 513.
- **`ISteamNetworking005`** (`steam_networking.c`): P2P packets on the game's channels (1001 game, 1002 keep-alive,
  1003 QoS), reliable types through the reliable layer, `P2PSessionRequest_t`, a packets/s line per channel.
- **Call results** at last (`hle_steam.c`): `RegisterCallResult`, delivery through `CCallResult::Run(p, failed,
  hCall)`; the interfaces are built with **exact argument counts per method**: the call-site table misses the
  `sub esp, 8` copies of `CSteamID` arguments, which corrupted the caller's registers (a crash on a lobby id made of
  text). `ISteamUser` / `ISteamFriends` / `ISteamUtils` moved to `steam_user.c` (`IsUserInSource` is Friends slot
  20, names from the lobbies, voice "no data", polled call results); leaderboards answer (`steam_leaderboards.c`).
- **Test tools:** event-relative and repeating `USF_INPUT` ranges (`joined+90-96:A`, `1000-1600/40:S`),
  `USF_TIMESCALE` / `USF_TIMESCALE_UNTIL`, `USF_SCENE_HASH`, event-relative `USF_SHOT`, `USF_LOG_CALLS`;
  `tools/net_pair_test.sh`, `tools/net_sync_check.py`; `runtime/build.sh` takes `JOBS` (default 4) and `OUT`.

Verified on Linux (2026-11-28, two instances at once, headless, muted, `nice -n 19`, 58 s each, own data folders,
ids 1 / 2): instance 1 creates a Ranked Match, instance 2 finds it with Quick Match (QoS ping on channel 1003),
joins, both READY, character select, VS screen, intros and the fight; in the fight channel 1001 carries 117-125
packets/s each way (~2.1 KB/s). The screens' middle band hashes the same on both sides up to the last frame of
every run (t12: 307 of 1150 fight frames have a twin, the last one 2 frames before the end; a desync cannot heal, so
the simulations agreed for the whole 19 s). The menus ran at 2x until the match's input stream started, so the
fight fits in 58 s; earlier runs at normal speed reached the intros. Not verified: two machines, a whole match,
Android (the native library builds and links). During the last run the laptop's NVIDIA GPU fell off the bus
(kernel Xid 79, a hardware / power event; it needs a reboot); no runs after it.

## 2026-11-28: achievements that work, a toast, and the export for Stationz

![The toast, drawn with the built-in font (the run had no Steam schema: the name is the id made readable)](media/m17-achievement-toast.png)

Built from the study [achievements-saves-android-export.md](studies/achievements-saves-android-export.md) (steps 1-3,
5, part of 4 and 6):

- **`ISteamUserStats011`** (`runtime/src/steam_stats.c`, a named slot table): `RequestCurrentStats` posts 1101 with
  the `CSteamID` at +16 (was +12), `GetAchievement` / `GetAchievementAndUnlockTime` answer from the store,
  `SetAchievement` / `ClearAchievement`, `StoreStats` writes `<data>/achievements/state.json` atomically and posts
  1102 + one 1103 per new unlock, `GetAchievementDisplayAttribute` (slot 12, was missing: NULL 134 times per boot)
  gives the name / description / hidden flag, never NULL. The callback pump now calls `CCallbackBase::Run(void *)`
  at vtable slot 1, frees each callback's data, and the callback queue is shared (`runtime/src/steam.h`) for the
  later online work. Remote Storage writes are atomic (`.tmp` + rename).
- **Names, descriptions, icons** from the user's own Steam schema, read in place (`runtime/src/steam_schema.c`, a
  bounds-checked binary KeyValues reader; language from `USF_ACH_LANG` or the system locale); without one, the ids
  the game itself asks for, made readable. `tools/achievements_pack.py` copies the schema and fetches the 134 icons
  from Steam's CDN into `<data>/achievements/` (and a zip for the phone); nothing of it in git.
- **Toast** (`runtime/src/d3d9/ach_toast.c`): top centre, ~4 s, slides in and out; icon + "Conquista desbloqueada"
  / "Achievement unlocked" + the name, drawn on the CPU once per toast and copied 1:1 by StretchRect before Present
  (no render state touched; one atomic read per frame when idle). Text in the game's fonts when the user generated
  them into `<data>/fonts/` (`runtime/src/d3d9/font.c`: a TrueType rasterizer with exact area coverage), else a
  built-in 5x7 font (`font_builtin.c`).
- **Export** (`runtime/src/ach_export.c`, a low-priority worker): `conquistas.json` (Stationz's keys exactly; `imagem`
  = the local `icones/<id>.jpg` / `_bloqueada.jpg` copy, else the CDN URL, else null), the save-set mirror `saves/` +
  `saves.json`, `jogo.lock`; in `$XDG_DOCUMENTS_DIR/Stationz/ultra-street-fighter-iv` (Android: `Documents/Stationz/
  ...`; `USF_EXPORT_DIR`), every file written as `.tmp` + rename.

Verified on Linux (headless, muted, runs under 55 s, separate `USF_DATA` / `USF_EXPORT_DIR` in a scratch folder):

| Run | Result |
|---|---|
| boot | `[debug] Received stats and achievements from Steam` (through slot 1); "the game read 67 (0 unlocked), 134 display attributes (0 unknown)"; no `NOT IMPLEMENTED ISteamUserStats011`; `conquistas.json` 67 entries |
| `USF_ACH_TEST=ACH_ID_TRIAL_CLEAR_0`, pt-BR, pack + fonts | the game's own unlock (0x409600, index 21) -> `SetAchievement` -> `StoreStats` -> `[debug] StoreStats - success`, `[debug] Achievement 'ACH_ID_TRIAL_CLEAR_0' unlocked!`; toast with icon in the game's font; `desbloqueada_em` set, `imagem` the local copy, pt-BR texts |
| reboot | "67 known, 1 unlocked", the game read 1 unlocked; `state.json` unchanged |
| two at once, English, no pack / fonts | both toasts one after the other (built-in font), `imagem` = CDN URLs |
| no schema (`USF_ACH_SCHEMA` = a missing file) | 67 ids from the game's own calls, titles "Hit Ex", `imagem` null |
| saves | `saves.json` 634 entries (628 Remote Storage files, config.ini, 4 `.ctrlsav`, `state.json`), mirror identical, roles `progresso` / `checksum` / `indice-replays` / `replay` / `configuracao` / `controles` / `conquistas` |

The Android library still builds (`tools/android/build_native.sh`); not run on a device yet. Left: the Android
launcher's import of the pack and passing `USF_EXPORT_DIR` / the all-files permission (study steps 7-9), restores
from `restaurar/`, SHA-256 in `saves.json`, `LEIA-ME.txt`.

## 2026-11-27: Android performance on a weak tablet (Galaxy Tab S6 Lite, Adreno 618, 4 GB)

![The title screen's demo fight on the Galaxy Tab S6 Lite at 540 lines, textures as ETC2](media/m16-tab-s6-lite-540.jpg)

Target: a locked 60 fps at 540 lines or more. Measured on the title screen's demo fight (the game plays it on its
own: the same kind of scene every time), with the GPU's per-pass timer (`DXVK_PASSLOG=1 DXVK_PASSTIME=1`), DXVK's
memory HUD, `simpleperf` (on- and off-CPU) and the kernel's GPU busy counter. Step by step:

| Step | What was wrong | Change | Result |
|---|---|---|---|
| Rayman port's Android work | DXVK 1.9.2b reads no `DXVK_CONFIG` on Android (our 60 fps cap and present mode never applied); centroid on every ps < 3 input; a new framebuffer per render-target change | its 9 DXVK patches (`tools/android/dxvk_mobile_*.patch`), options as a file, BCeNabler / player's driver (`gpu_driver.c`), Adreno boost (`gpu_boost.c`), state cache | |
| Killed loading a fight | DXVK 1.9 never frees a 128 MB memory chunk: ~660 MB over what was in use | `dxvk_mobile_memory.patch`: 32 MB chunks, empty ones freed | fights load (GPU memory at the menu 922 -> 409 MB) |
| Game thread waiting | one condition variable for every event: each `SetEvent` woke all threads; 25 threads pinned to the 2 fast cores | per-object condition variables, lock-free critical sections, `getenv` cache, only the main thread pinned when there are under 4 fast cores | the CPU is no longer the limit (514% of 800% idle) |
| GPU: textures | no BC on Qualcomm's 512.502 driver (BCeNabler cannot patch it): DXT decoded to RGBA8 | DXT re-encoded as ETC2 + EAC (etcpak; `dxvk_mobile_etc2.patch`), as the MK9 port does ([study](studies/mk9-android-apk.md)) | |
| GPU: depth | post-processing passes loaded and stored the unused depth buffer | `dxvk_mobile_ds_detach.patch` | 540 lines: 43-44 -> 49 fps |

Per-pass GPU time at 540 lines before the last two steps (a frame of ~21 ms): the 3D scene (3 render targets) 7.4 ms,
post-processing 5.9 ms, shadows 3.5 ms, reduced-size effects 2.1 ms. At 360 lines the fight holds 59-60 fps.

## 2026-11-22: phones without DXT textures (Redmi 10C, Adreno 610); the phone package

![The Redmi 10C in the main menu, the textures decoded on the CPU](media/m15-redmi-dxt-emu.jpg)

On a Redmi 10C the game ran (movies, menus' text) but every picture was missing: its GPU (Adreno 610) has no BC
formats in Vulkan, so DXVK refused each DXT texture (`D3D9: Cannot create texture ... DXT5`).
`runtime/src/d3d9/dxvk_bcemu.c` (from the Rayman Origins port, the same bridge): when DXVK's `CheckDeviceFormat`
says no DXT1 (or `USF_BC_EMU=1`), DXT textures and surfaces are made as A8B8G8R8 and each Unlock decodes the locked
blocks with the old renderer's decoder (`vk/vk_bcdec.c`); DDS files and `D3DXLoadSurfaceFromMemory` likewise. The
game still sees DXT. Checked on the PC with `USF_BC_EMU=1` (title and Arcade menu whole) and on the Redmi (menus
with their pictures, ~12 fps at 900p: the GPU is the limit, a lower resolution scale helps). GPUs with BC (S23,
A56, the PC) are unchanged.

Also: the Redmi's fingerprint reader (`uinput-silead`) claims the gamepad source, which hid the touch pad ("hide
with a controller"); a controller is now a gamepad with sticks or the A and B buttons. The game screen hides the
system bars again when it gets the focus (MIUI showed them over the game).

The phone package (`tools/pack_game.py`): 5.88 GB with the movies (H.264 + AAC) and without the costume packs;
files that compress well are stored as `name.usz` and inflated in memory when opened (`runtime/src/packfile.c`).
Installed and running on the Redmi 10C from `/sdcard/USFIV`.

## 2026-11-19: M15, Direct3D 9 through DXVK native (the renderer, on the PC and on Android)

- **DXVK native replaces the runtime's own Direct3D 9 renderer**, as in the Sonic & All-Stars Racing Transformed PC
  port (whose bridge this is): the game's D3D9 calls go to DXVK built as a native library (`libdxvk_d3d9.so`: DXVK
  3.1.1 on the PC, dxvk-native 1.9.2b with the mobile patches for Vulkan 1.1 on Android), loaded at run time.
  `runtime/src/d3d9/dxvk_bridge.c` (wrappers, calls by method signature, special methods), `dxvk_locks.c` (locks:
  guest copies written back on Unlock, lazy dynamic buffers, buffer rings, readbacks), `dxvk_present.c` (statistics,
  captures, Android `[perf]` line and performance hints), `dxvk_sigs.c`, `dxvk_d3dx.c` (DDS textures).
- USF4-specific, added to the bridge: the display modes are the runtime's list (the phone shapes 270-1080 lines and
  the ultrawide modes), the ultrawide Hor+ patch is applied at CreateDevice / Reset from the back buffer's shape, the
  DirectShow anime movies are drawn over the back buffer before Present (an off-screen DXVK surface scaled with
  StretchRect, 16:9 kept), and `D3DXLoadSurfaceFromMemory` writes into DXVK surfaces (format conversion kept).
- Not carried over: the old renderer's 2D rescaling for ultrawide (Scaleform / HUD at 21:9), its captures of single
  textures. `USF_DXVK=0` still selects the old renderer.
- **Built, not run yet** (2026-11-19): the PC executable, `libmain.so` and the APK (with `libdxvk_d3d9.so`) compile
  and link; the runs on the PC and the S23 come next.

## 2026-11-15: M14, the Android launcher in the game's style; pause menu and options in game

- The launcher is the approved mockup ([mockups/launcher.html](mockups/launcher.html)) drawn natively on the S23
  (`HomeView`, `OptionsView`, `StatsView`, `EditorView`, `PauseView`, `FpsView`, `Look`): the game's menu style
  (Montserrat capitals, the red brush gradient under the selection, OPTIONS / PAUSE in brush letters, one plate
  radius, A / B glyphs with their letter centred), PROJETO BELMANTE box (opens the YouTube channel after a confirm),
  version 1.0. Every screen takes touch, controllers and keyboards (D-pad / stick, A, B, LB / RB).
- Options: language (Automatic / English / Português, switched at once: `Texts.java`), anime movies
  (`USF_NO_MOVIES`), resolution scale 270p-1080p (`USF_LINES`: the runtime's screen-shaped mode list now has 270 and
  360 lines and the app's choice wins over the game's), FPS counter (fed by the runtime's `[perf]` lines, tag
  `UsfPerf`), the touch pad's settings and the drag editor (`TouchLayout`: positions as screen fractions), saves,
  game folder, diagnostics.
- In game: MENU / BACK / Guide open PAUSE (resume, options, button positions, restart to apply when a restart-only
  setting changed, home screen); in-game options show GAME and CONTROLS with a RESTART badge.
- Verified on the S23: every screen above; 270p ran as a 592x270 device; the counter read 58-60 fps in the menus.
- Screenshots: `media/m14-home.jpg`, `media/m14-home-pt.jpg`, `media/m14-options-game.jpg`,
  `media/m14-options-controls.jpg`, `media/m14-options-about.jpg`, `media/m14-options-pt.jpg`, `media/m14-editor.jpg`,
  `media/m14-pause.jpg`, `media/m14-ingame-options.jpg`, `media/m14-editor-ingame.jpg`, `media/m14-touch-arcade.jpg`.

## 2026-11-15: M13, renderer CPU cost down; player 1 on XInput with the game's Xbox hints

- Measured on the PC first (fps line: cpu, draws, GPU wait, worst frame). Static vertex and index buffers live on the
  GPU, and only the constants a shader reads are copied: upload ring 21 MB → 2-3 MB per frame, draw time 3.3 →
  1.2-2.1 ms per frame in a fight. 28/28 stages again: same pictures, 60 fps one at a time.
- Player 1 is XInput 0 only (keyboard + touch + first controller): no key moves two players, and the game shows its
  Xbox button pictures. Touch buttons show their Xbox letter. Launcher: touch controls Auto / On / Off.
- Tests skip movies (`USF_NO_MOVIES=1` in the scripts: they shift the menu timing).
- Screenshots: `media/m13-xbox-hints.jpg`, `media/m13-stages-after-opt.jpg`.

## 2026-11-15: M12, Android on the Galaxy S23; game sound; single player-1 input

- The same recompiled game runs on the S23 (Adreno 740): launcher, menus, fights, movies (FFmpeg for arm64), the
  game's sound (XAudio2: a muted second mastering voice had silenced everything), touch pad. Study:
  [android-1511](studies/android-1511.md), with the Adreno fixes and where the frame time goes.
- Performance: CPU-bound (GPU wait 0). Vertices no longer converted on the CPU, `getenv` out of per-draw paths,
  indirect-call cache: 22-27 → 35-40 fps in the attract fight on the phone. Intel UHD: 60 fps at 720p and 1080p.
- Button hints named after the buttons (LP / MK / HP...), player 1 on one device only (one touch moved two players),
  landscape only, screen-shaped resolutions in the game's own RESOLUTION option.
- Screenshots: `media/m12-android-fight.jpg`, `media/m12-android-menu.jpg`, `media/m12-button-names.jpg`,
  `media/m12-game-audio.jpg`, `media/m12-pc-intel-720.jpg`.

## 2026-11-15: M11, movies, ultrawide, hidden test runs

- **Movies**: the WMV movies (NVIDIA logo, the anime opening ending on the ULTRA logo, arcade prologues) play with
  FFmpeg (`runtime/src/movie.c`): picture shown over the back buffer at its proportions, sound from the file (WMA Pro
  5.1 down-mixed). DirectShow answers the real duration and position (the game read the duration before Run and
  stopped the movie at once). Screenshots: `media/m11-movie-nvidia.jpg`, `media/m11-movie-opening.jpg`,
  `media/m11-movie-logo.jpg`.
- **Audio**: the game's sound is XAudio2 2.7 (CRI), not DirectSound: it had no sound before. `hle_xaudio2.c` (engine
  thread with its own guest CPU, voices, buffers, callbacks) works but the game exits during the opening with it on,
  so it is off by default (`USF_XAUDIO2=1`) until that is found. `USF_AUDIO_DUMP` + `tools/audio_report.py` check the
  sound without ears (movie sound: present in 145 of 149 s, balanced).
- **Ultrawide (Hor+)**: study [ultrawide-1511](studies/ultrawide-1511.md): two aspect values in memory for the 3D,
  a clip-space scale for Scaleform and the HUD; 21:9 verified (menus whole, fights Hor+ with the HUD at its
  proportions, 60 fps). Screenshot: `media/m11-219-before-after.jpg`.
- **Hidden test runs**: `USF_HEADLESS=1` (no window shown, no sound; used by the test scripts).
- Fixes: `.ini` section headers kept their `]`; a `g_log` symbol clashed with glib's (pulled in by FFmpeg).

## 2026-11-15: M10, text and the character-select portrait

- Intro lines, the "PRESS START" and arcade texts came out as fragments of letters, and the painted portrait on the
  character select was missing. Followed down with new debug tools: the subtitle is a DDS image the game loads intact
  (`USF_TEXDUMP`), its memory is intact at the draw and the GPU copy is intact (`USF_TEXDBG`), the vertices are right
  (draw log now prints `DrawPrimitiveUP` vertices); the fault was in the shader translator. A ps 2.0 shader declares
  `dcl t0` (texture coordinate) and `dcl v0` (colour): both are input 0, and the `v0` declaration overwrote the flag
  set by `t0`, so `t0` was never read from the interpolated input (left undefined: per-pixel garbage on NVIDIA).
  One character in `sm3.c` (`=` -> `|=`); all 662 game shaders still translate and validate.
- Fixed by it: every intro/win line, the arcade texts, the character-select portrait, the noise in Small Airfield's
  sky, and parts of hit effects. New full stage sweep: 28/28 play with no stop
  ([STAGES.md](STAGES.md)).
- `TextureCaps` in the device caps no longer claims restrictions (POW2, SQUAREONLY, NONPOW2CONDITIONAL).
- Cruise Ship Stern's cyan HUD is the game's own look: the Xbox 360 build draws it the same way
  (`media/m10-cruise-ship-x360-vs-pc.jpg`). **28 of 28 stages clean.**
- The save works. "Any progress you make will not be saved" came from the unattended script: the cursor of "Create
  new saved data?" starts on NO and the script pressed A. With YES the game writes its save through Steam Remote
  Storage (our local files: `save.dat`, the replay slots, a list), and the next boot loads it and goes straight to
  the main menu (`media/m10-save-loaded.jpg`). Found by tracing the save code with gdb breakpoints.
- Screenshots: `media/m10-intro-text-before.jpg`, `media/m10-intro-text-after.jpg`, `media/m10-intro-text.jpg`,
  `media/m10-select-portrait.jpg`.

## 2026-11-15: M9, every stage tested; the title logo; the game folder is never written

- Stage sweep like the Xbox 360 port's: `tools/stage_sweep.sh` plays every stage of the stage select in Versus -> CPU vs
  CPU (the game's AI on both sides), one run per stage, with screenshots; `tools/stage_gallery.py` makes the gallery.
  Verified on this PC (NVIDIA RTX 3050 laptop GPU, Vulkan): **all 28 stages load and play with no stop at 60 fps
  (median), 26 of 28 clean**; Small Airfield shows a block of noise in the sky and Cruise Ship Stern a cyan wash over
  everything including the HUD. Table and pictures: [STAGES.md](STAGES.md).
- The game appends to `test\system.log` in its own folder (read whole file, add a line, write it back). Two fixes:
  writes inside the game folder now go to `~/.local/share/usfiv-pc/game/` (the Steam install is never modified; the
  `test` folder earlier runs had created there was removed), and `USF_DATA` gives each run its own data folder (three
  parallel runs appending to the same log crashed in `memcpy` with a size of -1).
- Title screen: the colour ULTRA STREET FIGHTER IV logo was missing. Scaleform decodes its images itself and sends them
  as A8B8G8R8 into A8R8G8B8 textures with `D3DXLoadSurfaceFromMemory`, which only copied identical formats; it now
  converts between the uncompressed formats and honours both rectangles. Also `UpdateSurface` and `ColorFill`.
- Unattended runs use `USF_NOVSYNC=1` (the game paces itself at 60): with the window hidden the compositor holds the
  vsync'd present and a run drops to 7-10 fps.
- Open, found on the way: the intro lines are fragments of other letters (the Scaleform glyph cache packs new glyphs
  over glyphs still in use: a lifted-code fault in its packer, to be found with the differential test); the
  character-select portrait is loaded but never drawn; the save is still not created.
- Screenshots: `media/m9-title-before.jpg`, `media/m9-title-logo.jpg`, `media/stages-sheet.jpg`, `media/stages/`.

## 2026-11-15: M8, a full Arcade match natively

- Juri vs Ibuki on Solar Eclipse, from the title screen through character select, the arcade map, loading, both
  rounds, K.O., Result, Continue and Game Over; a second Arcade run reached the VS screen and a fight with Zangief.
  60 fps in the fight, 276-300 draws/frame, 260 s with no stop (Intel UHD, Vulkan).
- Function discovery: start strength and overlap rules, orphan calls demoted, aligned vtable seeds, MSVC nop fillers
  and table alignment as padding, thunk-run seeds, final passes to a fixed point; switch-table fixes. New
  `tools/funcs/audit.py`: 286 -> 4 likely-missing functions; 44,564 functions.
- `tools/play_test.sh` (unattended scripted run with screenshots and a contact sheet), `tools/contact_sheet.py`,
  `tools/full_pipeline.sh`; `WritePrivateProfileStringA`.
- Study: [match-1511](studies/match-1511.md). Screenshots: `media/m8-first-match-sheet.jpg`, `media/m8-fight-*.jpg`.

## 2026-11-15: M7, input and menus: title screen and the save dialog

- Input: the game reads pads through DirectInput 8 (a game controller is enumerated; the keyboard and SDL3 pads feed
  it, `hle_dinput.c`) and reads input only while its window has focus: `WM_SETFOCUS` is now sent (found by following
  the guard in the game's input poll: `GetForegroundWindow`, then a flag set by WM_SETFOCUS).
- Runtime fixes from the menus: `PulseEvent` released no waiter (the loading threads waited forever), DirectShow
  `IMediaSeeking` slots, Steam utils slots, Steam Remote Storage as local files, DirectSound 8 over SDL3 (audio),
  Raw Input `WM_INPUT`, scripted input for unattended tests (`USF_INPUT`).
- Shaders: a D3D9 shader assembler for what the game assembles at run time (`d3dx9_asm.c`: vs/ps 1.x, ps 1.4
  `texld`/`phase`, co-issue) and ps 1.x in the translator (implicit colour inputs: Scaleform's UI was invisible).
- cryptopp.dll's FIPS self-check now reads its own file; its MAC does not match yet (open: a possible lifter bug in
  the SHA-1/HMAC path, to be checked with the differential test).
- Verified on this PC: Scaleform logo, title screen, the "No saved data found" dialog (screenshot
  `media/m7-save-dialog.jpg`).

## 2026-11-15: M6, renderer: the attract demo drawn natively at 60 fps

- D3D9 shader bytecode -> GLSL -> SPIR-V (`runtime/src/vk/sm3.c`; 621 of 621 game shaders validate), and a Vulkan 1.1
  renderer (`vk_core.c`, `vk_res.c`, `vk_draw.c`, `vk_pipeline.inc`): formats, uploads, render targets, pipelines,
  vertex input, constants, clears, present, renderer screenshots.
- cryptopp.dll recompiled with the same tools and linked in (the game's signature check runs for real); MMX,
  `pmuludq`, `movmskpd` in the lifter; per-instruction stops; DirectShow (movies end at once), XInput.
- Verified on this PC (Intel UHD, Vulkan): Capcom logo, then the attract demo (stage, fighters, effects, logo) at
  60 fps, ~300 draws/frame. Study: [renderer-1511](studies/renderer-1511.md).
- Screenshots: `media/m6-attract-demo.jpg`, `media/m6-attract-demo-2.jpg`.

## 2026-11-14: M5, runtime: the lifted game boots on the PC to its window and Direct3D 9 device

- Differential test (`tools/difftest/`): the original code run natively in a 32-bit process against the lifted C;
  95.0% -> 97.2% -> **99.37%** identical samples as lifter bugs were found and fixed. Study: [difftest-1411](studies/difftest-1411.md).
- Runtime (`runtime/src/`): process, loader, dispatch, guest heap, kernel32 (memory, locale, time, sync, files),
  user32 on SDL3, Steam offline layer, COM objects, Direct3D 9 (IDirect3D9, device, resources), Vulkan 1.1 presenter.
- Lifter / analysis fixes found by running the game: switch cases that are tail calls, `pushal`/`popal`, `rcl`/`rcr`,
  SSE2 integer forms, `bts` on memory, switch tables bounded by `and`, unrecognised tables as guarded switches,
  call-site argument table (`tools/funcs/callsites.py`).
- Verified on this PC: the game runs CRT start-up, WinMain, Steam, creates its window (`SSFIVAE`, 1280x720) and its
  Direct3D 9 device on Vulkan. Nothing is drawn yet. Study: [runtime-1411](studies/runtime-1411.md).
- Screenshot: `media/m4-difftest.jpg`.

## 2026-11-14: M4, x86-32 -> C lifter (first version)

- Order decided: playable on the PC first (Linux, native Vulkan, our code), then the same code on Android. Generated
  code in C (not Rust: same LLVM machine code, all-unsafe memory, slower builds), runtime in C/C++.
- `runtime/include/usf/`: `cpu.h` (machine state, guest memory), `flags.h` (lazy flags), `x87.h` (stack of doubles
  with precision control), `table.h` (address -> function table).
- `tools/lift/`: `ops.py`, `emit_int.py`, `emit_x87.py`, `emit_sse.py`, `lift.py`, `build_check.sh`.
- Verified on this PC: 44,513 of 44,793 functions lifted (99.37%); all 112 generated files compile with 0 errors for
  x86-64 and arm64 (NDK r28c). Not yet run or compared with the original code.
- Study: [lifter-1411](studies/lifter-1411.md). Screenshot: `media/m4-lift-census.jpg`.

## 2026-11-14: M2, function discovery (first version)

- `tools/funcs/`: `pe32.py` (image at its base, IAT and export names), `descent.py` (recursive descent of one
  function), `jumptables.py` (MSVC switch tables, direct and byte-indexed), `discover.py` (seeds, rounds, rejection of
  data that looks like code, "never returns", settle pass), `coverage_map.py` (picture of `.text`).
- Verified on this PC: **44,793 functions**, 2.01 M instructions, 668 switch tables, 0 undecodable paths, 99.88% of
  `.text` classified (0.12% unclaimed), 3 min 36 s. Not yet compared with an independent tool or the running game.
- Study: [functions-1411](studies/functions-1411.md). Screenshots: `media/m2-discover.jpg`, `media/m2-coverage-map.jpg`.

## 2026-11-14: M1, first read of the Steam install

- Repository created (private), with the rules of CastlevaniaPCRecomp ([RULES.md](RULES.md)) and the plan
  ([PLAN.md](PLAN.md)): Android arm64, Vulkan 1.1 on every GPU, no runtime translation.
- `tools/pe_info.py`: PE facts of `SSFIV.exe` and the shipped DLLs. Verified on this PC: PE32 i386, MSVC 2010, image
  base `0x00400000` with relocations stripped, no copy-protection wrapper section, 425 imports from 21 DLLs, 154 exports
  with Scaleform C++ names, Lua / zlib / libjpeg / Scaleform / CRI embedded.
- `tools/x86_census.py`: ~2 M instructions, 14,397 direct call targets, 31,917 indirect calls, 652 jump-table jumps;
  float math mostly SSE (71 k) with 44 k x87 instructions.
- `tools/term_shot.py`: terminal pictures of tool output for the docs; `tools/check_repo.py`: the 700-line and
  no-game-content rules.
- Study: [analysis-1411](studies/analysis-1411.md). Screenshots: `media/m1-pe-info.jpg`, `media/m1-x86-census.jpg`.
