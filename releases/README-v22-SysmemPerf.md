# DIVA-Launcher v22.0-SysmemPerf 发布说明

- **安装包**：`DIVA-Launcher-v22-SysmemPerf.apk`（ARM64，v2+v3 签名校验通过，可直接覆盖安装升级）
- **SHA-256**：`d9abd1531568d798428340ddbfab0a2fc60f3225cfd1d3f1cd65df57db45c533`
- **构建标准**：100% 原生 ARM64（`-O3 -march=armv8.1-a -fomit-frame-pointer`），零 JIT / 零运行时翻译，**100% 保留原生 2048×2048 阴影与画质**。

---

## 本次核心变更

1. **复原原版启动器 UI（完整保留全部有效分辨率与升采样设置）**：
   - 基于 v20 原版 `classes.dex` 打包，完整保留原版 `PerfOption`（540p / 720p / 1080p 与 GSR2 / FSR3 升采样切换均 100% 生效）。
2. **Adreno Turnip 即时模式直写优化（`TU_DEBUG=sysmem`，`gpu/shim/vk_driver_loader.cpp`）**：
   - 经真机实测对比，DIVA FT 每帧提交 ~20 个 `LOAD+STORE` 渲染通道，在 Adreno TBDR 上强制 `gmem` 瓦片渲染会导致 1080p 帧率骤降至 `40.3 FPS`；而切换为 **`TU_DEBUG=sysmem`**（跳过 GMEM 分箱与反复回写，直写 UBWC 压缩内存）后，在 **1080p 原生 + 100% 原生 2048×2048 阴影**下 *Weekender Girl* 3D PV 提升至全程 **`59.8–60.0 FPS`**（最重场景由 `58.1 FPS / p99 28.36 ms / 空闲 9.2%` 提升至 **`59.9 FPS / p99 22.92 ms / 空闲 14.5%`**），且画质完全一致。
   - 用户仍可通过环境变量 `TU_DEBUG` 随时覆盖。
3. **保留外置着色器缓存读取支持（`gpu/shadps4/video_core/cache_storage.cpp`）**：
   - 支持通过 `BB_SHADER_CACHE_DIR` 或在数据目录 `bbport.ini` 中添加 `shader_cache_dir=/storage/emulated/0/...` 加载外置着色器缓存目录或 `.zip` 归档（配合 `driver.vkcache` 实测 146 管线 `16 ms` 预热）。
4. **完整继承 v20 全部优化与修复**：
   - 大核/超大核自动绑核（`GpuComm nice -8`、`DrawRec nice -6`，0 抢占）、关闭 DIVA 无需的 GPU Readbacks（`GPU ticks 31.4% → 0.2%`）、240 Hz 无锁 Vblank、DrawPrep 3 线程；
   - 修复 Slide 音效过大、64-sample 增益平滑、`-1.4 dBFS` 软削波限幅与 8 KiB Audio FIFO 消除音乐小爆音。
