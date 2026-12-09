# DIVA-Launcher v21.0-MikuUI-ShaderCache 发布说明

- **安装包**：`DIVA-Launcher-v21-MikuUI-ShaderCache.apk`（ARM64，v3 签名校验通过，可直接覆盖安装升级）
- **SHA-256**：`cc37b5769beb7fc723d7d019f71598f37c50128f7b2a12237b58973c39a23683`
- **构建标准**：100% 原生 ARM64（`-O3 -march=armv8.1-a -fomit-frame-pointer`），零 JIT / 零运行时翻译，**100% 保留原生 2048×2048 阴影与画质**。

---

## 本次核心更新

### 1. 全新初音主题暗黑玻璃态启动器 UI（`MainActivity.java`）
- **视觉升级**：深海暗黑背景（`#0A0F1C`）+ 描边圆角卡片（`#131C31`）+ 初音青（`#39C5BB`）渐变主按钮与状态胶囊，底部常驻「▶ 启动游戏 / ■ 停止」操作栏与可折叠等宽终端日志。
- **修复旧版启动器性能限制**：旧版 `MainActivity` 硬编码 `BB_DRAW_PIPE=0` 且未开启 `BB_FAST_CLEAR_CS=1`；新版启动器**默认开启双线程 `BB_DRAW_PIPE=1`、`BB_FAST_CLEAR_CS=1`、`BB_VBLANK_HZ=240`、`BB_READBACKS=0`**，并提供 `720p 满帧` / `900p 高清` / `1080p 原生` 一键胶囊切换与 GSR2 开关。

### 2. 外置着色器缓存读取 + 内置 468 文件预热缓存（`cache_storage.cpp` + APK）
- **引擎层新增 `BB_SHADER_CACHE_DIR`**：支持直接加载外部着色器缓存目录或 `.zip` 归档，兼容 `CUSA08053-arm64` 及 Turnip `driver.vkcache`。
- **APK 内置预热缓存**：打包 468 个已预编译的着⾊器/管线文件与 1.26 MB Turnip `driver.vkcache`（`assets/shadercache/CUSA08053-arm64.zip`），首次启动自动释放，实测 **146 条管线 16 ms 极速预热**，大幅减少首次游玩编译卡顿。
- **UI 一键管理**：支持选择/切换外置着色器缓存目录、一键重新释放内置预热缓存、一键导出当前缓存为 `Download/DIVA-ShaderCache-CUSA08053.zip` 方便备份与分享。

### 3. 多地区版本自动识别 & 外置地区 AOT 加载
- **自动识别 `param.sfo` 地区码**：选择游戏目录后自动识别 `CUSA08053`（日/港中 DX）、`CUSA06093`（美版）、`CUSA06211`（欧版）等 TitleID，并在顶部状态胶囊提示是否与内置 AOT 匹配。
- **外置地区 AOT 包加载**：支持在启动器中直接指定包含其他地区 `libbbaot.so` + `boot-linked.bin` + `content.bin` 的目录，跨区版本无需重新打包 APK。
- **关于手机本地编译 AOT**：完整 PS4 `eboot.bin` 静态重编译依赖 `bb-recomp`（x86-64 前端 + 完整 LLVM AArch64 后端，约 35 核·分钟与 3–4 GB 峰值内存），不适合直接塞进 APK 在手机端长时间满载编译；推荐在 PC 端编译好对应地区的 `libbbaot.so` 与 `boot-linked.bin` 后，直接通过本启动器「外置地区 AOT」加载运行。
