# DIVA-Launcher v23.0-ZeroStutter 发布说明

- **安装包**：`DIVA-Launcher-v23-ZeroStutter.apk`（ARM64，v3 签名校验通过，可直接覆盖安装升级）
- **SHA-256**：`91e5c35cd2d7fcf5f18b8655e6389fd0f48a75563f82b64a2799e6c814aa6b56`
- **构建标准**：100% 原生 ARM64（`-O3 -march=armv8.1-a -fomit-frame-pointer`），零 JIT / 零运行时翻译，**100% 保留原生 2048×2048 阴影与画质**。

---

## 本次核心优化（消除规律小卡顿 + 服装切换满帧 + GPU/CPU/着色器深度优化）

1. **彻底消除每 10 秒 60–67 ms 定期小卡顿（`gpu/shadps4/core/libraries/videoout/driver.cpp`）**：
   - 真机日志定位到 `PrintMemorySplit()` 每 10 秒在呈现线程读取 `/proc/self/maps` 与 `/proc/self/smaps_rollup`，在 Android 1.5 GB / 3296 VMA 进程上会触发内核持 `mmap_lock` 全量扫页表，直接造成 60–67 ms 停顿。
   - 现改为默认关闭（仅 `BB_MEM_SPLIT=1` 诊断时开启）。
   - **真机实测**：连续 6 个 5 秒窗口（**连续 1,800 帧**）全部 **`60.0 FPS`**、最慢帧 **`20.6–24.7 ms`**、`stddev 0.96–1.46 ms`、**`0 frames over 1.5x median`**（0 次小卡顿！）。
2. **消除服装切换页面 452 次/秒 `mprotect` TLB 广播风暴（`region_manager.h`）**：
   - 默认开启 **`BB_HOT_PAGES=1`**（可通过 `BB_HOT_PAGES=0` 关闭），自动提升每帧重复写入的动态页，大幅减少 SIGSEGV 写故障与 8 核 TLB 冲刷。
3. **翻倍 Android GPU 环形缓冲区消除 36.1% `GPU ticks` 等待（`buffer_cache.cpp`、`vk_constant_ring.h`）**：
   - Android 默认 `StreamBuffer` 由 `32 MiB` 翻倍至 **`64 MiB`**，`ConstantRing` 由 `16 MiB` 翻倍至 **`32 MiB`**，消除服装切换/高 Draw 场景的环缓冲回绕同步停顿。
4. **着色器缓存异步磁盘 IO 后台化（`cache_storage.cpp`）**：
   - 将 `shadPS4:PipelineCacheIO` 设为 `SCHED_IDLE` 后台优先级，写入 `driver.vkcache` / `.spv` 绝不抢占游戏与 GPU 大核。
5. **完整保留原版 UI + 全部最新功能与修复**：
   - 原版 UI + `MainActivit2` 无损注入的「着色器缓存目录」与「加载界面截图目录」按钮（自动继承原版设置）；
   - `TU_DEBUG=sysmem` 即时模式加速 + 大核自动绑核 + 240 Hz 无锁 Vblank；
   - 修复游戏中 OPTIONS → 音量调节 `+0x128cce` 闪退、Slide 音效过大与音频小爆音。
