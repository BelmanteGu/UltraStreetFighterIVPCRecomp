# Function discovery, first version (2026-11-14)

**Question:** where does every function of `SSFIV.exe` start and end? An x86-32 PE has no `.pdata` (the x86-64 function
table CastlevaniaPCRecomp started from), the PDB is not shipped, and the lifter needs a function list.

**Method:** `tools/funcs/discover.py` (with `pe32.py`, `descent.py`, `jumptables.py`), read-only on the install:

```
.venv/bin/python -I tools/funcs/discover.py          # writes private/analysis/functions.json and text_owner.bin
.venv/bin/python -I tools/funcs/coverage_map.py --out docs/media/m2-coverage-map.jpg
```

1. Seeds: the entry point and the 154 exports.
2. Recursive descent (capstone) from each start: fall-through, jumps, MSVC switch tables (`jmp [R*4+T]`, with or without
   a byte index table, bounded by the `cmp R,N` before it), stopping at `ret`, traps, tail jumps to known starts and
   calls that do not return. Every direct call target becomes a start.
3. Code pointers in `.rdata`/`.data` (vtables, initializer and `atexit` tables, exception tables) and code addresses
   used as instruction values, when they land in bytes no function claims yet.
4. Gap fill: in unclaimed bytes, the first byte after padding (`int3`/`nop`) and every `push ebp; mov ebp,esp`.
5. "Never returns": a function whose every path ends in a trap or a call that does not return
   (`ExitProcess`, `RaiseException`, and the chain of functions built on them). Callers are re-explored.
6. Rounds repeat (8), then a settle pass re-explores every function that was explored before a start inside its code
   was known, and the gaps that frees are filled again.

Weak candidates (pointers, gaps, code references) are checked, because data can look like code:

| Check | Rejects |
|---|---|
| a path hits bytes that do not decode, or `retf`/`iret`/`in`/`out` | data decoded as code |
| starts with `int3` or `00 00` | padding and zero data |
| the start lies **inside** an instruction of a function with an equal or stronger origin | misaligned pointers |
| the function's own code **flows into** it (fall-through not after a `call`, or a conditional jump) | `case` labels and `catch` targets that a pointer named before the function was explored |

Strength: entry, exports and call targets > gap and code references > data pointers, plus one for a classic prologue.

## Results (verified on this PC, 2026-11-14, 3 min 36 s)

![discover.py output](../media/m2-discover.jpg)

![.text coverage map](../media/m2-coverage-map.jpg)

| Measure | Value |
|---|---|
| functions | **44,793** |
| instructions in them | 2,011,700 (linear sweep in M1: 1,979,800) |
| found as: data pointers / call targets / gap fill / exports / code refs / entry | 20,571 / 12,042 / 11,977 / 143 / 59 / 1 |
| switch tables | 668 (59 without a recognised bound: read while entries point into `.text`) |
| functions that never return | 481 |
| paths that hit undecodable bytes | **0** |
| `.text` classified | code 95.46%, switch tables 0.37%, padding 4.05%, **unclaimed 0.12%** (6,307 bytes) |
| code bytes decoded by 2+ functions | 251,732 (4.8% of code) |
| indirect jumps that are not tables | 1,005 (import thunks `jmp [IAT]` and indirect tail calls) |

How the numbers moved while the tool was built (each step is a fix of a measured problem):

| Version | Functions | Unclaimed | Undecodable paths | Shared code |
|---|---|---|---|---|
| first descent | 51,837 | 5.02% | 5,478 | - |
| conservative "never returns", garbage rejected | 44,578 | 2.89% | 359 | - |
| decoding not cut at the next start; misaligned pointers rejected | 44,990 | 0.18% | 0 | - |
| gap fill after every padding run and prologue | 47,073 | 0.02% | 0 | - |
| labels that the code flows into rejected | 44,676 | 0.11% | 0 | 601 KB |
| settle pass (stale explorations redone) | **44,793** | 0.12% | 0 | 252 KB |

## What is still open (not verified)

- **No ground truth yet.** The list is self-consistent (no undecodable path, 99.88% of `.text` classified), but it has
  not been compared with an independent tool (Ghidra/IDA) or with the running game. A sample of unusual first bytes
  showed real functions (`mov ecx, offset obj; jmp dtor`: initializer/`atexit` stubs, ~590) and some function pieces
  that start after a call that probably does not return.
- **Shared code (4.8%)** comes from starts that are really labels inside another function (a pointer to a `catch`
  block or a `case`): the piece decodes back into its parent. For the recompiler this is an over-approximation: an
  extra entry point costs code size, not correctness. A **missing** start is the dangerous case: an indirect call to it
  would find no lifted function. The runtime will report such addresses (M5) and they go back into the list.
- **C++ exception metadata** (MSVC `FuncInfo`, unwind maps, `catch` handlers) is not parsed yet. Parsing it will name
  the `catch` funclets precisely instead of finding them as pointers.

## Conclusion

The function list is good enough to start the lifter (M4) on: every byte of code is in some function, every switch
table found is bounded or checked, and nothing undecodable was followed. Next: the exception tables (precise funclets),
then names from the Xbox 360 build (M3).
