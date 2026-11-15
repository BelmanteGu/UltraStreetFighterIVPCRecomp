# Renderer: Direct3D 9 on Vulkan 1.1, and the game's first frames (2026-11-15)

**Question:** can the game's own Direct3D 9 calls, shaders and resources be drawn natively with Vulkan 1.1 (the level
every phone GPU has), without emulating a GPU?

## What was built

| Piece | File | What it does |
|---|---|---|
| shader translator | `runtime/src/vk/sm3.c` | D3D9 shader bytecode (vs/ps 2.0 and 3.0) to GLSL 450: swizzles, masks, modifiers, matrix ops, texld variants, flow control (if/rep/loop/call), the half-pixel offset, alpha test and sRGB write in the pixel shader |
| core | `runtime/src/vk/vk_core.c` | device with only the optional features the GPU has, memory blocks, per-frame command buffer / descriptor pool / 96 MB upload ring, mid-frame flush, Present (blit of the back buffer), renderer screenshots (`USF_SHOT`) |
| resources | `runtime/src/vk/vk_res.c` | D3D9 formats to Vulkan formats with component swizzles (no CPU conversion except 24-bit RGB), textures / cubes / volumes uploaded from the guest memory written through Lock, render targets and depth surfaces, samplers |
| draws | `runtime/src/vk/vk_draw.c`, `vk_pipeline.inc` | shaders compiled once (libshaderc), render passes and framebuffers per target set, pipelines keyed by the baked D3D9 state, vertices / indices / constants copied to the ring per draw, flipped viewport, clears |

All 621 shaders the game created in a run translate and pass `glslangValidator` for Vulkan 1.1
(`tools/sm3_test.c`, shaders dumped with `USF_SHADER_DUMP`).

## Also needed on the way (runtime)

- **cryptopp.dll lifted too.** The game builds Crypto++ objects (HexDecoder, StringSource, an RSA verifier) to check
  a signature. Instead of faking the result, the DLL shipped with the game is recompiled with the same tools
  (`--exe cryptopp.dll`: 7,510 functions, all lifted) and loaded at its own base; the game's 129 imports from it are
  bound to its lifted exports, and its `DllMain` runs first. The check now runs for real on the user's files.
  Crypto++ asks for the C runtime's `operator new` / `delete` by name; MMX and `pmuludq` were added to the lifter.
- **Per-instruction stops.** An instruction the lifter does not handle now stops only where it is, not the whole
  function: Crypto++ keeps AES-NI and plain paths in one function and picks one by CPUID.
- **DirectShow** (`hle_dshow.c`): the opening movies are WMV played through a filter graph; until WMV decoding exists,
  the graph reports each movie finished.
- **XInput** (`hle_xinput.c`): SDL3 gamepads, and the keyboard as player 1's pad.
- `movmskpd`, `rep ret`, flags across calls in the CRT's assembly, and functions found at run time
  (`private/analysis/extra_starts.txt` is written by the runtime and read by the function discovery).

## Results (verified on this PC, 2026-11-15, Intel UHD Graphics, Vulkan)

![attract demo](../media/m6-attract-demo.jpg)

![attract demo, focus effect](../media/m6-attract-demo-2.jpg)

The game boots, shows the Capcom logo, skips the opening movie, and runs its attract demo: a 3D stage with lighting,
two animated fighters, effects and the ULTRA logo, **at 60 fps with about 250-350 draws per frame**. Every pixel is
drawn by the game's own shaders, translated by `sm3.c`.

## Open

- The NVIDIA GPU is not offered by the Vulkan loader in this session; everything ran on the Intel iGPU.
- Fixed-function draws (no shaders) are skipped and counted; none have shown up yet.
- Movies, audio and the menus after the attract demo are next; images are never freed yet.
