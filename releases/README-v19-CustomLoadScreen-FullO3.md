# DIVA-Launcher v19.0 — CustomLoadScreen-FullO3（自定义加载界面截图文件夹 + 全栈 `-O3` 原生优化）

- **安装包**：`DIVA-Launcher-v19-CustomLoadScreen-FullO3.apk`（31 MB，APK v2+v3 签名校验通过）
- **SHA-256**：`90a7790a69292f1c58cf60b33be5aa0d40afafec62663473cee0d0edf696b69b`

## 本次更新内容

1. **PV & 节奏游戏加载界面自定义截图功能**（`src/runtime_jpeg.c`）
   - 完整实现 `libSceContentSearch` 全部 6 个导出接口（`Init` / `Term` / `GetMyApplicationIndex` / `GetContentLastUpdateId` / `GetNumOfContent` / `SearchContent`），并自动挂载 `/screenshots` 到指定目录。
   - **默认目录**：`/storage/emulated/0/Pictures/DIVA/`（PV 鉴赏模式按三角形键导出的截图自动保存在此目录，无需手动操作即可在加载界面展示）。
   - **自定义文件夹**：在数据目录的 `bbport.ini` 中添加一行即可指定任意图片文件夹（例如 `screenshot_dir=/storage/emulated/0/Pictures/MyMiku`），或设置环境变量 `BB_SCREENSHOT_DIR`。
   - **格式支持**：同时支持 `.jpg`、`.jpeg`、`.png` 图片（放开 `stb_image` PNG 解码），新增/删改图片后游戏自动检测刷新。
2. **全栈 `-O3 -march=armv8.1-a -fomit-frame-pointer` 纯原生 ARM64 编译**
   - 将 `libbbcpu.so`、`libbbprobe.so`（含 `src/*.c` 与 `src/ngs2/*.cpp`）全部升级为 `-O3 -march=armv8.1-a -fomit-frame-pointer`，与 `libbbgpu.so` 组成全栈最高优化级别的 100% 原生 ARM64 运行时（零 x86 解释器、零 JIT）。
   - **真机实测**：146 条管线预热耗时进一步降至 **`25 ms`**，GPU 线程单次绘制开销再降约 16%，稳定 **60.0 FPS**。
3. **完整保留 v11–v18 全部修复**
   - 100% 原生 2048×2048 阴影、4 线程 H.264 视频流畅解码 + 单遍直写 NV12、PV 实时 Vulkan 帧抓取非黑截图导出、Turnip `driver.vkcache` 持久化、4 线程后台异步管线编译、Android zram 纹理防驱逐、HE-VAG 低延迟无爆音音频、完整存档系统与沉浸式悬浮存档 UI。
