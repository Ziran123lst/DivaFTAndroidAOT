# `divaft-port/aot/` — Android ARM64 AOT 启动器与构建配方

本目录包含 DIVA/FTDX Android 原生 AOT 移植的启动器 Java 源码、Bionic 运行时构建脚本以及专项补丁。

## 启动器核心类（`launcher/`）

| 文件 | 职责 |
|---|---|
| `MainActivity.java` | 游戏目录与数据目录选择、Turnip 驱动开关、释放 payload 并启动 `libbbprobe.so` 运行时进程、日志落盘 |
| `DisplayActivity.java` | 全屏 `SurfaceView` + 虚拟手柄叠加层 + `SaveDialogBridge` 生命周期管理 |
| `AudioBridge.java` | 监听原生音频 FIFO（`audio.fifo`），通过 Android `AudioTrack`（`PERFORMANCE_MODE_LOW_LATENCY` + `THREAD_PRIORITY_URGENT_AUDIO`）低延迟输出 48 kHz 立体声 PCM |
| `SaveDialogBridge.java` | 与 `src/runtime_services.c` 通过 `request` / `response` 通信的手绘存档槽位选择弹窗（仅在 `disp == 1` 保存模式下显示“新建存档”，使用标准 `FrameLayout.LayoutParams`） |
| `VirtualPad.java` | 全键位 PS4 屏幕虚拟手柄与多点触控输入 |
| `BbPresent.java` | Bionic Vulkan / AHardwareBuffer 帧呈现桥接 |

## 构建脚本（`scripts/`）

- `diva_bionic_build.sh`：构建 `libbbcpu.so`、`libbbgpu.so`、`libbbprobe.so`（Android API 30 ARM64 Bionic）。
- `port_ngs2.sh`：同步与配置 `libSceNgs2` 源码。

## 最新交付

最新已验证安装包为 [`releases/DIVA-Launcher-v15-SaveFix.apk`](../../releases/DIVA-Launcher-v15-SaveFix.apk)，完整变更见 [`releases/README-v15-SaveFix.md`](../../releases/README-v15-SaveFix.md)。
