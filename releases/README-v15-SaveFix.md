# DIVA-Launcher v15.0 — SaveFix（存档读写与曲后存档闪退完整修复）

- **安装包**：`DIVA-Launcher-v15-SaveFix.apk`（31 MB，APK v2+v3 签名校验通过）
- **SHA-256**：`5e32f8b567d0f5ce95abc452b88c0440f83d8d622be20f703c607008e03e0614`

## 本次修复内容

1. **修复重启游戏总是新存档（无法读取/新建存档）**
   - `src/runtime_services.c`：修复 `save_get_result` 的 `memset` 清空调用方 `dirName` / `param` 指针导致读档永远返回空槽位名的问题；按 PS4 规范在 `newItem`（新建存档）时返回空 `dirName` 以正确触发 `MODE_CREATE`。
   - `src/runtime_savedata.c`：补齐 `sceSaveDataUmountWithBackup`、`sceSaveDataCheckBackupData`、`sceSaveDataRestoreBackupData`、`sceSaveDataTransferringMount` 四个导出接口，改用 `param.bin` 判定槽位存在性。
2. **修复打完歌自动存档必现闪退**
   - `cpu/guest_cpu_aot.cpp`：在 `libbbcpu.so` 中精准补齐曲后存档确认界面状态机 `+0x1182e0` 缺失的 3 个 AOT 跳转表分支（`+0x118357`、`+0x118542`、`+0x118465`），彻底消除 `STOP: AOT: native code is missing an entry at +0x118465`（`exit code 22`）。
   - `src/probe.c`：补全 `SIGABRT` / `SIGFPE` / `SIGTRAP` / `SIGSYS` 崩溃回溯捕获并忽略 `SIGPIPE`。
3. **修复存档弹窗 UI 与按圆圈进存档闪退**
   - `divaft-port/aot/launcher/SaveDialogBridge.java`：仅在保存模式（`disp == 1`）显示“新建存档”按钮；使用标准 `FrameLayout.LayoutParams` 并验证 DEX 类/方法引用零异常。
4. **完整保留 v11–v14 全部优化**
   - 720p *Weekender Girl* 3D PV 满帧 60.0 FPS、无 3D 黑块、128-filter HE-VAG 无爆音、~21–32 ms 低延迟音频。
