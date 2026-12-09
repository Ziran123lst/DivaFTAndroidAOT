# DIVA-Launcher v20.0-PerfAudio 发布说明

- **安装包**：`DIVA-Launcher-v20-PerfAudio.apk`（ARM64，v2+v3 签名校验通过，可直接覆盖安装升级）
- **SHA-256**：`e28ee1e4e13682d2aaddf47812664e8cac0cf26283429f810cf2b863819d2dd7`
- **构建标准**：100% 原生 ARM64（`-O3 -march=armv8.1-a -fomit-frame-pointer`），零 JIT / 零运行时翻译，**100% 保留原生 2048×2048 阴影与画质**。

---

## 本次核心优化与修复

### 1. 3D 性能大幅提升 & 彻底消除突然掉帧
1. **GPU 关键线程自动绑定大核/超大核 + 优先级提升（`gpu/shim/bbport_threads.h`、`liverpool.cpp`、`vk_draw_pipe.h`）**：
   - 自动读取 Android `cpufreq/cpuinfo_max_freq`，将 `shadPS4:GpuCommandProcessor`（`nice -8`）与 `bb:DrawRec`（`nice -6`）锁定在所有大核与超大核上，剔除小核调度，并在 Android 切换 cpuset 时自动保活。
   - 真机实测：单帧抢占次数由 **13 次（83.7 ms 停顿）** 降至 **0 次**。
2. **默认关闭 DIVA 无需的 GPU Readbacks（`gpu/shim/core/emulator_settings.h`）**：
   - `Relaxed` GPU Readbacks 仅用于 Bloodborne FaceGen，对 DIVA FT 会导致高达 `31.4%` 的 `GPU ticks` 同步等待。为 DIVA 默认关闭后，`GPU ticks` 阻塞骤降至 **`0.2%`**，画质零损失。
3. **自动升级 APK 的 60 Hz Vblank 为 240 Hz 无锁 Vblank（`gpu/shim/core/emulator_settings.h`）**：
   - 旧版启动器传入 `BB_VBLANK_HZ=60` 会导致任何 `16.8 ms` 轻微超时帧直接掉至 30 FPS。现对 DIVA 自动升级为 **240 Hz 无锁呈现**（游戏自身 60 FPS 逻辑仍平滑锁定 60.0 FPS），消除半帧骤降。
4. **优化移动端 DrawPrep 工作线程数（`vk_draw_prep.cpp`）**：
   - 8 核手机上将默认后台 DrawPrep 线程从 6 个精简为 3 个，大幅降低大核 L2/L3 缓存争用，管线预准备命中率从 **26% 提升至 69%–94.5%**。

#### 真机 1080p 原生画质实测对比（*Weekender Girl* 3D PV，100% 原生 2048×2048 阴影）

| 指标 | v19.0（优化前） | v20.0（优化后） |
|---|---|---|
| **1080p 原生帧率** | 56.3 – 57.1 FPS（APK 60Hz Vblank 下易掉至 30 FPS） | **59.4 – 60.0 FPS** |
| **帧时间中位数 / p99** | `17.69 ms` / `28.59 ms` | **`16.66 ms` / `19.38–20.83 ms`** |
| **GPU ticks 阻塞占比** | `27.1% – 31.4%` | **`0.2%`** |
| **卡顿帧抢占次数** | 13 次（83.7 ms 掉帧） | **0 次** |
| **DrawPrep 命中率** | 26%（6 线程） | **69% – 94.5%**（3 线程） |

---

### 2. 修复 Slide 音效过大 & 消除音乐播放偶发小爆音
1. **修复 `MasteringVoice::Mix` 混音矩阵被丢弃的问题（`src/ngs2/ngs2_mastering.cpp`）**：
   - 当单声道/立体声 SFX（如 Slide 音效）下发 `1×2` 或 `2×2` 衰减/声像矩阵，而 Mastering 通道数不同时，旧代码会直接丢弃矩阵并以 100% 满增益混入。现按矩阵实际输出通道数准确应用衰减矩阵。
2. **单声道音效 -3 dB 等功率混音**：
   - 单声道音效混入双声道时使用 `0.7071`（-3 dB）等功率系数，避免比立体声 BGM 响 +3 dB。
3. **64-sample 增益平滑斜坡 & `-1.4 dBFS` 软削波限幅器（`src/ngs2/ngs2_mastering.cpp`、`src/ngs2/ngs2_impl.cpp`、`src/runtime_audio.c`）**：
   - 消除音量突变引起的爆音，并在 BGM + SFX 叠加峰值超过 `-1.4 dBFS` 时平滑压缩，杜绝硬削波杂音。
4. **Android Audio FIFO 缓冲扩容至 8 KiB（`src/runtime_audio.c`）**：
   - 将管道上限由 `4096 B`（~21 ms）提升至 `8192 B`（~42 ms），`sink_put` 保留上限提升至 `4× period`，充分吸收帧抖动且保持极低节奏游戏延迟，消除欠载丢帧导致的偶发小爆音。
