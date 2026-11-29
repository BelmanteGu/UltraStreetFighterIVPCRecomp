<div align="center">

<img src="docs/media/icon.png" width="128" alt="USFIV PC Recomp icon">

# Ultra Street Fighter IV — PC Recomp

**The Steam version of Ultra Street Fighter IV, statically recompiled to native code.**

Every function of `SSFIV.exe` (x86-32) translated to C and compiled for x86-64 and ARM64, with its own Windows
runtime and a Direct3D 9 → Vulkan 1.1 renderer. Linux today, Android next. No emulation, no Wine, no FEX, no box64.

<img src="https://img.shields.io/badge/linux-x86--64-C81E12?style=for-the-badge&logo=linux&logoColor=white&labelColor=3a3540" alt="Linux x86-64">
<img src="https://img.shields.io/badge/android-ARM64-F07A1E?style=for-the-badge&logo=android&logoColor=white&labelColor=3a3540" alt="Android ARM64">
<img src="https://img.shields.io/badge/graphics-vulkan%201.1-C81E12?style=for-the-badge&logo=vulkan&logoColor=white&labelColor=3a3540" alt="Vulkan 1.1">
<img src="https://img.shields.io/badge/recompiled-44%2C564%20functions-9A9CA2?style=for-the-badge&labelColor=3a3540" alt="44,564 functions">
<img src="https://img.shields.io/badge/stages-28%2F28%20clean-2ea44f?style=for-the-badge&labelColor=3a3540" alt="28/28 stages">

<a href="#%EF%B8%8F-how-it-works"><img src="https://img.shields.io/badge/how%20it-works-1e1a26?style=for-the-badge&labelColor=3a3540" alt="How it works"></a>
<a href="docs/BUILDING.md"><img src="https://img.shields.io/badge/build-from%20source-1e1a26?style=for-the-badge&labelColor=3a3540" alt="Build from source"></a>
<a href="docs/PROGRESS.md"><img src="https://img.shields.io/badge/progress-log-1e1a26?style=for-the-badge&labelColor=3a3540" alt="Progress"></a>
<a href="https://www.youtube.com/@belmante"><img src="https://img.shields.io/badge/youtube-Projeto%20Belmante-FF8A1F?style=for-the-badge&logo=youtube&logoColor=white&labelColor=3a3540" alt="Projeto Belmante on YouTube"></a>

</div>

---

> [!IMPORTANT]
> **No game files are included.** This repository has no executables, DLLs, game archives, shaders, recompiled
> output or artwork of the game. Everything derived from the game is generated on your machine into `private/`
> (git-ignored). You need **your own copy** of Ultra Street Fighter IV on Steam; it is read in place and never modified.

## 📸 Screenshots

<div align="center">

| Ultrawide 21:9 (Hor+) | Before (the game stretched) |
|:---:|:---:|
| <img src="docs/media/m11-219-fight.jpg" alt="21:9 Hor+"> | <img src="docs/media/m11-219-before.jpg" alt="21:9 stretched"> |
| <img src="docs/media/m11-219-select.jpg" alt="Character select, 21:9"> | <img src="docs/media/m11-219-menu.jpg" alt="Menu, 21:9"> |

| Android (Galaxy S23) | Opening movie | Intro, subtitles |
|:---:|:---:|:---:|
| <img src="docs/media/m12-android-fight.jpg" alt="Android"> | <img src="docs/media/m11-movie-opening.jpg" alt="Opening"> | <img src="docs/media/m10-intro-text.jpg" alt="Intro"> |

All 28 stages: [docs/STAGES.md](docs/STAGES.md) · ultrawide: [ultrawide-1511](docs/studies/ultrawide-1511.md)

</div>

## ✨ Features

| | |
|---|---|
| 🚀 **Native** | 44,564 functions of `SSFIV.exe` (and all of `cryptopp.dll`) recompiled to C: x86 registers, flags, x87 and SSE as C, compiled with clang for x86-64 and ARM64. |
| 🎨 **Vulkan 1.1** | Direct3D 9 implemented on Vulkan; the game's own shaders (SM 1.x – 3.0) translated to SPIR-V at run time. 60 fps. |
| 🖥️ **Ultrawide** | 21:9 and 32:9 with a wider view in the fights (Hor+), the HUD at its proportions, whole menus. Anime cutscenes stay 16:9. |
| 🎬 **Movies** | The WMV opening and arcade movies played with FFmpeg, with their sound. |
| 🥊 **Everything plays** | Arcade from title to Game Over, Versus, all 28 stages, saves through a local Steam Remote Storage. |
| 🎮 **Input** | Keyboard, controllers (SDL3) as DirectInput / XInput pads; touch controls on Android. |
| 🔒 **Your files stay yours** | The Steam folder is never written; anything the game writes there goes to the app's own folder. |

## 📋 Requirements

| | |
|---|---|
| **Game** | Ultra Street Fighter IV on Steam (Windows build, the one with `SSFIV.exe`) |
| **PC** | Linux x86-64, a Vulkan 1.1 GPU |
| **Android** | ARM64, Android 10+, Vulkan 1.1 (Adreno, Mali, Xclipse, PowerVR); the game folder copied to the phone |

## 📲 Installing

**PC (Linux):** build it ([docs/BUILDING.md](docs/BUILDING.md)) and run `private/build/usfiv`; it finds the Steam
install by itself.

**Android (work in progress):**
1. Build the APK ([docs/BUILDING.md](docs/BUILDING.md#android-arm64)) and install it.
2. Copy the game folder (`Super Street Fighter IV - Arcade Edition`) to the phone, for example to `USFIV/`.
3. Open **Ultra SFIV**: **OPTIONS → ABOUT → GAME FOLDER**, allow access to files and pick it (it is read where it
   is); or **GAME FILES** to import a `.zip` of it.
4. **PLAY**. In the game the **MENU** key (or BACK, or a controller's Guide) opens the pause: options, button
   positions, home screen.

The launcher follows the game's own menu style ([mockup](docs/mockups/launcher.html)); touch, controllers and
keyboards drive every screen. **OPTIONS**: GAME (language English / Português, anime movies, resolution scale
270p-1080p, FPS counter), CONTROLS (the touch arcade stick: shown, hidden with a controller, opacity, size, button
positions, vibration, Xbox letters), ABOUT (game folder, saves backup / restore, diagnostics).

| Home | Options | In game |
|---|---|---|
| <img src="docs/media/m14-home.jpg" alt="Home"> | <img src="docs/media/m14-options-game.jpg" alt="Options"> | <img src="docs/media/m14-pause.jpg" alt="Pause"> |

## ⚙️ How it works

```
SSFIV.exe (x86-32) ──► function discovery ──► lifter ──► C ──► clang ──► x86-64 / ARM64
                         tools/funcs/            tools/lift/

runtime (C)
 ├─ kernel32, user32, Steam (offline), DirectInput, XInput, DirectShow (FFmpeg), XAudio2 …
 ├─ Direct3D 9 ──► Vulkan 1.1   (shaders: D3D bytecode ──► GLSL ──► SPIR-V)
 └─ ultrawide: Hor+ camera values + 2D at its proportions
```

The method, with the numbers, is told one question at a time in [docs/studies/](docs/studies/).

## 🛠️ Building from source

See [docs/BUILDING.md](docs/BUILDING.md). Short version (Linux, the game installed through Steam):

```sh
python3 -m venv .venv && .venv/bin/pip install pefile capstone pillow numpy
sh tools/full_pipeline.sh          # discovery, lifter, compile, runtime -> private/build/usfiv
sh tools/android/build_native.sh   # Android: libmain.so
sh tools/android/build_apk.sh      # Android: private/android/usfiv-pc.apk
```

## 📊 Status

| | |
|:---:|---|
| ✅ | Boots, menus, Arcade from title to Game Over, Versus, saves, 60 fps (Linux, Intel UHD and RTX 3050) |
| ✅ | All 28 stages clean ([STAGES.md](docs/STAGES.md)) |
| ✅ | Ultrawide 21:9 Hor+ ([ultrawide-1511](docs/studies/ultrawide-1511.md)) |
| ✅ | Movies (FFmpeg) |
| ✅ | Game sound (XAudio2) and movies |
| ✅ | Android: plays on the Galaxy S23 (launcher, touch, sound, movies) ([android-1511](docs/studies/android-1511.md)) |
| ✅ | Android at 60 fps in fights: Galaxy S23 and Galaxy Tab S6 Lite (played by the owner, 2026-11-29) |

## 📚 Documentation

| Page | What it has |
|---|---|
| [docs/PROGRESS.md](docs/PROGRESS.md) | What was done and verified, by date, with screenshots |
| [docs/STAGES.md](docs/STAGES.md) | Every stage played natively: status, fps, pictures |
| [docs/BUILDING.md](docs/BUILDING.md) | Building, the tools, the runtime's variables |
| [docs/PLAN.md](docs/PLAN.md) · [docs/RULES.md](docs/RULES.md) | The plan; how the repository is kept |

| Study | Question | Answer in one line |
|---|---|---|
| [android-1511](docs/studies/android-1511.md) | Does it run on a phone, and what limits it? | yes, on the S23 (35-40 fps in fights at the time; 60 fps since, see PROGRESS) |
| [ultrawide-1511](docs/studies/ultrawide-1511.md) | Can it fill a 21:9 screen without stretching? | yes: Hor+ fights, HUD at its proportions, whole menus |
| [match-1511](docs/studies/match-1511.md) | Does a whole match run natively? | yes: Arcade from title to Game Over at 60 fps |
| [renderer-1511](docs/studies/renderer-1511.md) | Can D3D9 be drawn natively on Vulkan 1.1? | yes: the game's own shaders, 60 fps |
| [runtime-1411](docs/studies/runtime-1411.md) | How far does the lifted game boot on the PC? | to its window and Direct3D 9 device on Vulkan |
| [difftest-1411](docs/studies/difftest-1411.md) | Does the lifted C do what the x86 does? | 99.37% of samples identical to the original |
| [lifter-1411](docs/studies/lifter-1411.md) | Can every function become C for both targets? | 99.37% lifted, compiles for x86-64 and arm64 |
| [functions-1411](docs/studies/functions-1411.md) | Where does every function start and end? | 44,793 functions (44,564 after M8), 668 switch tables |
| [analysis-1411](docs/studies/analysis-1411.md) | What is in the Steam build? | x86-32, fixed base, no wrapper, 425 imports, mostly SSE |

## ⚖️ Legal

- Ultra Street Fighter IV © CAPCOM. This project is **not affiliated with or endorsed by** Capcom.
- This repository contains **no** game code or assets; the game is read from the user's own copy. The launcher art
  of a local Android build comes from files the builder provides (`Imgs/`, not in git).
- Builds made from it contain code recompiled from your copy of the game: they are for your own use only.

## 💜 Credits

- [SDL](https://libsdl.org/), [Vulkan](https://www.vulkan.org/), [shaderc/glslang](https://github.com/google/shaderc),
  [FFmpeg](https://ffmpeg.org/), [Capstone](https://www.capstone-engine.org/), [pefile](https://github.com/erocarrera/pefile)
- Method and renderer ideas from the Xbox 360 port, [UltraStreetFighterIVRecomp](https://github.com/BelmanteGu/UltraStreetFighterIVRecomp),
  and the x86 lifter of [CastlevaniaPCRecomp](https://github.com/BelmanteGu/CastlevaniaPCRecomp)
- And Street Fighter IV by Capcom and Dimps. Go buy it if you haven't.
