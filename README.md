# Ultra Street Fighter IV (PC) Recomp

Static recompilation of the **Windows (Steam) build of Ultra Street Fighter IV** (`SSFIV.exe`, x86-32, MSVC 2010) to
native **Android arm64**, with graphics through **Vulkan 1.1** so that every phone GPU can run it (Adreno first, Mali,
PowerVR and Xclipse too). No CPU emulation and no runtime translation in the result: no FEX, box64, Wine or Proton.

> [!IMPORTANT]
> **This repository contains no game code or assets.** No executables, DLLs, game archives, shaders, recompiled output
> or captures of the game's data. Everything derived from the game stays in `private/` (gitignored). To use it you need
> **your own copy** of the game on Steam (the install is read in place; nothing is copied into this repository).

> [!NOTE]
> **Status (2026-11-15): M11, movies and ultrawide.** The opening movies play (FFmpeg) and 21:9 / 32:9 screens get a
> wider view in the fights with the HUD at its proportions ([ultrawide-1511](docs/studies/ultrawide-1511.md)).
> Before that, **M10, text and portraits.** Intro lines, menu texts and the character-select portrait
> are drawn right (a shader-translator fault); all 28 stages clean; the save is written and loaded. Before that, **M9, every stage.** All 28 stages play natively at 60 fps in CPU vs CPU, all clean
> ([STAGES.md](docs/STAGES.md)). Before that, **M8, a full match.** A whole Arcade match runs natively on Linux at 60 fps: character
> select, loading, the fight, K.O., result and Game Over ([match-1511](docs/studies/match-1511.md)).
> Before that, **M6, renderer.** The game's attract demo runs natively on Linux at 60 fps, drawn by its own
> shaders translated to SPIR-V on Vulkan 1.1 ([renderer-1511](docs/studies/renderer-1511.md)).
> Before that, **M5, runtime.** The lifted game boots natively on Linux: CRT start-up, WinMain, Steam
> (offline layer), its window and its Direct3D 9 device on Vulkan ([runtime-1411](docs/studies/runtime-1411.md)).
> The lifted C matches the original x86 code on 99.37% of the differential-test samples
> ([difftest-1411](docs/studies/difftest-1411.md)). Before that, **M4, lifter.** 44,513 of 44,793 functions (99.37%) translated to C that compiles for x86-64
> and arm64 ([lifter-1411](docs/studies/lifter-1411.md)); not run yet. Before that, **M2, function discovery.** The executable is plain x86-32 code with no copy-protection wrapper,
> a fixed image base and 425 Windows imports; its float math is mostly SSE ([analysis-1411](docs/studies/analysis-1411.md)).
> A first function list has 44,793 functions covering 99.88% of `.text` with no undecodable path
> ([functions-1411](docs/studies/functions-1411.md)).

![21:9 Hor+, native](docs/media/m11-219-fight.jpg)

## Why the PC build

The Xbox 360 build already runs natively on Android ([UltraStreetFighterIVRecomp](https://github.com/BelmanteGu/UltraStreetFighterIVRecomp)).
The PC build is the same game from the same source, but it is the copy most people own (Steam), it is the build the PC
mods target, and it carries the last PC updates. Its renderer, Android app and data-format knowledge are reused from the
Xbox 360 port; what is new here is the x86-32 recompiler and the Windows runtime.

## Documentation

| Page | What it has |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | The architecture, the milestones, the risks |
| [docs/RULES.md](docs/RULES.md) | How this repository is kept (700-line files, docs, screenshots, private data) |
| [docs/PROGRESS.md](docs/PROGRESS.md) | What was done and verified, by date |
| [docs/STAGES.md](docs/STAGES.md) | Every stage played natively: status, fps, pictures |
| [docs/studies/](docs/studies/) | One study per question, with the numbers |

## Studies

| Study | Question | Answer in one line |
|---|---|---|
| [ultrawide-1511](docs/studies/ultrawide-1511.md) | Can it fill a 21:9 screen without stretching? | yes: Hor+ fights, HUD at its proportions, whole menus |
| [match-1511](docs/studies/match-1511.md) | Does a whole match run natively? | yes: Arcade from title to Game Over at 60 fps, no stop in 260 s |
| [analysis-1411](docs/studies/analysis-1411.md) | What is in the Steam build and what does it need? | x86-32, fixed base, no wrapper, 425 imports, ~2 M instructions, mostly SSE math |
| [renderer-1511](docs/studies/renderer-1511.md) | Can D3D9 be drawn natively on Vulkan 1.1? | yes: attract demo at 60 fps with the game's own shaders |
| [runtime-1411](docs/studies/runtime-1411.md) | How far does the lifted game boot on the PC? | to its window and Direct3D 9 device on Vulkan |
| [difftest-1411](docs/studies/difftest-1411.md) | Does the lifted C do what the x86 does? | 99.37% of samples identical to the original run natively |
| [lifter-1411](docs/studies/lifter-1411.md) | Can every function become C for both targets? | 99.37% lifted, 112/112 files compile for x86-64 and arm64; not run yet |
| [functions-1411](docs/studies/functions-1411.md) | Where does every function start and end? | 44,793 functions, 668 switch tables, 99.88% of `.text` classified, 0 undecodable paths |

## Tools

All read the game in place and write nothing into it. `private/` (gitignored) holds anything derived from the game.

| Tool | What it does |
|---|---|
| [tools/pe_info.py](tools/pe_info.py) | PE facts: sections, base, imports, exports, PDB path, wrapper check, embedded libraries |
| [tools/x86_census.py](tools/x86_census.py) | Instruction census of `.text`: x87/SSE, calls, jump tables |
| [tools/funcs/discover.py](tools/funcs/discover.py) | Function discovery: seeds, recursive descent, switch tables, "never returns", settle pass; writes `private/analysis/functions.json` |
| [tools/funcs/coverage_map.py](tools/funcs/coverage_map.py) | Picture of `.text`: code, switch tables, padding, unclaimed |
| [tools/lift/lift.py](tools/lift/lift.py) | The lifter: every function to C (`private/lifted/`), with a census of what is not handled |
| [tools/lift/build_check.sh](tools/lift/build_check.sh) | Compiles all lifted C for x86-64 and arm64 and counts errors |
| [tools/funcs/callsites.py](tools/funcs/callsites.py) | Argument bytes pushed at every indirect call site (for the runtime's objects) |
| [tools/difftest/difftest.py](tools/difftest/difftest.py) | Differential test: original x86 (native, 32-bit) vs lifted C, same inputs |
| [runtime/build.sh](runtime/build.sh) | Builds the PC executable `private/build/usfiv` (runtime + lifted code) |
| [tools/play_test.sh](tools/play_test.sh) | Unattended run with a scripted pad, screenshots and a contact sheet (`private/play/`) |
| [tools/stage_sweep.sh](tools/stage_sweep.sh) | Every stage in CPU vs CPU, one run each, with screenshots (`private/sweep/`) |
| [tools/stage_gallery.py](tools/stage_gallery.py) | The stage gallery for `docs/` from a sweep |
| [tools/funcs/audit.py](tools/funcs/audit.py) | Counts places where a function is likely still missing |
| [tools/term_shot.py](tools/term_shot.py) | Terminal-style JPEG of a tool's output, for `docs/media/` |
| [tools/check_repo.py](tools/check_repo.py) | Checks the rules: files of at most 700 lines, no game content tracked |

Setup: `python3 -m venv .venv && .venv/bin/pip install pefile capstone pillow`; clang, and the Android NDK for arm64.

## Building and running (PC, Linux)

Needs clang, SDL3, the Vulkan loader, libshaderc, FFmpeg (libavformat/libavcodec/libswscale/libswresample), Python 3 with `pefile capstone pillow`, and the game installed
through Steam. Everything derived from the game is generated locally into `private/`.

```sh
python3 -m venv .venv && .venv/bin/pip install pefile capstone pillow
sh tools/full_pipeline.sh   # or step by step:
.venv/bin/python -I tools/funcs/discover.py && .venv/bin/python -I tools/funcs/callsites.py
.venv/bin/python -I tools/lift/lift.py && sh tools/lift/build_check.sh
.venv/bin/python -I tools/funcs/discover.py --exe cryptopp.dll --out private/analysis_cryptopp
.venv/bin/python -I tools/lift/lift.py --exe cryptopp.dll --analysis private/analysis_cryptopp --out private/lifted_cryptopp --table usf_table_cryptopp
LIFTED=private/lifted_cryptopp OBJ=private/obj_cryptopp sh tools/lift/build_check.sh
sh runtime/build.sh
private/build/usfiv          # run from the repository root
```

Keyboard (player 1, a DirectInput pad): arrows or WASD move, U I O = light / medium / heavy punch, J K L = light /
medium / heavy kick, Enter = Start, Backspace / Esc = Back, Q / E = 3 punches / 3 kicks. Game controllers work
through SDL3.

| Variable | Effect |
|---|---|
| `USF_LOG=1` | log every Windows call the game makes |
| `USF_SHOT=600,900` `USF_SHOT_DIR=dir` | write the back buffer of those frames as PPM (`tools/shots_to_jpg.py`) |
| `USF_INPUT="700-706:S;900-906:A"` | press pad buttons during frame ranges (unattended tests) |
| `USF_ALWAYS_FOCUS=1` | keep reading input when the window loses focus |
| `USF_DRAWLOG=frame` | log every draw of that frame |
| `USF_SHADER_DUMP=dir` | write the game's shaders (`tools/sm3_test.c` translates them) |
| `USF_GPU=name` | prefer the Vulkan device whose name contains this |
| `USF_NOVSYNC=1` | present without waiting for vblank (the game still paces itself at 60; use it for unattended runs) |
| `USF_ASPECT=auto` | `auto` (window shape), `16:9`, `21:9`, `32:9` or a number: ultrawide Hor+ |
| `USF_ASPECT_2D=stretch` | menus filling a wide screen (`stretch`) or at their proportions (`fit`) |
| `USF_HEADLESS=1` | no window shown and no sound (unattended tests) |
| `USF_XAUDIO2=1` | the game's sound through XAudio2 (work in progress) |
| `USF_AUDIO_DUMP=dir` | write each audio source as raw float (`tools/audio_report.py`) |
| `USF_DATA=dir` | our data folder (default `~/.local/share/usfiv-pc`: saves, settings, copies of files the game writes in its folder) |
| `USF_TEXLOG=1` | log texture creation and the DDS files the game loads |
| `USF_TEXDUMP=dir` | write every DDS the game loads to `dir` (keep it under `private/`) |
| `USF_TEXDBG=WxH` | with `USF_DRAWLOG` and `USF_SHOT_DIR`: texture 0 of that size as the game's memory and the GPU hold it |

## Sister projects

[UltraStreetFighterIVRecomp](https://github.com/BelmanteGu/UltraStreetFighterIVRecomp) (Xbox 360 build, native on
Android), [CastlevaniaPCRecomp](https://github.com/BelmanteGu/CastlevaniaPCRecomp) (the x86 PC -> arm64 lifter this
project starts from).
