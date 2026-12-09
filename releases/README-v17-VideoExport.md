# DIVA-Launcher v17.0 — VideoExport（视频流畅播放优化 + PV 鉴赏模式截图自动导出）

- **安装包**：`DIVA-Launcher-v17-VideoExport.apk`（31 MB，APK v2+v3 签名校验通过）
- **SHA-256**：`7f0a9c267a8a5ad31a01c2d2ace41b3f61cd604535b71df8197d0796cdfcdc6d`

## 本次更新内容

1. **修复 MP4 视频播放画面卡顿（音频正常）**（`gpu/shadps4/core/libraries/avplayer/avplayer_source.cpp`）
   - 启用 4 线程帧/切片并行软解（`FF_THREAD_FRAME | FF_THREAD_SLICE`），解决此前单核软解 1080p 60fps H.264 视频超时掉帧的问题。
   - 视频帧缓冲环下限提至 4 帧，避免多线程解码器因等待缓冲而停顿。
   - 新增单遍直写 `YUV420P → NV12` 快路径，彻底消除每帧 3.1 MB `av_frame_get_buffer` 分配、`sws_scale` 转换及二次拷贝开销。
2. **实现 PV 鉴赏模式按三角形键截图自动导出**（`src/runtime_jpeg.c` + `third_party/stb/stb_image_write.h`）
   - 完整实现 `libSceJpegEnc`（`QueryMemorySize` / `Create` / `Encode` / `Delete`，支持 `R8G8B8A8`、`B8G8R8A8`、`Y8U8Y8V8`、`Y8` 编码为 92 质量 JPEG）。
   - 实现 `libSceContentExport`（`Init` / `Start` / `FromData` / `Finish` / `Term`），按三角形截图后自动导出至手机相册目录 `/storage/emulated/0/Pictures/DIVA/DIVA_YYYYMMDD_HHMMSS_NNN.jpg`（若目录不可写则回退至数据目录 `user/screenshots/`）。
3. **完整保留 v11–v16 全部修复**
   - 100% 原生阴影分辨率 60.0 FPS、Turnip `driver.vkcache` 49–86 ms 极速预热、4 线程后台异步管线编译、低延迟无爆音音频、完整存档系统与悬浮存档 UI。
