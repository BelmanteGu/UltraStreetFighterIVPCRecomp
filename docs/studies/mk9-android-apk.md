# Study: Mortal Kombat 9 Android port APK

Source: user-supplied `base.apk` (`com.shadow.mkkesteam` 0.3.38-beta, Java package
`com.naruto.port`). Read-only analysis with `aapt2`, `llvm-readelf`, `strings`;
nothing executed, nothing copied into this repo.

## What it is

The same kind of port as ours: a static recomp of the 32-bit PC exe
(`libmkke.so`, 75 MB, symbols `sub_XXXXXXXX` / `__imp__sub_...`, env vars `PC32_*`,
Portuguese logs) on SDL3. It renders through its own **DXVK v1.9.2** fork
(`libdxvk_d3d9.so`, Vulkan 1.1, `dxvk_android_exts.cpp`). No Wine, Box64, gl4es,
ANGLE or Zink. Manifest: minSdk 29, `isGame`, `appCategory=game`,
`extractNativeLibs=true`, `largeHeap`, `preferMinimalPostProcessing`, the game in
its own `:game` process, and a `game_mode_config` with performance/battery modes.

## Findings

1. **DXT -> ETC2 transcode instead of RGBA8.** `d3d9p::DxtToEtc2`,
   `DxtToEtc2Rows`, `Etc2Pool::Run` (a worker pool, `PC32_ETC2_THREADS`). It decodes
   with `bcdec_bc1..bc7` and encodes with etcpak (`CompressEtc2Rgba`,
   `CompressEtc2Rgb`, `CompressEtc1RgbDither`), on `UnlockRect` ("emuladas em ETC2
   (convertidas no Unlock)"). It counts DXT1 1-bit alpha (`CountDxt1Alpha`) to pick
   RGB or RGBA, and logs slow cases ("lento: DXT->ETC2 %ux%u ... %.1f ms"). ETC2 is
   native on Adreno 6xx and has the same size as DXT1/DXT5, so it removes the 4-8x
   memory and bandwidth cost of our `dxvk_bcemu.c`.
2. **Texture size cap.** A launcher setting `max_texture` ("Até 4096: as texturas
   completas do PC") lets the user choose low, medium or high textures.
3. **Render-rate decoupling.** "O jogo segue a 60 ... a tela recebe 30/40/50 por
   segundo ... A CPU continua com os 60 passos do jogo" (`PC32_JOGO_FPS`,
   `PC32_RITMO`, `PC32_LIMITADOR`). The logic keeps 60 ticks and the GPU draws only
   some frames. The default preset changed from "720, 30 na tela" to "540, 60 na
   tela".
4. **Frame generation.** AMD FidelityFX FSR3 frame interpolation on Vulkan
   (`ffxFrameInterpolationDispatch`, optical flow, `STORM4_FG*`). It shows one
   generated frame between two drawn ones (30 -> 60). It weighs on the GPU.
5. **DXVK GPU savings** (in the d3d9 lib):
   - It skips draws that write nothing (`PC32_DESENHO_MORTO`).
   - It drops dead render passes ("passes mortas: %u achadas, %u puladas").
   - It removes a depth prepass ("prepasse de profundidade do alvo G16R16F tirado").
   - It uses `VK_EXT_load_store_op_none` (`STORM4_NO_STORE_NONE`).
   - It controls AFBC/UBWC with `VK_EXT_image_compression_control`.
   - A per-pass GPU profiler prints ms, size and formats per pass (`STORM4_GPU_PASSES`).
6. **Lighter FXAA.** A console-style FXAA ("FXAA leve (3.11 console)") replaces the
   game's. Shadow-map size is a setting (128/256/512).
7. **CPU and power.**
   - ADPF: `APerformanceHint_createSession`, `reportActualWorkDuration2`, `setThreads`.
   - Big/little core split (`PC32_NUCLEOS`) and per-thread `uclamp.min`.
   - Tunable spin waits (`PC32_GIRO_*`) and the kgsl `gpu_busy_percentage` in the HUD.
8. **Drivers.**
   - It bundles Turnip v26.3.0-R5 and Turnip Gen8 v36 (StevenMXZ/Adreno-Tools-Drivers),
     RADV-Xclipse and PanVK.
   - It loads them through libadrenotools hooks (`libhook_impl.so`, `libmain_hook.so`,
     `libgsl_alloc_hook.so`, `libfile_redirect_hook.so`; `adrenotools_open_libvulkan`,
     `adrenotools_set_turbo`).
   - Users can import any AdrenoTools `.zip` (`meta.json` + `.so`).
9. **Pipeline cache from the APK.** `assets/mkke.dxvk-cache` (1 MB) is copied on first
   run ("cache de pipelines do APK copiado").
10. **Display.**
    - `preferredDisplayModeId` / `getRefreshRate` and `STORM4_TELA_HZ` for the refresh rate.
    - Pre-rotation (`PC32_PREROTACAO`), the same idea as our Rayman patch.
    - The game's textures are not pre-converted in the APK. Only mods are bundled.

## Reuse for 60 fps on Adreno 6xx (by expected gain)

1. **DXT -> ETC2 (bcdec + etcpak, threaded, on unlock)** in place of RGBA8 in
   `dxvk_bcemu.c`. This is the biggest win on the Tab S6 Lite: memory and bandwidth
   go back to DXT levels. Check the `textureCompressionETC2` feature and the
   format's sampled-image support. Both libraries are permissive (bcdec MIT/Unlicense,
   etcpak BSD-3). A disk cache of the encoded blocks would hide the first-load cost.
2. **Turnip as an option** through the libadrenotools we already ship. Turnip
   exposes BC natively on Adreno 6xx, which skips any emulation, and is often faster
   than Qualcomm 512.x. Keep the system driver as a fallback.
3. **Per-pass GPU timing** in our DXVK. Then remove dead or redundant passes and
   use `load_store_op_none` / `DONT_CARE` on full-screen passes.
4. **ADPF + uclamp + core pinning** for steady frame times in power-saver mode.
5. **Ship a prebuilt `.dxvk-cache`** in the APK assets.
6. **Fallbacks, not the target:** a texture size cap, and render decoupling (60
   logic ticks, 30-50 drawn) or FSR3 frame generation. These keep the game at full
   speed on weak devices, but the frames shown are not real 60 fps.
