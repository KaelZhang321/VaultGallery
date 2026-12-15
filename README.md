# VaultGallery

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](./LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-green.svg)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20Media3-7F52FF.svg)](https://kotlinlang.org/)

**VaultGallery** 是一款面向个人使用的 Android 端到端加密私人影库、专业手势播放器、沉浸式竖屏刷片器与内置媒体下载管理工具。  
**VaultGallery** is a privacy-first, end-to-end encrypted Android private video gallery, gesture-driven cinema player, vertical swipe feed, and built-in `yt-dlp` / `FFmpeg` media organizer built with Kotlin, Jetpack Compose, Material 3, and Media3 ExoPlayer.

---

## 核心特性 / Key Features

### 1. 零明文分块加密保险箱 / Zero-Plaintext Chunked Encryption (`VLT1`)
- **AES-256-GCM 64 KiB 分块加密**：每个文件通过 `HMAC-SHA256(VMK, baseNonce)` 派生独立文件密钥，每块绑定 `chunkIndex` 与 `isFinal` 到 GCM AAD，防篡改、防乱序、防截断。
- **信封密钥与生物识别**：主密码经 `PBKDF2WithHmacSHA256`（210,000 次迭代）派生 KEK 包裹 256-bit 主密钥 VMK；支持 Android Keystore 强生物识别解锁。
- **后台解锁宽限期**：支持配置切后台自动锁定延迟（`立即锁定 / 1分钟 / 5分钟 / 10分钟 / 30分钟`），宽限期内返回应用免重复验证指纹；手动锁屏与紧急锁屏（摇一摇 / 翻转手机）仍立即生效并清零内存密钥。
- **隐私强化**：默认开启 `FLAG_SECURE` 防截屏防录屏、支持伪装密码多保险箱（Decoy Vault）、桌面图标伪装（默认 / 计算器 / 笔记）。
- **零明文落盘播放**：Media3 ExoPlayer 自定义 `VaultEncryptedDataSource` 支持 O(1) 随机拖拽解密播放；Coil 缩略图仅在内存中解密并禁用磁盘缓存。

### 2. 四大核心工作区 / 4-Tab Unified Experience
- **影库（Library）**：统一聚合加密保险箱与本地下载目录，支持最近观看续播栏（上滑自动收纳）、标签 / 文件夹分类、多维度筛选排序、批量操作、重命名、隐私截帧与空间释放。
- **沉浸刷（Vertical Feed）**：单共享 `ExoPlayer` + Media3 `TextureView` 零闪烁竖屏翻页刷片，保持原始比例不拉伸；单击隐藏所有 UI 与底栏（清屏状态仍可上下滑动切换）；支持来源筛选、顺序 / 随机循环、播完自动划下一个、倍速与拖拽雪碧图预览。
- **喜欢（Favorites）**：3:4 竖版海报墙 + 顶部磨砂封面 Banner，点击任意收藏视频直接定位到沉浸刷播放。
- **下载（Downloader）**：内置 `yt-dlp` + `FFmpeg`（经 `youtubedl-android`），支持系统分享快速唤起悬浮下载（Quick Download）、下载前预览封面与清晰度、下载完成后自动加密导入影库、内置 WebView Cookie 登录提取、代理 / IPv4 / 并发分片 / 下载归档 / 自定义参数与 `yt-dlp` 一键更新。

### 3. 专业影院手势播放器 / Pro Cinema Player
- 互斥手势仲裁：左亮度 / 右音量 / 横滑精准进度拖拽 / 双击 ±10s / 长按 2.0x 临时倍速 / 双指捏合缩放 / 手势防误触锁。
- 默认竖屏并按单视频记忆上次横竖屏方向、画面比例与播放倍速。
- 外挂 `.srt / .vtt / .ass` 字幕挂载与时间轴微调（±0.1s / ±0.5s）、`LoudnessEnhancer` 音频增益（100%–200%）、睡眠定时、解码模式切换、画中画（PiP）及 `MediaSession` 耳机线控。

### 4. Google Drive `appDataFolder` 隐秘云备份与流播 / Hidden Cloud Backup & Streaming
- 使用 Google Play Services `AuthorizationClient` 申请最小权限 `https://www.googleapis.com/auth/drive.appdata`，密文仅存于应用隐藏目录，不进入 Google Photos 时间线。
- 支持大视频 2 MiB 分片断点续传、一键释放本地空间、换机凭主密码完整恢复，以及基于 HTTP `Range` 的 `CLOUD_ONLY` 密文边下边解流播（带本地密文 LRU 缓存）。

---

## 本地构建与测试 / Build & Test

### 环境要求 / Prerequisites
- JDK 17
- Android SDK (`compileSdk 35`, `minSdk 26`)
- Android Studio Ladybug+ 或命令行 Gradle

### 编译命令 / Commands

```bash
# 运行加密核心与安全策略单元测试 / Run unit tests
./gradlew testDebugUnitTest

# 编译 Debug APK / Build Debug APK
./gradlew assembleDebug

# 编译开启 R8 混淆与资源压缩的 Release APK / Build R8 Release APK
./gradlew assembleRelease
```

输出路径：
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

> **签名提示 / Signing Note**：当前 `app/build.gradle.kts` 的 `release` 构建默认复用本地 `debug` 签名配置以便开箱编译与开发调试。如需长期个人正式使用或公开发布，请自行创建独立的 Release Keystore（切勿提交 `.jks` / `.keystore` 或密码文件到版本库）。

---

## 自建 Google Drive 备份配置（可选） / Self-Hosted Google Drive OAuth Setup (Optional)

本仓库不包含任何预置 API Key、OAuth Client Secret 或签名证书。如需启用个人 Google Drive `appDataFolder` 云端备份，请按以下步骤在自己的 Google Cloud 项目中配置（保持测试模式即可个人自用，无需审核）：

1. 登录 [Google Cloud Console](https://console.cloud.google.com/)，新建项目（例如 `VaultGallery-Personal`）。
2. 在 **API 和服务 → 库** 中搜索并启用 **Google Drive API**。
3. 在 **API 和服务 → OAuth 同意屏幕**：
   - 用户类型选择 **外部（External）**，填写应用名称和联系邮箱。
   - 作用域（Scopes）添加 `https://www.googleapis.com/auth/drive.appdata`。
   - 在 **测试用户（Test users）** 中添加你的个人 Google 邮箱。
4. 查询当前 APK 签名证书的 SHA-1 指纹：
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep SHA1
   ```
5. 在 **API 和服务 → 凭据 → 创建凭据 → OAuth 客户端 ID**：
   - 应用类型选择 **Android**
   - 软件包名称填写 `com.vaultgallery.app`
   - 填入第 4 步获取的 SHA-1 证书指纹
6. 无需在源码中写入任何密钥。等待配置生效后，在 App 内点击左上角标题进入 **设置 → 授权连接 Google Drive** 即可。

---

## 架构文档 / Documentation

- 产品竞品分析与原始需求规划见 [docs/PRODUCT_ANALYSIS_AND_PRD.md](./docs/PRODUCT_ANALYSIS_AND_PRD.md)
- 第三方开源依赖与许可证清单见 [THIRD_PARTY_LICENSES.md](./THIRD_PARTY_LICENSES.md)

---

## 法律免责声明与商标声明 / Legal Disclaimer & Trademark Notice

1. **个人与合法用途 / Lawful & Personal Use Only**：  
   本项目仅用于个人隐私媒体加密管理、离线归档及 Android 音视频/加密技术学习研究。内置媒体下载组件调用开源工具 `yt-dlp` 与 `FFmpeg`，**用户必须严格遵守所在国家/地区的法律法规、著作权法以及目标平台的服务条款（Terms of Service）**，仅对拥有合法版权或明确授权的内容进行下载与管理。任何因违规使用本软件引发的法律责任均由使用者自行承担，项目作者不承担任何直接或连带责任。
2. **无内容托管 / No Content Hosting**：  
   VaultGallery 为纯本地客户端软件，不提供、不托管、不索引任何第三方音视频内容，亦不包含任何 DRM 绕过机制。
3. **无官方关联与商标声明 / Non-Affiliation & Trademarks**：  
   Android、Google、Google Drive、Google Photos、YouTube、TikTok、X (Twitter)、Douyin、Bilibili、Seal 等名称均为各自权利人的商标或注册商标。本项目为完全独立编写的开源软件，与上述任何公司、平台或开源项目均无隶属、背书或赞助关系。
4. **按原样提供 / No Warranty**：  
   本软件依据 GNU GPL v3.0 协议“按原样（AS IS）”分发，不附带任何明示或暗示的担保。**请妥善保管主密码**——由于采用零知识客户端加密，忘记主密码将无法恢复已加密的本地或云端数据。

---

## 开源协议 / License

本项目采用 **[GNU General Public License v3.0 (GPL-3.0)](./LICENSE)** 开源发布。  
所有引用的第三方库及其许可证归原作者所有，详情请参阅 [THIRD_PARTY_LICENSES.md](./THIRD_PARTY_LICENSES.md)。
