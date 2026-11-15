# Android: the game on the Galaxy S23, and where its frame time goes (2026-11-15)

**Question:** does the same recompiled game run on a phone (Galaxy S23, Snapdragon 8 Gen 2, Adreno 740, Vulkan 1.3),
and what keeps it from 60 fps?

![a fight on the S23, touch pad](../media/m12-android-fight.jpg)

![the main menu on the S23: button hints named LP / MK / HP](../media/m12-android-menu.jpg)

## What had to change for the phone

| Problem on the Adreno 740 | Fix |
|---|---|
| The NDK's shaderc rejected `const vec4 c = uintBitsToFloat(...)` | the `def` constants are set at the start of `main()` |
| A pixel shader reading a varying the vertex shader does not write fails pipeline creation | every vertex shader writes zero to the varyings it has none for |
| No SCALED vertex formats (UBYTE4, SHORT2/4, UDEC3) | read as UNORM/SNORM and multiplied back in the vertex shader (`K.vin[location]`) |
| No BC (DXT) textures | DXT decoded to RGBA8 on upload (`vk_bcdec.c`) |
| Surface in portrait with a 90° transform | identity transform, the compositor rotates |
| D3D9 render-state defaults never set (stencil write mask...) | set at device creation: Scaleform's masks are drawn (also on the PC) |
| Pad hints "Button 3 / 2 / 6" | the game's `.m4s` strings renamed in memory on load: LP / MK / HP… |
| Keyboard, DirectInput pad and XInput all fed by the same keys: one touch moved two players | player 1 is the DirectInput pad only |

## Where the frame time goes (S23, the attract fight, ~475 draws per frame)

Measured with `simpleperf` (device's, `--app`, debuggable build) and the runtime's own fps line (`cpu ms/f`, `gpu
wait ms/f`, worst frame). **The GPU is never waited for** (0.0 ms per frame): the phone is CPU-bound. The game runs three
threads one after the other in a frame (each waits for the previous with `Sleep(0)` loops):

| Thread | Share of the samples | What is in it |
|---|---|---|
| Render (D3D9 → Vulkan, ours) | 40% | `r_draw`; 90% of it was converting vertices on the CPU (SCALED formats) |
| Game logic | 29% | the recompiled game; `usf_icall` (indirect calls) 5.6% |
| Game worker | 21% | the recompiled game: 4 functions (`0x7485D0`, `0x768B00`, `0x749280`, `0x7492E0`) take 67% |

Fixes so far: vertices no longer converted on the CPU, `getenv` no longer called per draw (it scans the whole
environment), a per-thread cache in front of the indirect-call lookup. Result: 22-27 fps → **35-40 fps** in the
attract fight. Still to do: the vertex and constant copies (~39 MB per frame through the upload ring: static vertex
buffers should live on the GPU), and the worker thread's hot functions.

## The integrated GPU of the PC (Intel UHD, ADL-S GT0.5)

| Resolution | fps in the fight | GPU wait |
|---|---|---|
| 1280x720 | 60 | 0.0 ms/f |
| 1920x1080 | 60 | 0.1 ms/f |

![Intel UHD, 720p](../media/m12-pc-intel-720.jpg)

On this CPU the frames fit in 16.7 ms; the resolution does not change anything (the GPU has room). The game paces
itself (its own limiter spins on `QueryPerformanceCounter` + `Sleep(0)`), so the CPU time reported there includes that
wait.

## Resolutions on the phone

The game's own **RESOLUTION** option lists, besides the PC modes, the screen's shape at 540, 720, 900 and 1080 lines
(a 19.5:9 phone: 1168x540, 1560x720, 1952x900, 2340x1080); 720 lines is the default and a choice made in the menu is
kept.

## Open

- 60 fps on the phone: the copies above, then the worker thread.
- The game's menus are driven with the touch pad (or a USB/Bluetooth controller); tapping menu items is not supported.
