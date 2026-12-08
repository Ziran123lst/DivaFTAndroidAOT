# DIVA-Launcher v14-AudioFix —— 720p 满 60 FPS + 3D 修复 + PS4 HE-VAG 无爆音低延迟音频正式版

本版本基于 `v10-Diag` 完成了从 **3D 渲染管线、720p 满 60 FPS 异步帧率解锁** 到 **完整 PS4 `libSceNgs2` HE-VAG 音效解码与 ~21 ms 超低延迟音频管线** 的全链路修复。

---

## 核心修复与优化清单（v11 ～ v14 汇总）

### 1. 720p 3D PV 稳定满 60.0 FPS（`v13`）
- **解开异步 EOP 标签第 ~360 帧死锁**（`video_out.cpp` / `driver.cpp` / `equeue.cpp`）：
  将 `port->flips_in_flight[buf_id]` 的递增从 `sceVideoOutSubmitEopFlip` 提交时刻移至 `VideoOutDriver::SubmitFlip`（`GfxFlip` 中断入队时刻），并补齐 `EqueueInternal::WaitForEvents` 轮询路径（`*timo == 0`）的互斥锁，彻底解开 `HonestLabels() == false` 下 `GpuComm` 在 `WaitVoLabel` 的死锁，解锁完整 CPU/GPU 异步并行。
- **消除 40.4% `VkRecorder` 延迟录制同步停顿**（`vk_scheduler.cpp` / `vk_breadcrumbs.cpp`）：
  DIVA 每帧约 29 次异步 EOP 提交，后台 `VkRecorder` 线程会导致提交末尾卡在 `WaitDeferredSignals`。默认切换为主线程直录，并关闭 Turnip 上逐 Draw 的 `VK_AMD_buffer_marker` 面包屑写入。
- **240 Hz 内部翻转时钟 + 60.0 FPS Catch-Up 限帧**（`driver.cpp` / `vk_presenter.cpp`）：
  避免偶发 17 ms 帧跌落 60 -> 30 Hz V-Sync 断崖，*Weekender Girl* 720p（`1280×720`）3D PV 实测稳定 **59.9–60.0 FPS（`median 16.66 ms`）**。

### 2. 3D 渲染黑块消除与阴影/动态分辨率缩放（`v12`）
- **修复 HTILE 元数据误拦截导致 3D 模型黑块**（`vk_rasterizer.cpp`）：
  `fast_clear_cs`（`pgm_hash == 0x900ef98d`）新增 `!texture_cache.IsMeta(dst_addr)` 保护，仅对单层非 MSAA 2D 颜色目标走 `vkCmdClearColorImage`，确保深度缓冲 HTILE 元数据正常进入 `IsComputeMetaClear -> ClearMeta`。
- **1088 对齐目标与 2048×2048 阴影缩放**（`vk_scene_resolution.cpp` / `vk_temporal_upscaler.cpp` / `vk_object_motion.cpp`）：
  支持 `1920×1088` / `960×544` 目标参与 `SceneTargets` 缩放，将 `2048×2048` 阴影与 VSM 模糊缩放到 `1024×1024`（`<=640p` 下 `512×512`），修复 `BB_UPSCALER=none` 时 `preset` 不生效的问题，并默认关闭无用的 `ObjectMotion` MRT。

### 3. `libSceNgs2` 真实音频恢复、`.farc` 爆音消除与超低延迟（`v11` + `v14`）
- **移植 `libSceNgs2` 并实现索尼 PS4 128 滤波器 4-tap 浮点 HE-VAG 解码**（`src/ngs2/*`、`src/ngs2_bridge.cpp`）：
  - 替换原 45 行静音桩，恢复完整 Sampler + Mastering 混音引擎。
  - `.farc` 音效（`button.farc` / `se.farc` 等）使用 `wf=0x1c` 索尼 PS4 HE-VAG（0..127 号 4-tap IIR 滤波器），现已完整实现 `kHevagCoefs[128][4]` 浮点预测解码。
  - 精确识别 VAG 硬件结束标志（`flag=0x01/0x05` 与 `00 07 77...` 哨兵帧）与内嵌循环标志（`0x04/0x06 -> 0x03` + `SamplerExitLoop`），修复因游戏传入 `dataSize = 7x`、`numSamples = 2x` 导致越界把后方 C++ 堆内存解码为满幅白噪声爆音的问题。
- **端到端音频延迟从 ~500 ms 降至 ~21–32 ms**（`src/runtime_audio.c`、`AudioBridge.java`）：
  - 移除 `runtime_audio.c` 启动时无节流向 64 KiB 管道预塞满静音（固定积压 ~341 ms）的死循环线程，改为 `sceAudioOutOutput(s)` 事件驱动直推混音 + `O_NONBLOCK` / `F_SETPIPE_SZ=4096` 有界实时管道。
  - 更新 `AudioBridge` 启用 `AudioTrack.PERFORMANCE_MODE_LOW_LATENCY`、`THREAD_PRIORITY_URGENT_AUDIO`、2048 字节帧对齐读取与 `21.3 ms` 低延迟缓冲。实测 84 秒全流程 0 削波、0 爆音，FIFO 平均残余积压仅 `6.2 B`（`0.03 ms`）。

---

- **APK**：`DIVA-Launcher-v14-AudioFix.apk`
- **SHA-256**：`59ea5e213c24a86bacdeb79629406945c1a2113b0f9f7b2d53538803c6a2e4c4`
