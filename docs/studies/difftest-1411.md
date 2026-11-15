# Differential test: the lifted C against the original x86 code (2026-11-14)

**Question:** does the lifted C compute what the original x86 code computes?

**Method:** two programs build the same guest memory from the same seed and run one function each:

| Side | Program | How it runs the function |
|---|---|---|
| original | `private/difftest/oracle32` (`tools/difftest/oracle32.c`) | natively, in a 32-bit Linux process: the image mapped at `0x00400000`, `fs` pointed at a fake TEB through an LDT entry, the Windows x87 control word (`0x27F`), no emulator |
| lifted | `private/difftest/lifted64` (`tools/difftest/lifted64.c`) | the lifted C (all 45,000 functions linked in) on x86-64, inside a 4 GiB reservation where only the same regions are mapped |

Inputs: registers, xmm0-7, 1 MiB of scratch and 1 MiB of stack filled from the seed (dwords are often pointers back
into the scratch, small integers or sane floats), and the image's own `.data`. Both sides return through the same
address (`0x7FFE0F00`, so code that copies its return address sees the same value). Compared: the 8 registers, x87
TOP and `st(0)`, a hash of xmm0-7 and a hash of scratch, stack and `.data`. A sample counts only if the original
completed; an import call ends a sample as a crash on both sides (int3 page / no thunk).

```
sh tools/difftest/build.sh
.venv/bin/python -I tools/difftest/difftest.py --funcs 3000 --seeds 3
```

## Results (verified on this PC, 2026-11-14)

![difftest output](../media/m4-difftest.jpg)

| Run | Lifter state | Compared samples | Identical |
|---|---|---|---|
| 1 | first lifter | 1,796 in 919 functions | 95.04% |
| 2 | function extent not capped at the next start; same return address on both sides | 1,737 in 875 functions | 97.24% |
| 3 | `rep ret`, `fprem1`, `xlatb`; a `jmp` to code right after `int3` padding is a tail call | 1,734 in 913 functions | **99.37%** |

What each run found (fixed, then re-measured):

- **"jump outside the function" (run 1):** a false function start in the middle of a real function cut it; the jumps
  that pass over it had nowhere to go. The lifter now stops a function only exactly at other starts.
- **Return address copies (run 1):** functions that copy their own return address (`__chkstk`-like prologues) saw
  different values; both sides now return through one address.
- **`rep ret` (run 2):** the `ret` form MSVC uses in the stack-cookie check was not seen as a return; it is called by
  thousands of functions.
- **Missing starts (run 2):** a function reached only by a `jmp` from another one was absorbed into it; the rule
  "a jump to code right after `int3` padding is a tail call" adds them (45,332 functions now).

## What is open

- 11 samples in 6 functions still differ (3 x87 `st(0)` results, some register results, 7 crashes of the lifted
  side). Not investigated yet.
- Most random samples (7,250 of 9,000) end in a crash of the original (random pointers); the comparison covers the
  functions that survive random input. The running game is the wider test (see [runtime-1411](runtime-1411.md)).
