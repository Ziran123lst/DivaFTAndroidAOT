# `divaft-port/` — Project DIVA Future Tone DX Android 移植工程层

本目录承载面向 **《初音未来 Project DIVA Future Tone DX》(CUSA08053)** 的专属移植代码、Android 启动器、构建脚本、补丁与分析文档，与仓库根目录的运行时引擎（`src/`、`cpu/`、`gpu/`）协同工作。

## 目录说明

- [`aot/`](aot/) — Android AOT 路线核心目录：
  - [`aot/launcher/`](aot/launcher/) — Android 启动器 Java 源码（`MainActivity`、`DisplayActivity`、`AudioBridge`、`SaveDialogBridge`、`VirtualPad`、`BbPresent`）
  - [`aot/scripts/`](aot/scripts/) — Android Bionic 构建脚本（`diva_bionic_build.sh`、`port_ngs2.sh` 等）
  - [`aot/patches/`](aot/patches/) — DIVA 引擎适配补丁
  - [`aot/docs/`](aot/docs/) — 移植技术与历史交接文档
- [`docs/`](docs/) — 架构、逆向分析、着色器与原生化策略文档

## 最新状态（v15.0）

- **画面与帧率**：720p 3D PV 满帧 60.0 FPS，无 3D 黑块。
- **音频**：完整 `libSceNgs2` + 128-filter HE-VAG 解码，无 `.farc` 爆音；`AudioBridge.java` 启用 `PERFORMANCE_MODE_LOW_LATENCY` 与 `THREAD_PRIORITY_URGENT_AUDIO`，延迟约 21–32 ms。
- **存档与弹窗**：`SaveDialogBridge.java` 修复读档模式误显示“新建存档”按钮及 `FrameLayout.LayoutParams` 兼容问题；配合 `runtime_savedata.c`、`runtime_services.c` 与 `cpu/guest_cpu_aot.cpp`（`+0x118465` 缺失分支补齐），完整打通新建/读档/曲后自动存档。

详见根目录 [`README.md`](../README.md) 与 [`CURRENT_SITUATION.md`](../CURRENT_SITUATION.md)。
