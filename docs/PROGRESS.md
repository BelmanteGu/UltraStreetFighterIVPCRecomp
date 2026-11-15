# Progress

Dated entries, newest first. Each entry says what was done, what was verified (and where) and links its study and
screenshots.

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
