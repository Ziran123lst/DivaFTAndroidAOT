# DIVA-Launcher v18.0 — NativeO3-ShotFix（PV 真实画面截图修复 + `-O3` 全量原生优化 + 纹理防驱逐）

- **安装包**：`DIVA-Launcher-v18-NativeO3-ShotFix.apk`（31 MB，APK v2+v3 签名校验通过）
- **SHA-256**：`27d26f7a7745059a66f7ae676f67e5666c141e6cadd74e7beab49a8d52bb4ba1`

## 本次更新内容

1. **修复 PV 鉴赏模式截图导出纯黑问题**（`gpu/shadps4/video_core/renderer_vulkan/vk_temporal_upscaler.cpp` + `src/runtime_jpeg.c`）
   - 在 `libbbgpu.so` 中导出零开销按需帧抓取接口 `bbgpu_capture_frame_rgba`：仅当截图请求触发时，在当前帧呈现命令缓冲内将 Vulkan GPU 显存中的真实 1920×1080 画面同步拷贝到主机内存。
   - `sceJpegEncEncode` 自动检测 `param->image` 是否全黑（未回读显存），若全黑则直接抓取当前真实 Vulkan 呈现帧编码为 92 画质 JPEG，并导出至 `/storage/emulated/0/Pictures/DIVA/DIVA_YYYYMMDD_HHMMSS_NNN.jpg`。
2. **全量 `-O3 -march=armv8.1-a -fomit-frame-pointer` 原生重编 `libbbgpu.so` & 消除纹理驱逐抖动**
   - 整个 Vulkan 渲染后端（`vk_rasterizer`、`vk_scheduler`、`vk_draw_prep`、`vk_pipeline_cache`、`texture_cache`、`buffer_cache`、`liverpool`、`avplayer_source`）全部从 `-O2 -g` 升级至 `-O3 -march=armv8.1-a -fomit-frame-pointer` 原生 ARM64 编译。
   - 修复 `gpu/shim/bbport_gc_budget.cpp` 在 Android 常态 zram 66% 占用下误判内存紧缺导致纹理缓存每 5 秒驱逐重传 39 张贴图的问题。
3. **100% 全程原生执行确认（零运行时翻译）**
   - `libbbaot.so`（57,134 个静态 AOT ARM64 原生单元，零 x86 解释器、零 JIT）+ `libbbcpu.so`（纯 ARM64 分发）+ `libbbgpu.so` / `libbbprobe.so`（`-O3 -march=armv8.1-a` 原生编译）+ Turnip Adreno IR3 `driver.vkcache` 二进制缓存。
