<div align="center">

# VaultGallery

**零明文端到端加密 Android 私密影库 · 专业手势播放器 · 沉浸刷 · 离线 SigLIP 2 视觉 AI · 内置下载与 FFmpeg 工作台**

*A privacy-first, zero-plaintext encrypted Android video gallery, gesture cinema player, TikTok-style vertical feed, offline SigLIP 2 semantic AI search, built-in `yt-dlp` / `aria2c` / `FFmpeg` media workbench, and multi-cloud / LAN transfer suite.*

[![Release](https://img.shields.io/github/v/release/KaelZhang321/VaultGallery?label=Download%20APK&color=55C99A&style=flat-square)](https://github.com/KaelZhang321/VaultGallery/releases/latest)
[![Website](https://img.shields.io/badge/Website-GitHub%20Pages-8B7CFF.svg?style=flat-square)](https://kaelzhang321.github.io/VaultGallery/)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-55C99A.svg?style=flat-square)](./LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-5AC8FA.svg?style=flat-square)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose%20%7C%20Media3-7565E8.svg?style=flat-square)](https://kotlinlang.org/)
[![ONNX Runtime](https://img.shields.io/badge/Offline%20AI-SigLIP%202%20ONNX-EAB15B.svg?style=flat-square)](https://onnxruntime.ai/)
[![爱发电](https://img.shields.io/badge/爱发电-支持作者-946CE6.svg?style=flat-square)](https://ifdian.net/a/kaelzhang)

<br/>

<img src="docs/screenshots/hero-banner.png" alt="VaultGallery v3.1 Overview" width="100%" />

<br/>

**[⬇️ 直接下载最新 APK（v3.1.0 · arm64-v8a）](https://github.com/KaelZhang321/VaultGallery/releases/latest/download/VaultGallery-v3.1.0-arm64-v8a.apk)** &nbsp;·&nbsp; **[📦 前往 Releases 页面](https://github.com/KaelZhang321/VaultGallery/releases/latest)** &nbsp;·&nbsp; **[🌐 访问项目官网](https://kaelzhang321.github.io/VaultGallery/)** &nbsp;·&nbsp; **[❤️ 爱发电赞助](https://ifdian.net/a/kaelzhang)**

</div>

---

## 下载安装 / Download APK

| 版本 | 架构 | 最低系统 | 下载链接 |
| :--- | :--- | :--- | :--- |
| **v3.1.0 (Latest)** | `arm64-v8a` | Android 8.0+ (API 26+) | **[⬇️ VaultGallery-v3.1.0-arm64-v8a.apk](https://github.com/KaelZhang321/VaultGallery/releases/latest/download/VaultGallery-v3.1.0-arm64-v8a.apk)** · [全部历史版本 & SHA-256 校验](https://github.com/KaelZhang321/VaultGallery/releases/latest) |

> **安装提示**：首次侧载安装需在系统设置中允许浏览器/文件管理器「安装未知应用」；升级安装请直接覆盖安装，**切勿先卸载**，以免清除本地加密私密库数据。

---

## 界面预览 / Screenshots

> 以下截图均采用脱敏示例素材按真实 Material 3 Cinema Obsidian 2.0 主题渲染展示，确保开源仓库零隐私泄露。

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/01-vault-library.png" alt="加密影库" width="260" /><br/>
      <b>1. 加密影库（Library）</b><br/>
      <sub>续播栏自动收纳 · 批量整理 · 一键定刷</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/02-tiktok-feed.png" alt="沉浸刷" width="260" /><br/>
      <b>2. 沉浸刷（Vertical Feed）</b><br/>
      <sub>250ms 秒开 · 硬解复用 · 按标签/未看完定刷</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/03-downloader-cookies.png" alt="高速下载与 Cookie 看板" width="260" /><br/>
      <b>3. 高速下载 &amp; Cookie 看板</b><br/>
      <sub>aria2c 16线程 · 站点打标 · 凭证过期预警</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/04-local-ai-center.png" alt="离线本地 AI 智能中心" width="260" /><br/>
      <b>4. 离线本地 AI（SigLIP 2）</b><br/>
      <sub>中英语义搜片空降秒数 · 置信度筛选与批采纳</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/05-ffmpeg-toolbox.png" alt="影院播放器与 FFmpeg 工作台" width="260" /><br/>
      <b>5. 影院播放 &amp; FFmpeg 工作台</b><br/>
      <sub>双语字幕内存挂载 · 无损裁剪 · HEVC 瘦身</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="docs/screenshots/06-backup-lan-transfer.png" alt="多云备份与局域网互传" width="260" /><br/>
      <b>6. WebDAV/NAS &amp; 局域网互传</b><br/>
      <sub>Keystore 硬件加密凭据 · 6位一次性 PIN 互传</sub>
    </td>
  </tr>
</table>

---

## 系统架构 / System Architecture

VaultGallery 采用 **单 Activity + Jetpack Compose + MVVM + 懒加载依赖容器（`AppContainer`）** 架构。全链路坚持「**零明文落盘（Zero-Plaintext on Disk）**」原则：解密仅在内存分块缓存内发生，本地 AI 推理、视频播放、缩略图解码、字幕挂载、云端备份与局域网流转均围绕 `VLT1` 认证密文展开。

```mermaid
flowchart TD
    subgraph UI["UI 层 · Jetpack Compose + Material 3 (Cinema Obsidian 2.0 / Pure Black / Daylight)"]
        Tabs["4-Tab 统一工作区<br/>影库 · 沉浸刷 · 喜欢 · 下载"]
        Player["专业手势影院播放器<br/>VaultGestureVideoPlayer + FFmpeg 工作台"]
        Centers["扩展中心<br/>本地 AI · 相似去重 · 全局搜索 · 备份恢复 · 局域网互传 · 加密回收站"]
    end

    subgraph VM["状态编排层 · VaultViewModel + AppContainer (by lazy 冷启动优化)"]
        State["UnifiedLibrary Flow · Scoped Feed · Clipboard Sniffer · TaskCenter"]
    end

    subgraph Core["核心能力引擎（全离线 / 零明文）"]
        Crypto["crypto/<br/>ChunkedAesGcmCrypto (VLT1 64KiB)<br/>ThreadLocal Cipher + Keystore 信封密钥"]
        Media["media/<br/>VaultExoPlayerFactory (250ms起播)<br/>8-Chunk RAM LRU 解密源 · FFmpeg 工具箱"]
        AI["ai/<br/>SigLIP 2 ONNX (768d) + SentencePiece<br/>5帧 dHash 感知去重 · WorkManager 充电索引"]
        DL["download/<br/>yt-dlp + aria2c (16线程) + HLS 并发分片<br/>多站点 Cookie 健康看板 · 加密双语字幕"]
        Sync["cloud/ &amp; transfer/<br/>Google Drive appDataFolder · WebDAV/NAS<br/>LAN Wi-Fi HTTP Server (一次性 6位 PIN)"]
    end

    subgraph Storage["本地持久化（Room v5 WAL 模式 + DataStore）"]
        DB["VaultDatabase (Real / Decoy 物理隔离)<br/>8 张表：媒体 · 目录 · 下载 · 书签 · 指纹 · AI向量 · AI标签"]
        FS["私有加密目录<br/>*.vlt 密文 · *.thm 封面 · *.spr 雪碧图 · *.sub 加密字幕"]
    end

    Tabs & Player & Centers --> State
    State --> Crypto & Media & AI & DL & Sync
    Media --> Crypto
    AI --> Crypto
    DL --> Crypto
    Sync --> Crypto
    Crypto --> FS
    State --> DB
```

---

## 核心特性（v3.1） / Key Features

### 1. 零明文分块加密保险箱（`VLT1`）与隐私安全
- **AES-256-GCM 64 KiB 分块加密**：每个文件通过 `HMAC-SHA256(VMK, baseNonce)` 派生独立文件密钥，每块绑定 `chunkIndex` 与 `isFinal` 到 GCM AAD，严格防篡改、防乱序、防截断。
- **高性能密码引擎**：`ThreadLocal` 复用 `Cipher` / `Mac`、加密双缓冲零拷贝引用交换、`VaultEncryptedDataSource` 内置 **8 块（512 KiB）内存 LRU 缓存**（淘汰与关闭强制 `.fill(0)` 清零），兼顾 4K 流畅拖拽与零明文落盘。
- **信封密钥与灵活解锁**：主密码经 `PBKDF2WithHmacSHA256`（210,000 次迭代）派生 KEK 包裹 256-bit VMK；支持 Android Keystore 生物识别、记忆上次登录方式及后台宽限期（`立即 / 1 / 5 / 10 / 30 分钟`）。
- **纵深隐私防护**：默认 `FLAG_SECURE` 防截屏录屏、摇一摇/翻转手机紧急锁屏、**诱饵保险箱（Decoy Vault 物理分库）**、桌面图标伪装（默认 / 计算器 / 笔记）、**30 天加密回收站**防误删。

### 2. 离线本地 AI 智能中心 & 智能相似去重
- **双阶离线视觉引擎**：
  - **Tier 1（开箱内置）**：64 维轻量视觉特征 + 场景规则，零额外下载即可离线建索引。
  - **Tier 2（按需下载 SigLIP 2 ONNX）**：内置纯 Kotlin `SentencePieceTokenizer` 与 `Siglip2NeuralBackend`（支持 `hf-mirror` / `HuggingFace` 镜像切换、断点续传、SHA-256 严格校验），支持**任意中英文自然语言离线搜片**（如“雨夜霓虹 / 海边日落 / 舞台吉他”）。
- **语义搜片多时间点空降**：每条命中视频返回 **Top-3 独立匹配秒数胶囊**，点击直接 `seekTo` 空降对应画面瞬间（同时支持保险箱密文与本地/Seal 视频）。
- **用户可控智能标签工作流**：待确认 AI 建议标签支持 **置信度筛选（全部 / ≥65% / ≥80%）**、**按 `#标签` 分组一键采纳**、**全部同意**与**多选批量勾选**；支持自定义 AI 标签词典与智能场景合集一键定刷。
- **5 帧感知哈希（dHash）相似去重**：跨分辨率/裁剪/码率识别同片副本，提供体积与码率并排对比，智能推荐保留高画质原片并安全清理重复项。

### 3. 四大统一工作区与影院级手势播放
- **影库（Library）**：统一聚合保险箱与隐藏下载目录；支持 1–4 列双指缩放网格、单列左滑快捷操作、顶部滚动微折叠、滚动淡化精简导入 FAB、智能非黑屏封面选择器、静默动态预览卡片；多选工作台支持**追加/移除/覆盖批量标签**、批量移动文件夹与**带预览的批量清洗文件名**（去除 yt-dlp `[ID]` 与编码乱码）。
- **沉浸刷（Vertical Feed）**：单共享 `ExoPlayer` + Media3 `TextureView` 零闪烁切换，保持原比例不拉伸；`pagerState.currentPage` 提前切源 + 硬解管线复用 + 相邻封面预热 + 进度条隔离重组（5Hz 刷新不触发整页重组）；支持按 **`#标签` / 文件夹 / AI 搜索结果 / 未看完** 定向连刷，以及单击清屏、双击喜欢、长按倍速、拖拽雪碧图预览。
- **喜欢（Favorites）**：3:4 竖版海报墙 + 动态内存提取环境光 Hero Banner（`allowHardware(false)` 零崩溃保障），一键顺序/随机连播。
- **专业影院手势播放器（Pro Cinema Player）**：左亮度 / 右音量 / 横滑拖拽 / 双击 ±10s / 长按临时倍速 / 捏合缩放 / 手势锁；支持 **A-B 片段复读**、**精彩时间点书签**、外挂与**自动加密双语字幕内存挂载**、`LoudnessEnhancer` 音频增益（100%–200%）、睡眠定时、PiP 画中画及单视频方向/比例/倍速记忆。

### 4. 内置下载器（Seal 风格）& FFmpeg 离线视频工作台
- **高速下载引擎**：内置 `yt-dlp`（含抖音修复版内核，支持一键恢复/更新 Nightly）+ `aria2c` **16 线程分片** + HLS/DASH 并发分片 + 同分区零拷贝暂存；支持系统分享悬浮快下（Quick Download）、返回前台**剪贴板自动嗅探悬浮下载条**、多行批量粘贴队列。
- **自动来源打标 & 加密双语字幕**：下载入库自动附加来源标签（`#X` `#抖音` `#YouTube` `#B站` `#TikTok` `#小红书` 等）；可选同步拉取中英双语字幕并 AES-256 加密为 `{mediaId}.sub`，播放时自动内存挂载。
- **多站点 Cookie 健康看板**：按站点分组监控认证 Cookie 有效天数与过期状态（正常 / 即将过期 / 已过期 / 未登录），绝不明文回显 Cookie 内容，点击站点一键唤起内嵌 WebView 刷新登录。
- **FFmpeg 本地离线工作台（零新增包体）**：直接复用内置 `libffmpeg.so`，提供**无损流拷贝裁剪（`-c copy`）**、**1080p/720p H.265/H.264 瘦身压制（可选将原片移入回收站）**与**一键提取 192k M4A 音频**。

### 5. 多云零知识加密备份 & 局域网 Wi-Fi 无线互传
- **Google Drive `appDataFolder` 隐秘云同步**：最小权限 `drive.appdata`，2 MiB 分片断点续传、云端完整性校验、一键安全释放已校验本地副本、加密恢复包导入导出、以及 `CLOUD_ONLY` 密文 HTTP `Range` 边下边解流播。
- **WebDAV / NAS 零知识加密备份**：零新增第三方依赖，兼容**群晖 DSM / 飞牛 fnOS / Alist / 坚果云 / Nextcloud**；密码经 **Android Keystore 硬件 AES-256-GCM 加密**托管，支持测试连接与 `.vlt` / `.thm` 密文增量备份。
- **局域网 Wi-Fi 无线互传（电脑 ↔ 手机）**：纯 Kotlin 轻量本地 HTTP 服务，仅绑定局域网 Wi-Fi IP，每次启动生成随机 **6 位一次性 PIN 码**（连错 5 次锁定）；电脑浏览器拖拽批量上传流式直达手机并即时 AES-256 加密入库，默认「仅上传模式」，退出页面或锁定时自动关闭端口。

---

## 性能优化指标 / Engineering & Performance

| 优化维度 | 架构与实现要点 | 效果 |
| :--- | :--- | :--- |
| **冷启动速度** | `AppContainer` 重型模块全量 `by lazy` 懒加载 + `downloadManager.warmUpAsync()` 延后 1.5s + Room WAL 模式 + ViewModel 存储统计防抖 | Pixel 9 Pro XL 实测冷启动 **`~157 ms`** |
| **视频秒开 & 切换** | 统一 `VaultExoPlayerFactory`：`DefaultLoadControl` 起播缓冲 `250ms` + API 31+ 异步 MediaCodec 队列 + 硬解复用 + `currentPage` 提前预载 | 沉浸刷切源零黑闪、首帧延迟降低 50%+ |
| **加密读取吞吐** | `ThreadLocal` Cipher/Mac 复用 + 8 块（512 KiB）零泄漏 RAM LRU 缓存 + 加密流水线零拷贝双缓冲交换 | 消除交错轨重复解密与逐块 `fstat` |
| **列表滚动 & 内存** | Coil `LocalVideoThumbnailFetcher` 直接返回 `BitmapDrawable`（消除 JPEG 双重编解码）+ 25% RAM 缓存 + `RGB_565` + 5Hz 进度栏隔离重组 | 缩略图显存减半，高刷滑动零掉帧 |
| **下载吞吐** | `aria2c` 16 线程分片 + HLS/m3u8 并发分片同时生效 + `--http-chunk-size 10M` + 进度回调 120ms 节流 | 渐进 MP4 与 HLS/DASH 全面提速 |

---

## 代码目录结构 / Project Structure

当前工程包含 **65 个 Kotlin 源文件** 与 **15 个单元测试套件**，模块职责清晰解耦：

```text
app/src/main/java/com/vaultgallery/app/
├── VaultGalleryApp.kt              # Application 生命周期与后台宽限自动锁
├── AppContainer.kt                 # 懒加载依赖注入容器（冷启动优化）
├── MainActivity.kt                 # 单 Activity 导航、剪贴板嗅探与生物识别门控
├── crypto/     (4 files)           # VLT1 分块 AES-256-GCM、PBKDF2 信封密钥、VaultSession
├── data/       (7 files)           # Room v5 (8张表 + WAL)、Repository、DataStore、MediaOrganizeUtils
├── media/      (8 files)           # VaultExoPlayerFactory、8-Chunk LRU 密文源、Coil 无盘缓存、FFmpeg 工具箱
├── ai/         (5 files)           # SigLIP 2 ONNX 后端、SentencePiece 分词、本地视觉特征、dHash 去重、后台索引 Worker
├── download/   (4 files)           # yt-dlp / aria2c 下载管理、QuickDownload、多站点 Cookie 健康提取
├── cloud/      (7 files)           # Google Drive appDataFolder 同步、WebDAV/NAS 客户端与 Keystore 凭证加密
├── transfer/   (1 file)            # 纯 Kotlin 局域网 Wi-Fi HTTP 服务（一次性 6 位 PIN）
├── security/   (2 files)           # 桌面图标伪装、摇一摇/翻转紧急锁传感器
└── ui/         (24 files)          # VaultViewModel、手势影院播放器、20 个 Compose 页面与 Cinema Obsidian 主题
```

---

## 本地构建与测试 / Build & Test

### 环境要求 / Prerequisites
- **JDK 17**
- **Android SDK**（`compileSdk 35`, `minSdk 26`, `targetSdk 35`）
- Android Studio Ladybug+ 或命令行 Gradle

### 常用命令 / Commands

```bash
# 运行全部 15 个单元测试套件（加密/AI/分词/去重/WebDAV/LAN/Cookie/FFmpeg/清洗等）
./gradlew testDebugUnitTest

# 编译 Debug APK
./gradlew assembleDebug

# 编译开启 R8 混淆与资源压缩的 Release APK
./gradlew assembleRelease
```

输出路径：
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

> **签名提示 / Signing Note**：当前 `app/build.gradle.kts` 的 `release` 构建默认复用本地 `debug` 签名配置以便开箱编译与开发调试。如需长期正式使用或公开发布，请自行创建独立的 Release Keystore（切勿提交 `.jks` / `.keystore` 或密码文件到版本库）。

---

## 云端备份自建配置（可选） / Self-Hosted Cloud Backup Setup

本仓库不包含任何预置 API Key、OAuth Client Secret、WebDAV 密码或签名证书。

### 方式 A：WebDAV / NAS（推荐国内与家用 NAS 用户）
在 App 内进入 **设置 → 备份与恢复 → WebDAV / NAS 零知识加密备份**，填入群晖 DSM / 飞牛 fnOS / Alist / 坚果云的 WebDAV 地址、账号与应用密码，点击 **保存并测试** 即可开始增量加密备份。

### 方式 B：Google Drive `appDataFolder`（个人测试模式免审核）
1. 登录 [Google Cloud Console](https://console.cloud.google.com/)，新建项目并启用 **Google Drive API**。
2. 在 **OAuth 同意屏幕** 选择「外部（External）」，添加作用域 `https://www.googleapis.com/auth/drive.appdata`，并将你的个人 Google 邮箱加入 **测试用户（Test users）**。
3. 查询本地签名证书的 SHA-1 指纹：
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep SHA1
   ```
4. 在 **凭据 → 创建 OAuth 客户端 ID** 中选择 **Android**，填入包名 `com.vaultgallery.app` 与上述 SHA-1。
5. 无需在源码中写入任何密钥，配置生效后在 App **设置 → 备份与恢复** 中授权连接即可。

---

## 项目文档 / Documentation

- 下一代产品需求文档（v2.2 / v2.3 / v3.0 架构与 AI 规范）：[docs/PRD_V3_NEXT_GEN.md](./docs/PRD_V3_NEXT_GEN.md)
- 早期竞品分析与产品基础规划：[docs/PRODUCT_ANALYSIS_AND_PRD.md](./docs/PRODUCT_ANALYSIS_AND_PRD.md)
- 第三方开源依赖与许可证完整清单：[THIRD_PARTY_LICENSES.md](./THIRD_PARTY_LICENSES.md)

---

## 赞助与支持 / Support & Sponsor

**VaultGallery** 基于 GNU GPL-3.0 永久免费开源，**不包含任何广告、内购、功能锁或追踪 SDK**。如果你觉得这款应用帮到了你，欢迎通过以下任意方式支持项目持续维护（如适配最新 Android 版本、跟进 `yt-dlp` 解析器、优化端侧 AI 与硬件解码体验）：

- ⭐ **点亮 Star / 分享推荐**：给仓库点一颗 Star，或推荐给同样注重隐私的朋友；
- 🐛 **提交反馈 / 参与共建**：在 Issues 提交 Bug 报告、功能建议，或发起 Pull Request；
- ☕ **爱发电请作者喝杯咖啡**（支持微信支付 / 支付宝，无需额外注册即可赞助）：

<a href="https://ifdian.net/a/kaelzhang" target="_blank">
  <img src="https://img.shields.io/badge/爱发电%20Afdian-赞助支持%20VaultGallery-946CE6?style=for-the-badge&logo=buymeacoffee&logoColor=white" alt="在爱发电支持 VaultGallery" />
</a>

> 也可以点击本仓库顶部或右侧栏的 **❤️ Sponsor** 按钮直达赞助页：`https://ifdian.net/a/kaelzhang`。所有赞助均完全自愿，感谢每一位支持者！

---

## 法律免责声明与商标声明 / Legal Disclaimer & Trademark Notice

1. **个人与合法用途 / Lawful & Personal Use Only**：  
   本项目仅用于个人隐私媒体加密管理、离线归档、端侧 AI 技术及 Android 音视频/加密工程学习研究。内置媒体下载组件调用开源工具 `yt-dlp`、`aria2c` 与 `FFmpeg`，**用户必须严格遵守所在国家/地区的法律法规、著作权法以及目标平台的服务条款（Terms of Service）**，仅对拥有合法版权或明确授权的内容进行下载与管理。任何因违规使用本软件引发的法律责任均由使用者自行承担，项目作者不承担任何直接或连带责任。
2. **无内容托管 / No Content Hosting**：  
   VaultGallery 为纯本地客户端软件，不提供、不托管、不索引任何第三方音视频内容，亦不包含任何 DRM 绕过机制。
3. **无官方关联与商标声明 / Non-Affiliation & Trademarks**：  
   Android、Google、Google Drive、Google Photos、YouTube、TikTok、X (Twitter)、Douyin、Bilibili、Synology、Seal 等名称均为各自权利人的商标或注册商标。本项目为完全独立编写的开源软件，与上述任何公司、平台或开源项目均无隶属、背书或赞助关系。
4. **按原样提供 / No Warranty**：  
   本软件依据 GNU GPL v3.0 协议“按原样（AS IS）”分发，不附带任何明示或暗示的担保。**请妥善保管主密码**——由于采用零知识客户端加密，忘记主密码将无法恢复已加密的本地或云端数据。

---

## 开源协议 / License

本项目采用 **[GNU General Public License v3.0 (GPL-3.0)](./LICENSE)** 开源发布。  
所有引用的第三方库及其许可证归原作者所有，详情请参阅 [THIRD_PARTY_LICENSES.md](./THIRD_PARTY_LICENSES.md)。
