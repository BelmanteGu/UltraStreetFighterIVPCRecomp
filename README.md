# Ultra Street Fighter IV (PC) Recomp

Static recompilation of the **Windows (Steam) build of Ultra Street Fighter IV** (`SSFIV.exe`, x86-32, MSVC 2010) to
native **Android arm64**, with graphics through **Vulkan 1.1** so that every phone GPU can run it (Adreno first, Mali,
PowerVR and Xclipse too). No CPU emulation and no runtime translation in the result: no FEX, box64, Wine or Proton.

> [!IMPORTANT]
> **This repository contains no game code or assets.** No executables, DLLs, game archives, shaders, recompiled output
> or captures of the game's data. Everything derived from the game stays in `private/` (gitignored). To use it you need
> **your own copy** of the game on Steam (the install is read in place; nothing is copied into this repository).

> [!NOTE]
> **Status (2026-11-14): M1, analysis.** The executable is plain x86-32 code with no copy-protection wrapper, a fixed
> image base and 425 Windows imports; its float math is mostly SSE. See [docs/studies/analysis-1411.md](docs/studies/analysis-1411.md).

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
| [docs/studies/](docs/studies/) | One study per question, with the numbers |

## Studies

| Study | Question | Answer in one line |
|---|---|---|
| [analysis-1411](docs/studies/analysis-1411.md) | What is in the Steam build and what does it need? | x86-32, fixed base, no wrapper, 425 imports, ~2 M instructions, mostly SSE math |

## Tools

All read the game in place and write nothing into it. `private/` (gitignored) holds anything derived from the game.

| Tool | What it does |
|---|---|
| [tools/pe_info.py](tools/pe_info.py) | PE facts: sections, base, imports, exports, PDB path, wrapper check, embedded libraries |
| [tools/x86_census.py](tools/x86_census.py) | Instruction census of `.text`: x87/SSE, calls, jump tables |
| [tools/term_shot.py](tools/term_shot.py) | Terminal-style JPEG of a tool's output, for `docs/media/` |
| [tools/check_repo.py](tools/check_repo.py) | Checks the rules: files of at most 700 lines, no game content tracked |

Setup: `python3 -m venv .venv && .venv/bin/pip install pefile capstone pillow`.

## Sister projects

[UltraStreetFighterIVRecomp](https://github.com/BelmanteGu/UltraStreetFighterIVRecomp) (Xbox 360 build, native on
Android), [CastlevaniaPCRecomp](https://github.com/BelmanteGu/CastlevaniaPCRecomp) (the x86 PC -> arm64 lifter this
project starts from).
