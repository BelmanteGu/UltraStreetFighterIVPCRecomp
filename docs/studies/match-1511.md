# A full match, natively (2026-11-15)

**Question:** does a whole Arcade match run natively from the title screen to Game Over, with the fighters, the stage,
the rounds and the result screens, without a stop and at the right speed?

## How it was run

`tools/play_test.sh` runs `private/build/usfiv` with a scripted pad (`USF_INPUT`): Start on the title, then A every
150 frames. That walks title -> save dialogs -> main menu -> Arcade -> character select (the cursor's first fighter,
Juri) -> arcade map -> loading -> the fight. Player 1 does nothing during the fight except press A; the CPU plays.
The renderer writes the back buffer every 300 frames (`USF_SHOT`), and `tools/contact_sheet.py` puts them on one page.

```sh
sh tools/full_pipeline.sh            # discovery, lift, build
sh tools/play_test.sh 260 2600 300   # 260 s, shots from frame 2600 every 300 frames
```

## Results (verified on this PC, Intel UHD Graphics, Vulkan 1.1)

![first match, contact sheet](../media/m8-first-match-sheet.jpg)

| Frame | What is on screen |
|---|---|
| 2900-3500 | character select (Juri, the cursor's first fighter), the arcade map: first stage, Africa, Solar Eclipse |
| 4100-6200 | Juri vs Ibuki on Solar Eclipse: intro, HUD, timer, meters, animals, water; round 1 ends in K.O. (6200) |
| 6800-8900 | round 2, the day version of the stage, to the second K.O. |
| 9200-10400 | Result with the winner's quote, Continue? countdown, Game Over |
| 10700-11600 | back to the main menu ("You unlocked a new taunt"), Arcade again, character select, Ultra Combo select |
| 12200-14300 | VS screen Juri vs Zangief, both intros, and the second fight on another stage |

![Juri vs Ibuki](../media/m8-fight-05300.jpg)

![K.O.](../media/m8-fight-06200.jpg)

![Result](../media/m8-fight-09200.jpg)

![Game Over](../media/m8-fight-10400.jpg)

![VS screen, second run](../media/m8-fight-12200.jpg)

![Juri vs Zangief](../media/m8-fight-13100.jpg)

- **Speed:** 60.0 fps in the fight (the renderer's log), 276-300 draws per frame, ~19 MB of the per-frame upload ring.
  A few 52-58 fps seconds happen during loads.
- **No stop:** the run went 260 s (about 15,600 frames) without an unhandled instruction or a fault.

## What had to be fixed: function discovery

The match first stopped on functions the discovery had missed or cut, found as `usf_unknown` stops at run time. The
cause each time was a false function start in data or padding that "won" an overlap against the real one. Fixes in
`tools/funcs/discover.py` and `jumptables.py`:

- **Strength of a start.** Each candidate gets a strength from where it came from (entry, export, call, vtable, extra,
  thunk = 3; gap fill and code reference = 2; plain pointer = 1), +1 for a classic prologue, +2 when it sits on a real
  boundary (after padding or right after `ret`). When two candidates overlap, the weaker one is rejected; on a tie,
  the one from the weaker origin.
- **Orphan calls are weak.** A `call` target found only from code that was itself rejected counts as weak.
- **Vtable seeds** must be instruction-aligned or unclaimed (ASCII text in `.rdata` read as pointers made fake starts).
- **MSVC multi-byte nops** count as padding; the alignment bytes before a 4-aligned switch table are marked as padding.
- **`jmp [abs]` thunk runs** are seeds; the final passes clear the rejections and repeat until nothing changes.
- **Switch tables:** a byte index table must be inside the image and its index register not rewritten after the
  `movzx`; tables bounded by an `and` mask; unbounded tables also read backwards (`neg ecx` in `memmove`).

`tools/funcs/audit.py` counts where a function is still likely missing (clean unclaimed code right after padding, and
vtable targets in unclaimed code). It went from **286 candidates to 4**; the list now has **44,564 functions** (fewer
than the first 44,793, because false starts are gone).

## Runtime

- `WritePrivateProfileStringA` (the game writes its options ini).

## Open

- The save is not created ("Any progress you make will not be saved"); to check next.
- WMV movies are skipped; audio is not verified by ear; C++ exceptions (`RaiseException`) return instead of unwinding.
- cryptopp's FIPS self-test MAC does not match yet.
- Checked at 1280x720 on one GPU (Intel UHD); every stage still to be checked (stage sweep).
