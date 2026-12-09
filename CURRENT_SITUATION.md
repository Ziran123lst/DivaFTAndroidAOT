# 当前状态（Current Situation）

> 更新时间：2026-12-09 · 当前最新稳定版本：**v19.0-CustomLoadScreen-FullO3**（[`releases/DIVA-Launcher-v19-CustomLoadScreen-FullO3.apk`](releases/DIVA-Launcher-v19-CustomLoadScreen-FullO3.apk)）

---

## 一句话现状

**《初音未来 Project DIVA Future Tone DX》(CUSA08053) 已在 Android ARM64（骁龙 Adreno + Turnip）上实现全程 100% 原生执行（零 JIT / 零解释器）：全栈 `-O3 -march=armv8.1-a`、原生 2048×2048 阴影下 720p 3D PV 满帧 60.0 FPS、25 ms 极速驱动管线缓存预热、流畅 4 线程视频解码、低延迟无爆音音频（~21–32 ms）、完整存档读写与悬浮 UI、PV 截图自动导出及自定义加载界面截图文件夹。**

---

## 关键实测指标（v15.0）

| 维度 | 实测结果 | 关键改动 |
|---|---|---|
| **3D 演出帧率（720p）** | **60.0 FPS**（`median 16.66 ms`，`stddev 0.72 ms`） | 修复 `BB_HONEST_LABELS=0` 360 帧死锁、消除 `WaitDeferredSignals` 40.4% 停顿、240 Hz 内部 vblank + 60 FPS 追帧 |
| **3D 演出帧率（1080p GSR2）** | **~59.8 FPS** | GSR2 升采样 + 2048→1024 阴影缩放 |
| **3D 渲染画质** | 正常，无黑块 / 花屏 | `fast_clear_cs` 增加 `!texture_cache.IsMeta(dst_addr)` 保护，避免误清 HTILE/CMASK |
| **音频播放与音质** | BGM + `.farc` 音效完整、0 爆音、0 削波 | 移植 shadPS4 `libSceNgs2` + 128-filter 4-tap 浮点 HE-VAG 解码器 + VAG 硬件终止/循环标志处理 |
| **音频延迟** | **~21–32 ms**（从 ~500 ms 优化） | 4 KiB `O_NONBLOCK` 事件驱动 FIFO（`runtime_audio.c`）+ `AudioTrack` `PERFORMANCE_MODE_LOW_LATENCY`（`AudioBridge.java`） |
| **新建 / 读取存档** | 正常持久化至 `/storage/emulated/0` | 修复 `save_get_result` `memset` 清空 `dirName`/`param` 指针；修复 `newItem` 返回空串规范；补齐 4 个 `libSceSaveData` 导出 |
| **打完歌自动存档** | 正常写入 `sys.dat` / `pl.dat` 并返回选歌，无闪退 | 在 `libbbcpu.so` 中补齐 `+0x1182e0` 缺失的 3 个跳转表分支（`+0x118357`、`+0x118542`、`+0x118465`）；修复 `SaveDialogBridge` 弹窗类引用 |

---

## 演进历程总览

### 第一阶段（v1.x – v10）：基础启动与呈现打通
- 完成 `CUSA08053` 全量 57,134 个单元的 AOT 静态重编译（`libbbaot.so`）与 `libc.prx` / `libSceFios2.prx` 离线链接。
- 打通 Android AHardwareBuffer / Vulkan 呈现、虚拟手柄、以及初步启动进入主菜单与 3D 场景。
- 遗留痛点：无声、3D 场景仅 21–28 FPS、存档无法持久保存且曲后存档闪退。

### 第二阶段（v11 – v15）：全面攻克音画性能与存档
1. **v11（音频破冰）**：将 shadPS4 `libSceNgs2` DSP 引擎完整移植到 `src/ngs2/` + `src/ngs2_bridge.cpp`，游戏首次发声。
2. **v12（3D 黑块修复）**：定位 `fast_clear_cs` 误清渲染目标元数据导致 3D 画面出现大面积黑块，加入 `!texture_cache.IsMeta(dst_addr)` 保护并修正 1088 对齐目标与阴影分辨率缩放。
3. **v13（解锁 720p 60.0 FPS）**：
   - 解决 `flips_in_flight` 在第 360 帧死锁问题。
   - 移除 `VkRecorder` 同步路径上高达 40.4% 的 `WaitDeferredSignals` 空转等待。
   - 引入 240 Hz 内部垂直同步与 60 FPS 追帧机制，*Weekender Girl* 3D PV 稳定满帧 60.0 FPS。
4. **v14（消除 `.farc` 爆音 & 音频低延迟）**：
   - 实现完整 PS4 HE-VAG 128 组 4-tap 浮点解码器及 VAG 块结束/循环标志处理，彻底杜绝越界读取堆内存产生的爆音。
   - 重写音频通道为 4 KiB 非阻塞事件驱动 FIFO + Android 低延迟 `AudioTrack`，音频延迟由 ~500 ms 压低至 ~21–32 ms。
5. **v15（完整存档修复 & 曲后存档不闪退）**：
   - 修复 `sceSaveDataDialogGetResult` 误清空调用方 `dirName` / `param` 指针导致每次重进都是新存档的根本 bug。
   - 按 PS4 规范在用户选 `newItem` 时返回空 `dirName`，打通从零新建 `SAVEDATA00`。
   - 补齐 `sceSaveDataUmountWithBackup` 等 4 个缺失的 `libSceSaveData` 导出。
   - 在 `cpu/guest_cpu_aot.cpp` 中补齐曲后自动存档确认界面状态机 `+0x1182e0` 缺失的 3 个 AOT 跳转表分支（`+0x118357`、`+0x118542`、`+0x118465`），彻底消除打完歌存档必闪退问题。
   - 修复 `SaveDialogBridge.java` 读档模式误显示“新建存档”按钮以及 `FrameLayout.LayoutParams` 兼容问题。

---

## 仓库分层

| 层级 | 路径 | 职责 |
|---|---|---|
| **运行时引擎层** | `src/`、`cpu/`、`gpu/` | `libbbprobe.so`（HLE + NGS2 + SaveData + Audio）、`libbbcpu.so`（AOT 调度 + 缺失分支回退）、`libbbgpu.so`（shadPS4 Vulkan 后端） |
| **DIVA 移植层** | `divaft-port/` | Android Launcher Java 源码（`MainActivity`、`DisplayActivity`、`AudioBridge`、`SaveDialogBridge`、`VirtualPad`）、构建脚本与补丁 |
| **发布与文档** | `releases/`、`docs/` | 各版本签名 APK、SHA-256 与专题技术文档 |
