# x86-32 -> C lifter, first version (2026-11-14)

**Question:** can every function of `SSFIV.exe` be translated ahead of time to C that compiles for both targets, the
PC (Linux x86-64) and Android (arm64)?

**Method:** `tools/lift/lift.py` over the function list of [functions-1411](functions-1411.md), then
`tools/lift/build_check.sh` compiles every generated file with the host clang (x86-64) and the NDK r28c clang
(`aarch64-linux-android24`), flags `-O2 -ffp-contract=off -fwrapv -fno-strict-aliasing`.

```
.venv/bin/python -I tools/lift/lift.py            # private/lifted/lifted_NNN.c, lifted.h, lifted_table.c, census.json
sh tools/lift/build_check.sh 12
```

## Design

| Piece | Choice | Where |
|---|---|---|
| Function | `void f_<addr>(CPU *c)`, one C function per x86 function | `tools/lift/lift.py` |
| Registers | C locals loaded from `CPU` at entry, written back around calls, indirect jumps and returns | `lift.py` (SYNC/LOAD) |
| Memory | one 4 GiB reservation, guest address `a` is `usf_mem + a`; the image sits at its own base | `runtime/include/usf/cpu.h` |
| Stack | the real x86 stack in guest memory: `call` pushes the return address, `ret n` pops it and n bytes | `lift.py` |
| Flags | lazy: kind, result and operands in four locals; a consumer asks for one condition, clang folds it | `runtime/include/usf/flags.h` |
| Internal jumps | `goto`; switch tables become a C `switch` on the address read from the table | `lift.py` |
| Other functions | direct calls and tail calls by name; indirect calls/jumps and imports through `usf_icall` | `lift.py`, `runtime/include/usf/table.h` |
| x87 | 8 doubles; results rounded to float when the control word asks for 24-bit precision (Direct3D 9 sets it) | `runtime/include/usf/x87.h`, `tools/lift/emit_x87.py` |
| x87 register forms | decoded from the opcode bytes (Intel manual), not from the disassembler's names | `emit_x87.py` |
| SSE | `c->xmm[]` as a union; no fused multiply-add (`-ffp-contract=off`) so results match the SSE unit | `tools/lift/emit_sse.py` |
| Atomics | `lock` forms and `xchg` with memory as `__atomic` builtins (the game has threads) | `tools/lift/emit_int.py` |

**Why C (not Rust).** The output is ~2 M machine-generated instructions. C and Rust both go through LLVM and give the
same machine code here, but every guest memory access is a raw pointer (all `unsafe` in Rust), bounds checks would only
slow it down, and Rust compiles large generated code much more slowly. The runtime can still be any language.

## Results (verified on this PC, 2026-11-14)

![lift.py census and build check](../media/m4-lift-census.jpg)

| Measure | Value |
|---|---|
| functions lifted | **44,513 of 44,793 (99.37%)**, 69 s |
| stubs (stop with the address and the reason if ever called) | 280 |
| generated C files that compile, x86-64 / arm64 | **112 / 112**, 0 errors, 145 s with 12 jobs |
| machine code produced | 27.9 MB (x86-64), 27.0 MB (arm64), from 5.4 MB of x86 |

The 280 stubs: 45 empty starts, and instructions that do not appear in 32-bit user-mode game code (`les`, `lds`,
`arpl`, `daa`/`aas`/`aam`, `cli`/`sti`, far jumps, segment register moves, 16-bit `push`). Those are function starts
that are really data (see the open points of [functions-1411](functions-1411.md)); a stub costs nothing unless it is
called, and if it is, the runtime prints its address.

Bugs found and fixed while measuring (each moved the number): `movsx` taken for the string instruction `movs` (798
functions), SSE instructions with an immediate (`shufps`, `pshufd`) taken for moves (195), `cvttss2si` with a memory
source (34), missing labels for fall-through after an embedded table (21 files did not compile).

## What is not verified yet

- **That the C does what the x86 does.** It compiles; it has not run. Next step: a differential test that runs sampled
  functions both ways on this PC (the original code natively in a 32-bit process, `lib32-glibc` is installed, and the
  lifted C) from the same random registers and memory, and compares registers, flags, stack and memory.
- **Speed.** 5x code growth comes mostly from writing all registers back around every call; the hot paths will be
  measured once the game runs.
- **Exceptions** (C++ `throw` through `RaiseException` and the SEH chain at `fs:[0]`): the lifted code has no way yet
  to unwind a C function stack to a `catch` in another function. To be designed in the runtime (M5).
