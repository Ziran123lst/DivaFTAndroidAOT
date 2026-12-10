# 初音未来 Project DIVA Future Tone DX — Android 原生移植（DIVA/FTDX AOT）

<div align="center">

**将 PS4《初音未来 Project DIVA Future Tone DX》(CUSA08053) 原生 AOT 移植至 Android（ARM64）**

[![Android](https://img.shields.io/badge/Android-9%2B-3ddc84?logo=android&logoColor=white)](https://www.android.com/)
[![Arch](https://img.shields.io/badge/Arch-ARM64-8b1e1e)](https://en.wikipedia.org/wiki/AArch64)
[![Release](https://img.shields.io/badge/Release-v23.0--ZeroStutter-0969da)](https://github.com/Ziran123lst/DivaFTAndroidAOT/releases)
[![License](https://img.shields.io/badge/license-GPL--2.0--or--later-blue)](LICENSE)

</div>

> **这是什么**：本项目是**原生 AOT 移植，而非传统模拟器**。游戏主体 x86-64 代码经静态重编译为 ARM64 原生指令（`libbbaot.so`），GPU 命令与 GCN 着色器由 shadPS4 Vulkan 后端直接翻译执行，音频由原生移植的 `libSceNgs2` DSP + 128-filter HE-VAG 解码器输出。**需要用户自备正版游戏文件**。
>
> **当前实测状态（v22.0，骁龙 / Adreno Turnip，全程 100% 原生 ARM64 零翻译，100% 原生 2048×2048 阴影）**：
> - **Adreno Turnip `TU_DEBUG=sysmem` 即时模式直写优化**：针对 DIVA 每帧 ~20 个 `LOAD+STORE` 渲染通道在 TBDR 瓦片模式反复回写的瓶颈，在加载 Turnip 驱动前默认启用 `TU_DEBUG=sysmem`（支持环境变量覆盖）；叠加大核自动绑核（`GpuComm nice -8`、`DrawRec nice -6`）、关闭 DIVA 无需的 GPU Readbacks（`GPU ticks` 阻塞 `31.4% → 0.2%`）与 240 Hz 无锁 Vblank，**原生 1080p + 100% 原生 2048×2048 阴影**下 *Weekender Girl* 3D PV 全程稳定 **`59.8–60.0 FPS`**（`median 16.65–16.67 ms`，`p99 20.35–22.92 ms`，GPU 空闲余量提升至 `14.5%–16.6%`）。
> - **保留原版完整启动器 UI 与有效分辨率/升采样控制**：完整保留原版 `PerfOption`（支持 540p/720p/1080p 与 GSR2/FSR3 升采样切换），无任何分辨率切换失效或性能回退。
> - **着色器缓存持久化 + 外置缓存读取**：Turnip `driver.vkcache` 持久化预热仅 **`16–25 ms`**；支持通过 `BB_SHADER_CACHE_DIR` 或 `bbport.ini` 的 `shader_cache_dir=<目录或.zip>` 直接加载外置着色器缓存。
> - **音频与存档**：修复 Slide 音效矩阵丢失与单声道增益过大问题，新增平滑增益斜坡、软削波限幅器与 8 KiB FIFO 消除小爆音；完整新建/读档/曲终自动存档与悬浮 UI；支持 PV 截图导出与自定义加载界面截图文件夹（`bbport.ini: screenshot_dir=`）。

---

## 运行截图

| 标题画面 | 3D 演出场景 |
|:---:|:---:|
| ![标题画面](docs/images/diva-title-screen.jpg) | ![Miku 3D 场景](docs/images/diva-gameplay-miku.jpg) |
| *Press ○ 进入游戏，虚拟按键覆盖在画面上* | *角色模块与舞台场景 60 FPS 实时渲染* |

<p align="center">
  <img src="docs/images/diva-tutorial.jpg" alt="教学画面" width="45%">
  <br><sub>教学 / 演出画面，右上角「手柄」按钮可切换虚拟手柄显示</sub>
</p>

---

## 核心特性

- **原生 ARM64 AOT 执行（`libbbaot.so` + `libbbcpu.so`）**：零运行时 JIT 指令翻译开销，并在 `libbbcpu.so` 中补齐了曲后存档 UI 状态机 `+0x1182e0` 遗漏的 3 个跳转表分支（`+0x118357`、`+0x118542`、`+0x118465`）。
- **shadPS4 Vulkan 渲染后端（`libbbgpu.so`）**：
  - 针对 Adreno Turnip 深度优化，消除 `WaitDeferredSignals` 40.4% 停顿与 `flips_in_flight` 360 帧死锁。
  - `BB_VBLANK_HZ=240` 内部垂直同步 + 60 FPS 追帧节拍；`fast_clear_cs` 保护 HTILE/CMASK 元数据不误清；支持 2048→1024 阴影缩放、GSR2/FSR 升采样与 `fast_shader_math`。
- **完整 `libSceNgs2` 音频管线 + 低延迟通道**：
  - 移植 shadPS4 `libSceNgs2`（`src/ngs2/*` + `src/ngs2_bridge.cpp`）与 128-filter 4-tap PS4 HE-VAG 解码器。
  - 4 KiB 非阻塞 `O_NONBLOCK` 事件驱动 FIFO（`src/runtime_audio.c`）+ Android `AudioTrack` `PERFORMANCE_MODE_LOW_LATENCY` / `THREAD_PRIORITY_URGENT_AUDIO`（`AudioBridge.java`），实测端到端延迟 ~21–32 ms。
- **完整存档与对话框支持（`libSceSaveData` + `libSceSaveDataDialog`）**：
  - 正确遵守 PS4 `SaveDataDialogResult` 规范（保留调用方 `dirName` / `param` 缓冲区指针；`newItem` 返回空串触发 `MODE_CREATE`）。
  - 实现 `sceSaveDataUmountWithBackup`、`sceSaveDataCheckBackupData`、`sceSaveDataRestoreBackupData`、`sceSaveDataTransferringMount` 等全部 DIVA 导入接口，并在 Android FUSE 存储（`/storage/emulated/0`）上验证原子提交。
- **屏幕虚拟手柄 & 实体手柄**：完整 PS4 按键映射（△○×□、方向键、双摇杆、L1/L2/L3/R1/R2/R3、触控板、OPTIONS），支持隐藏与布局调整。

---

## 快速开始

1. **下载并安装最新 APK**：前往 [Releases](https://github.com/Ziran123lst/DivaFTAndroidAOT/releases) 或 [`releases/DIVA-Launcher-v23-ZeroStutter.apk`](releases/DIVA-Launcher-v23-ZeroStutter.apk) 下载安装（使用同一调试密钥签名，支持直接覆盖升级）。
2. **自定义加载界面截图文件夹（可选）**：
   - 默认读取 `/storage/emulated/0/Pictures/DIVA/`（PV 鉴赏模式按三角形键导出的截图也会自动存入此目录）。
   - 如需指定自己的图片文件夹，只需在数据目录下的 `bbport.ini` 中加入一行：`screenshot_dir=/storage/emulated/0/你的文件夹路径`，放入 `.jpg` / `.jpeg` / `.png` 即可在 PV 与节奏游戏加载界面中展示。
2. **准备游戏文件**：将正版 PS4《初音未来 Project DIVA Future Tone DX》(CUSA08053) 解包目录放置到手机存储中（需包含 `eboot.bin`、`sce_module/`、`sce_sys/` 等）。
3. **启动游戏**：在启动器中选择游戏目录与数据目录，推荐使用内置 **Turnip 驱动**。
4. **问题反馈**：如遇异常，请附带数据目录下的 `diva-boot.log`、`bbpresent-diag.log` 与 `bbport.ini`。

> 主要针对骁龙 Adreno（a7xx + Turnip）设备开发与测试；Mali GPU 暂未支持。

---

## 版本演进（v11 – v23）

| 版本 | 核心里程碑 |
|---|---|
| **v23.0-ZeroStutter** | 彻底消除运行过程中每 10 秒规律性 60–67 ms 小卡顿（将呈现线程上导致 `mmap_lock` 锁表的 `/proc/self/maps` + `/proc/self/smaps_rollup` 诊断改为按需 `BB_MEM_SPLIT=1` 开启，真机连续 1800 帧实测 **`60.0 FPS`，`0` 帧超时，最慢帧 `20.6–24.7 ms`**）；针对服装切换页面不满 60 帧，默认开启 `BB_HOT_PAGES=1` 消除 452 次/秒 `mprotect` TLB 广播风暴、将 Android `StreamBuffer` 翻倍至 `64 MiB`、`ConstantRing` 翻倍至 `32 MiB`、并将 `PipelineCacheIO` 着色器落盘线程设为 `SCHED_IDLE` 后台优先级；完整包含原版 UI + 着色器缓存/截图目录选择按钮 + OPTIONS 音量调节闪退修复。 |
| **v22.0-SysmemPerf** | 复原原版启动器 UI 与全部有效分辨率/GSR2 升采样设置；在加载 Turnip 驱动前默认启用 `TU_DEBUG=sysmem` 跳过 Adreno 多 Pass GMEM 反复回写开销，**1080p 原生 + 100% 原生 2048×2048 阴影**下 *Weekender Girl* 3D PV 稳定 **`59.8–60.0 FPS`**（GPU 空闲余量提升至 `14.5%–16.6%`）；支持 `bbport.ini: shader_cache_dir=` / `BB_SHADER_CACHE_DIR` 加载外置着色器缓存。 |
| **v21.0-MikuUI-ShaderCache** | 实验性新版 UI 与外置着色器缓存归档支持（v22 保留外置缓存引擎能力并复原原版 UI）。 |
| **v20.0-PerfAudio** | GPU 命令线程（`nice -8`）与 DrawRec 录制线程（`nice -6`）自动绑定骁龙大核/超大核消除 70–84 ms 突然掉帧；关闭 DIVA 无需的 GPU Readbacks（`GPU ticks` 阻塞 `31.4% → 0.2%`）；APK 默认 60 Hz Vblank 自动升级为 240 Hz 无锁呈现；DrawPrep 调整为 3 线程（命中率 `26% → 94.5%`）；原生 1080p + 原生 2048×2048 阴影下 *Weekender Girl* 达到 **59.4–60.0 FPS**。修复 NGS2 矩阵丢弃与单声道增益导致 Slide 音效过大问题，新增增益平滑斜坡、软削波限幅器与 8 KiB Audio FIFO 消除音乐小爆音。 |
| **v19.0-CustomLoadScreen-FullO3** | 完整实现 `libSceContentSearch`（支持默认 `/storage/emulated/0/Pictures/DIVA/` 或 `bbport.ini` 的 `screenshot_dir=...` 自定义文件夹读取 JPG/PNG 用于加载界面）；`libbbcpu.so`、`libbbgpu.so`、`libbbprobe.so` 全栈 `-O3 -march=armv8.1-a` 原生编译，管线预热降至 `25 ms`。 |
| **v18.0-NativeO3-ShotFix** | 修复 PV 截图纯黑（新增 `bbgpu_capture_frame_rgba` 实时抓取 Vulkan 呈现帧）；`libbbgpu.so` 升级全量 `-O3` 并修复 Android zram 纹理驱逐抖动。 |
| **v17.0-VideoExport** | AvPlayer 启用 4 线程 H.264 解码 + 单遍直写 NV12 解决视频播放卡顿；实现 `libSceJpegEnc` + `libSceContentExport` PV 按三角形自动导出截图。 |
| **v16.0-PerfCache** | 还原 100% 原生 2048×2048 阴影分辨率；持久化 Turnip `VkPipelineCache`（`driver.vkcache`）并将创建提前至 `WarmUp()` 前，管线预热从 `2536 ms` 降至 `86 ms`；解锁 4 线程后台异步管线编译。 |
| **v15.0-SaveFix** | 修复读档永远为空、新建存档 `ERR_NOT_FOUND`、曲终自动存档 `+0x118465` AOT 缺失闪退，并重写沉浸式悬浮存档管理 UI；真机验证新建/读档/曲后自动存档全链路持久化。 |
| **v14.0-AudioFix** | 实现完整 128 组 4-tap 浮点 HE-VAG 解码器与 VAG 终止符处理，彻底消除 `.farc` 爆音；重构音频 FIFO 与 `AudioTrack` 低延迟路径，延迟从 ~500 ms 降至 ~21–32 ms。 |
| **v13.0-60FPS** | 修复 `flips_in_flight` 死锁与 `WaitDeferredSignals` 40.4% 停顿，启用 240 Hz 内部 vblank + 60 FPS 追帧，720p *Weekender Girl* 3D PV 达到 **60.0 FPS**。 |
| **v12.0-3DFix** | 修复 `fast_clear_cs` 误清元数据导致的 3D 黑块与花屏，修正 1088 对齐渲染目标与 2048→1024 阴影缩放。 |
| **v11.0-AudioPerfFix** | 移植 shadPS4 `libSceNgs2` DSP 引擎，首次打通完整游戏音频输出。 |

历史版本（v1.x–v10）说明见 [`releases/`](releases/)。

---

## 项目结构

```text
divaft-aot/
├── src/                  # HLE 运行时（probe.c、runtime_savedata.c、runtime_services.c、runtime_audio.c、ngs2/）
├── cpu/                  # libbbcpu.so：ARM64 AOT 调度器、host_call_arm64.S 与缺失分支回退（guest_cpu_aot.cpp）
├── gpu/                  # libbbgpu.so：shadPS4 Vulkan 渲染后端与 Adreno/Turnip 优化
├── divaft-port/          # DIVA 专属移植层（Android Launcher Java、无 SDK 编译桩 stubs/、补丁、文档）
├── scripts/android/      # Android ARM64 原生一键构建、DEX 打包、APK 签名与 1080p PV 基准脚本
├── docs/                 # 技术专题文档（存档修复、架构设计、历史记录）
├── releases/             # 各版本 APK、SHA-256 校验与发布说明
└── build.sh              # 桌面端 Linux 构建脚本
```

### Android ARM64 原生构建

```bash
# 一键编译引擎 (libbbgpu.so + libbbcpu.so + libbbprobe.so) + Launcher DEX + 签名 APK
BASE_APK=releases/DIVA-Launcher-v19-CustomLoadScreen-FullO3.apk \
DEPS_PREFIX=/path/to/bionic_deps/prefix \
OUT_APK=releases/DIVA-Launcher-custom.apk \
bash scripts/android/build_all.sh
```

分步脚本位于 [`scripts/android/`](scripts/android/)：
- `build_native_arm64.sh` — 编译 `-O3 -march=armv8.1-a` 原生引擎 (`libbbgpu.so`, `libbbcpu.so`, `libbbprobe.so`)
- `build_launcher_dex.sh` — 使用 [`divaft-port/aot/launcher/stubs/`](divaft-port/aot/launcher/stubs/) 离线编译 `MainActivit2.java` 并合并 `classes.dex` + 修补 `AndroidManifest.xml`
- `package_apk.sh` — 打包、4 字节 `zipalign`、v2/v3 `apksigner` 签名与 SHA-256 校验
- `bench_pv_1080p.sh` — 确定性 1080p 原生 3D PV 性能基准与诊断脚本

---

## 文档索引

- [`CURRENT_SITUATION.md`](CURRENT_SITUATION.md) — 当前真实运行状态、性能基准与版本演进总览
- [`PROJECT_HANDOFF.md`](PROJECT_HANDOFF.md) — 工程架构、关键实现细节、构建流程与开发者接续指南
- [`docs/SAVEDIALOG-FIX.md`](docs/SAVEDIALOG-FIX.md) — 存档读写、对话框协议与曲后 `+0x118465` 闪退修复详解
- [`releases/README-v15-SaveFix.md`](releases/README-v15-SaveFix.md) — v15.0 详细更新日志
- [`divaft-port/README.md`](divaft-port/README.md) / [`divaft-port/aot/README.md`](divaft-port/aot/README.md) — DIVA 移植层与 Android 启动器说明

---

## 致谢

- [Bloodborne-Android](https://github.com/ducvd89/Bloodborne-Android) & [Bloodborne-android-rebuild-tool](https://github.com/ducvd89/Bloodborne-android-rebuild-tool) — AOT 重编译与 Android 运行时底座
- [shadPS4](https://github.com/shadps4-emu/shadPS4) — Vulkan GPU 后端、`libSceNgs2` 与 `libSceSaveData` 参考实现
- [Mesa Turnip](https://gitlab.freedesktop.org/mesa/mesa) — Adreno 开源 Vulkan 驱动
