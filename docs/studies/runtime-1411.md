# Runtime, first boot of the lifted game on the PC (2026-11-14)

**Question:** with the lifted code linked into a native Linux x86-64 program and our own answers to the Windows
calls, how far does Ultra Street Fighter IV get?

**Method:** `sh runtime/build.sh` links `runtime/src` with the lifted objects into `private/build/usfiv`; run it from
the repository root (`private/build/usfiv`, `USF_LOG=1` logs every Windows call). It reads the game from the Steam
folder in place.

## What the runtime is

| Piece | File | What it does |
|---|---|---|
| process | `runtime/src/process.c` | 4 GiB guest window, image at `0x00400000`, PEB, TEB + stack per thread, `CreateThread` on pthreads, command line, modules, `GetProcAddress`, TLS, last error |
| loader | `runtime/src/loader.c` | sections at their addresses, every import slot bound to a thunk |
| dispatch | `runtime/src/dispatch.c` | indirect calls (lifted table or thunk), stdcall / cdecl / call-site stack rules, calls back into game code |
| imports | `runtime/src/imports_list.h`, `hle_tables.c` | the 425 imports with their argument counts; a missing implementation is a weak NULL: logged once, pops correctly, returns 0 |
| heap | `runtime/src/heap.c` | the game heap (boundary tags, free lists) and 64 KiB pages for VirtualAlloc, all inside guest memory |
| kernel32 | `hle_k32_misc.c`, `hle_k32_sync.c`, `hle_k32_file.c` | memory, environment, locale (en-US, cp1252), time, critical sections, events, mutexes, semaphores, waits, files with case-insensitive paths, find, .ini strings |
| user32 | `runtime/src/hle_user32.c` | the window as an SDL3 window, messages, the game's window procedure |
| Steam | `runtime/src/hle_steam.c` | offline: logged on, local id, DLC folders owned, stats "received"; no network |
| objects | `runtime/src/objects.c` | COM / C++ objects for the game: vtables of thunks |
| Direct3D 9 | `runtime/src/d3d9/` | IDirect3D9, the device (119 methods), textures, surfaces, buffers, shaders, declarations, queries; resource memory in guest memory |
| Vulkan | `runtime/src/vk/vk_present.c` | Vulkan 1.1 + swap chain on the SDL window; first version presents the game's clear colour |

**Stack rules for objects.** A COM or C++ method pops its own arguments. Direct3D 9 uses the exact counts from the
SDK. For interfaces with no table (Steam), `tools/funcs/callsites.py` measures, at each of the 31,921 indirect call
sites of the game, how many bytes were pushed before the call (register saves that are popped again are not
counted), and the method pops that.

**Steam.** There is no Steam client on Android and the port plays offline. The game is still read from the user's own
Steam installation; the offline layer answers the Steam API with a logged-on local user and no network. Nothing in the
game's code is modified.

## Boot progress (verified on this PC, 2026-11-14)

Each step is what the log showed, then the fix:

| Stop | Cause | Fix |
|---|---|---|
| `switch target` in `memcpy` | a table entry that is another function's start | switch cases may be tail calls |
| "Steam must be running" | `SteamAPI_Init` returned 0 | Steam offline layer |
| `pushal` not lifted | a real function uses it | `pushal`/`popal`, `rcl`/`rcr`, SSE2 integer forms, `bts` on memory |
| "An unhandled error occurred" | `Direct3DCreate9` returned NULL | Direct3D 9 layer |
| `ebx` = 1 after the adapter checks | a register save counted as an argument: 4 bytes too many popped | exact D3D9 counts; call-site tool skips register saves |
| crash after DirectInput / COM | they returned "success" with no object | they fail cleanly for now |
| indirect call to a `case` label | a switch whose index was rebuilt after a `movzx` was taken for a byte-indexed table | the table search stops at the last write of the index |

| `switch target` in `memcpy` (CRT) | index bounded by `and eax, 3`, entry 0 unused | `and` masks are bounds; unselectable entries skipped |
| `ws2_32!#12` popped nothing | ws2_32 / oleaut32 are imported by ordinal | ordinal -> name maps; offline ws2_32, BSTRs |
| crash after `D3DXCreateTextureFromFileInMemoryEx` | D3DX returned "success" with no texture | DDS loader (DXTn, RGB(A), luminance, cubes, mips) |
| `switch target` in `memmove` (CRT) | `neg ecx; jmp [ecx*4+T]`: negative index | unbounded tables also read backwards |
| a 2 GB allocation | `_CIlog` (CRT, hand-written asm) tests the flags its callee left | lazy flags travel in CPU across calls and returns |
| "returned from a no-return call" | `SetThreadName` raises 0x406D1388 inside `__try`: `RaiseException` can return | removed from the no-return imports |

Reached so far: CRT start-up, the game's WinMain, Steam, the game's window (`SSFIVAE`, 1280x720) and its Direct3D 9
device on Vulkan, and **the main loop: 120 frames presented and 538 draw calls issued** (draws are recorded, not
rendered yet: the Vulkan side shows the clear colour).
