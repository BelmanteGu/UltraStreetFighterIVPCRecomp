# First read of the Steam install (2026-11-14)

**Question:** what is in the Windows build, what does it need from the system, and is there anything that changes the
plan (a copy-protection wrapper, no fixed layout, x87-heavy math, an unusual loader)?

**Method:** two read-only tools, on the install in place (nothing copied, nothing written into it):

```
.venv/bin/python -I tools/pe_info.py --game "$HOME/.local/share/Steam/steamapps/common/Super Street Fighter IV - Arcade Edition" [--dlls]
.venv/bin/python -I tools/x86_census.py ".../SSFIV.exe"
```

Machine: Linux x86-64 (CachyOS), 12 threads, 15 GB RAM. Steam folder name is still "Super Street Fighter IV - Arcade
Edition"; the `patch_ae2_tu1` ... `patch_ae2_tu3` folders are the Ultra updates. 16 GB on disk.

## Findings (all verified on this install, 2026-11-14)

![pe_info output](../media/m1-pe-info.jpg)

**The executable.** `SSFIV.exe`, 7.0 MB, PE32 i386, MSVC 2010 (linker 10.0), built 2015-04-21.

| Section | Address | Size | |
|---|---|---|---|
| `.text` | `0x00401000` | 5.4 MB | code |
| `.rdata` | `0x00931000` | 1.2 MB | constants, vtables, import names |
| `.data` | `0x00a4f000` | 3.4 MB in memory, 0.2 MB in the file | globals (mostly zero-filled) |
| `.rsrc` | `0x00d8a000` | 0.2 MB | dialogs, icon |

- **Image base `0x00400000`, relocations stripped**: it can only be loaded at that address. Every address in code and
  data is absolute; the runtime must put the sections exactly there.
- **No copy-protection wrapper section** (no `.bind` from the Steam DRM wrapper, nor the other known names). The code
  is plain, readable machine code. (This reads the section table only.)
- **No symbols.** The debug directory points at `SSFIV.pdb` from the build machine; the PDB is not shipped.
- **But 154 exports with C++ names**: the executable exports Scaleform GFx classes (`GBufferedFile`, `GImage`,
  `GMutex`, `GEvent`...). These are free function names for M2/M3.
- **The C runtime is linked in** (no `MSVCR*.dll` import; Dinkumware C++ library strings present).

**Embedded libraries** (found by their copyright strings): Lua 5.1.1, zlib 1.2.3, libjpeg (IJG), Scaleform GFx, CRI
Middleware (ADX). Scaleform and CRI are also in the Xbox 360 build, where the existing port already handles them.

**What it imports: 425 functions from 21 DLLs.**

| DLL | Functions | Our answer (plan) |
|---|---|---|
| KERNEL32 | 153 | runtime (files, threads, sync, time, memory) |
| cryptopp | 129 | Crypto++ C++ classes, used by the online code: stub first, recompile or rebuild later |
| USER32 | 53 | window and messages through SDL3 |
| WS2_32 | 18 | sockets: online, later |
| steam_api | 17 | stubs (offline) |
| curllib | 9 | HTTP for online: stub |
| ole32, OLEAUT32, dbghelp, VERSION, IMM32, SHELL32, GDI32 | 27 | small stubs |
| d3d9 (`Direct3DCreate9`), d3dx9_43 (5) | 6 | the D3D9 layer on Vulkan; `D3DXAssembleShader` means some shaders are assembled from text at run time |
| DSOUND (ordinal 12, `DirectSoundCreate8`), WINMM (5) | 6 | SDL3 audio, timers |
| DINPUT8, XINPUT1_3 / 9_1_0 | 5 | SDL3 input |
| WMVCore (delay-load, 2) | 2 | video writer (replay export?): stub |

The DLLs shipped next to the executable (`cryptopp`, `curllib`, OpenSSL `libeay32`/`ssleay32`, `libsasl`, `openldap`)
are all 32-bit x86 with relocations; they serve only the online and crypto paths.

**The code: instruction census.**

![x86_census output](../media/m1-x86-census.jpg)

| Measure | Value | What it means |
|---|---|---|
| instructions (linear sweep) | 1,979,800 | ~2 M instructions to lift |
| direct call targets | 14,397 | lower bound of the function count (virtual-only functions come on top) |
| indirect calls | 31,917 | C++ virtual calls: needs a guest-address -> lifted-function table |
| indirect jumps | 1,552, of which 652 `jmp [reg*4+table]` | switch tables to decode in M2 |
| SSE instructions | 71,308 | scalar float math (`movss` 22.7 k, `mulss` 7.7 k, `addss` 4.2 k): maps 1:1 to arm64 FP |
| x87 instructions | 44,302 | mostly `fld`/`fstp` (26 k): float return values in `st(0)` and int<->float conversion; `fldcw` 892 (rounding mode changes) |
| MMX | 6 | negligible |
| undecodable bytes in `.text` | 530 | data between functions (padding, jump tables) |

## Conclusion

Nothing blocks the plan. The fixed base with no relocations decides the memory layout (guest memory in the low 4 GB).
The float math is mainly SSE, which translates exactly; the x87 that is left is mostly a calling-convention pattern and
can be lifted as 64-bit doubles where results allow, with exact 80-bit handling where they do not (measured in M4).
The next questions are the full function list and the switch tables (M2), and naming functions with the Xbox 360
build (M3).
