# DIVA-Launcher v16.0 — PerfCache（驱动管线二进制缓存持久化 + 后台异步编译解锁 + 原生阴影还原）

- **安装包**：`DIVA-Launcher-v16-PerfCache.apk`（31 MB，APK v2+v3 签名校验通过）
- **SHA-256**：`19539eebe130a15e15c79d4baa8111327d3c6b38553a13e1f1520c1e0331726d`

## 本次优化内容（零画质妥协）

1. **还原 100% 原生 2048×2048 阴影分辨率**
   - `gpu/shadps4/video_core/renderer_vulkan/vk_scene_resolution.cpp`：默认关闭 `2048→1024` 阴影缩放（仅保留 `BB_SCALE_SHADOWS=1` 手动开关），保持原生游戏阴影画质不变。
2. **修复 Vulkan `VkPipelineCache` 驱动二进制缓存未持久化与启动顺序 bug（大幅减少编译）**
   - `gpu/shadps4/video_core/cache_storage.h` / `cache_storage.cpp`：新增 `BlobType::VkPipelineCache`（`driver.vkcache`），复用后台 I/O 线程原子写入（`.tmp` → `rename`）。
   - `gpu/shadps4/video_core/renderer_vulkan/vk_pipeline_cache.cpp` / `.h`：
     - 将 `pipeline_cache` 的创建提前到 `WarmUp()` **之前**，并用磁盘的 `driver.vkcache` 初始化，彻底修复此前预热 146+ 条管线全传 `VK_NULL_HANDLE` 裸编的 bug。
     - 在 `WarmUp()` 完成、每新增 8 条管线（防抖 4 秒）以及 `Sync()` / 析构时自动将 Turnip 编译出的 Adreno IR3 二进制缓存异步落盘。
   - **真机实测**：144 图形 + 2 计算管线预热耗时从 **`2536 ms` 降至 `86 ms`（提速 29.5 倍）**！
3. **解锁 DIVA 的多线程后台异步管线编译（消除打歌中途遇新管线卡顿）**
   - 原引擎将 `AsyncSkippable` 阈值写死为血源的 `300 draws/frame`，而 DIVA 3D 场景约 `180–287 draws/frame`，导致异步编译在 DIVA 中从未触发。
   - 调整为 `80 draws/frame`、`PerFrameStreak = 4`，并将默认后台编译线程从 2 提升至 4（8 核骁龙），打歌遇到新管线时后台并行编译，不再同步卡顿 GPU 线程。
4. **完整保留 v11–v15 全部修复**
   - 原生阴影下 60.0 FPS 稳定运行、无 3D 黑块、HE-VAG 无爆音低延迟音频、完整存档读写与新悬浮存档 UI、曲后存档不闪退。
