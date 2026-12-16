# VaultGallery 完整产品需求文档 (PRD v2.0)

> **文档状态**：已落地基线（Source of Truth）  
> **适用版本**：`v1.0.0`（对应源码主干 `main`，已开源发布至 [KaelZhang321/VaultGallery](https://github.com/KaelZhang321/VaultGallery)，协议 **GNU GPL-3.0**）  
> **产品定位**：面向重度视频用户的 Android 原生 **端到端加密私人影库 + 专业影院手势播放器 + 零闪烁竖屏沉浸刷 + 内置 `yt-dlp`/`FFmpeg` 多平台下载器** 一体化应用  
> **技术栈**：Kotlin 2.0 + Jetpack Compose (Material 3) + AndroidX Media3 1.5.1 (ExoPlayer / UI / Session) + Room v4 + DataStore + WorkManager + OkHttp + Play Services Auth + `youtubedl-android` (`yt-dlp` + `FFmpeg`)

---

## 目录

1. [Executive Summary（执行摘要）](#1-executive-summary执行摘要)
2. [竞品分析与差异化定位](#2-竞品分析与差异化定位)
3. [User Experience & Functionality（用户体验与全量功能规范）](#3-user-experience--functionality用户体验与全量功能规范)
4. [Technical Specifications（技术架构与数据规范）](#4-technical-specifications技术架构与数据规范)
5. [Risks, Verification & Roadmap（风险分析、测试验证与演进路线）](#5-risks-verification--roadmap风险分析测试验证与演进路线)

---

## 1. Executive Summary（执行摘要）

### 1.1 Problem Statement（核心痛点）
个人用户在 Android 手机上收集、下载与观看大量私密视频时，长期面临四大割裂痛点：
1. **隐私泄露与系统相册污染**：普通下载器与本地播放器将视频明文存放在公开目录，极易被系统相册索引、社交 App 扫盘或旁人误看；而 Google Photos 隐藏文件夹（Locked Folder）不向第三方开放读取且难以跨工具管理。
2. **传统加密保险箱观影体验粗糙**：现有加密相册（如 Photok、Valv、DroidFS）仅停留在基础播放控件，缺乏专业手势、断点续播、外挂字幕、竖屏沉浸刷、单视频播放偏好记忆等高频能力。
3. **下载与加密管理链路割裂**：用户需先在下载工具（如 Seal）中处理抖音/X/YouTube 等平台风控与 Cookie，再手动查找 `.nomedia` 隐藏目录并二次导入保险箱，步骤繁琐且易遗留明文。
4. **大视频存储焦虑与换机风险**：本地百 GB 级私密视频占满手机空间；换机或卸载时缺乏“不进 Google Photos 公共时间线”的零知识云端备份与按需流播方案。

### 1.2 Proposed Solution（产品方案）
**VaultGallery** 将 **“多平台视频获取 → 自动端到端加密入库 → 沉浸刷片/影院精看 → Google Drive `appDataFolder` 隐秘云备份与流播”** 收敛进同一个零明文 Android 客户端：
- 采用自研 **`VLT1` 64 KiB 分块 AES-256-GCM** 加密格式，实现本地与云端均 **O(1) 随机拖拽、全程零明文落盘播放**；
- 构建 **影库 / 沉浸刷 / 喜欢 / 下载** 四大统一工作区，共享同一套媒体索引与收藏状态；
- 内置 `yt-dlp`（含抖音 PR #17826 与短链补丁）+ `FFmpeg` 引擎、系统分享悬浮快捷下载与 WebView Cookie 登录提取，实现“分享即下载、下完即加密入库”。

### 1.3 Success Criteria（可量化成功指标）

| 指标维度 | 目标值 / 验收标准 | 当前落地状态 |
| :--- | :--- | :--- |
| **零明文落盘率** | 加密导入、内存缩略图解密、本地/云端播放、隐私截帧全链路明文临时文件写入量 `= 0 B` | ✅ 已达成 |
| **本地播放起播与拖拽延迟** | 1080p 本地 `.vlt` 首帧渲染 `≤ 300ms`，进度条 Seek 响应 `≤ 150ms`，沉浸刷切页黑屏闪烁次数 `= 0` | ✅ 已达成 |
| **手势与交互帧率** | 沉浸刷与影院播放器交互帧率 `≥ 60fps`，手势死区 `12dp` / 边缘返回安全区 `24dp` 零误触 | ✅ 已达成 |
| **下载链路闭环率** | 支持抖音（含 `v.douyin.com` 短链）、X（含 NSFW 登录后链接）、YouTube、Bilibili、TikTok；下载完成自动加密入库默认开启（锁屏时支持解锁自动补导入） | ✅ 已达成 |
| **空间释放效率** | 已同步至 Google Drive `appDataFolder` 的本地 `.vlt` 支持一键释空，本地空间占用降低 `≥ 80%`，且 `CLOUD_ONLY` 视频支持 HTTP Range 直接流播（Wi-Fi 首帧 `≤ 3s`） | ✅ 已达成 |
| **工程质量与合规** | Release R8 混淆 + 资源压缩编译 `0 Error / 0 Kotlin Warning`，单元测试 100% 通过，GPL-3.0 与第三方许可证 100% 合规，Git 仓库零密钥泄露 | ✅ 已达成 |

---

## 2. 竞品分析与差异化定位

围绕“隐私加密、云端同步、相册组织、视频播放、视频下载”五个维度，调研 15 款代表性开源 Android 项目：

| 类别 | 代表项目 | 核心长板 | 核心短板 | VaultGallery 吸收与超越点 |
| :--- | :--- | :--- | :--- | :--- |
| **本地加密保险箱** | **Photok** / **Valv** / **LibreVault** / **DroidFS** | AES/ChaCha20 加密、多密码伪装空间、桌面图标伪装 | 无云端自动同步；播放器简陋无手势/续播；无内置下载 | 吸收 **Valv** 伪装空间与 **Photok** 图标伪装，补齐 Media3 专业播放器、沉浸刷与云端流播 |
| **云端 E2EE / 自托管相册** | **Ente Photos** / **Immich** / **LesPas** / **Cryptomator** | 零知识同步、云端空间释放、加密容器 | 需自建服务端或重度转码 HLS；大视频首帧慢或非相册形态 | 基于 `VLT1` 固定步长分块 + Google Drive `appDataFolder` HTTP Range，免服务端、免转码秒开流播 |
| **现代本地相册** | **ReFra** / **Aves** / **Fossify Gallery** | 帧级跳转、雪碧图预览、强标签筛选、极简流畅 | 无加密保护、无私密云备份 | 吸收多维筛选、自定义文件夹、`#标签` 批量编辑与加密雪碧图拖拽预览 |
| **专业开源播放器** | **Next Player** / **mpvKt** | 左亮右音、横滑进度、长按倍速、双指缩放、字幕/音轨/PiP | 明文暴露在系统存储，无隐私与下载闭环 | 全套移植专业手势仲裁状态机、单视频播放偏好记忆、外挂字幕同步与 200% 音频增益 |
| **开源视频下载器** | **Seal** (`JunkFood02/Seal`) | `yt-dlp` + `FFmpeg`、系统分享悬浮快捷下载、Cookie 管理 | 明文下载到系统目录，无加密库与沉浸刷片体验 | 深度融合下载引擎、快捷分享浮窗、WebView/文件 Cookie 提取、抖音修复内核与自动加密入库 |

---

## 3. User Experience & Functionality（用户体验与全量功能规范）

### 3.1 目标用户画像（User Personas）
- **核心用户（重度私密视频收藏与观影者）**：手机私密库中 70%–95% 为短视频与长视频（涵盖 X/抖音/YouTube/Bilibili 下载及个人拍摄），高频使用单手刷片、夜间卧床观影、快速切换横竖屏/倍速、外挂字幕、一键整理加密并防止旁人误触或换机丢数据。

### 3.2 全局信息架构（IA）与页面路由

应用采用 **三态安全门禁（`NEEDS_SETUP` / `LOCKED` / `UNLOCKED`）** + **四大主工作区悬浮玻璃底栏（`FloatingGlassDock`）** + **左上角品牌标题直达设置页** 的极简架构：

```mermaid
flowchart LR
    Launch["桌面入口 (默认/计算器/备忘录/系统工具)"] --> Gate{"VaultGateState"}
    Gate -->|"未初始化"| Setup["SetupRestoreScreen<br/>(新建保险箱 / 云端恢复)"]
    Gate -->|"已锁定"| Lock["LockScreen<br/>(记忆上次登录方式 + 其他方式切换)"]
    Gate -->|"已解锁"| Main["主工作区 (4-Tab 悬浮玻璃底栏)"]

    Main --> Tab1["Tab 1: 影库 (VaultGridScreen)"]
    Main --> Tab2["Tab 2: 沉浸刷 (TikTokFeedScreen)"]
    Main --> Tab3["Tab 3: 喜欢 (FavoritesScreen)"]
    Main --> Tab4["Tab 4: 下载 (DownloadScreen)"]

    Tab1 & Tab3 & Tab4 -->|"点击左上角品牌标题"| Settings["SettingsScreen (安全/外观/云同步/播放/清理)"]
    Tab1 & Tab2 & Tab3 & Tab4 -->|"打开加密/本地视频"| Cinema["MediaViewer / SealMediaViewer<br/>(VaultGestureVideoPlayer)"]
    Tab3 -->|"点击收藏海报"| Tab2
    Tab4 -->|"登录 Cookie"| CookieWeb["CookieWebViewScreen"]
    External["外部 App 分享 (X / 抖音 / 浏览器)"] --> QuickDL["QuickDownloadActivity (透明悬浮下载)"]
    QuickDL -->|"后台下载 + 自动加密入库"| Tab1
```

---

### 3.3 模块一：身份认证、安全门禁与极客隐私保护

#### User Stories & Acceptance Criteria

- **US-1.1 首次初始化与换机恢复（[SetupRestoreScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/SetupRestoreScreen.kt)）**
  - *As a* 新用户或换机用户，*I want to* 设置主密码创建新保险箱，或授权 Google Drive 拉取 `vault_key_header.json` 输入原主密码一键恢复，*so that* 换机零数据丢失。
  - **AC**：
    - 主密码长度校验 `≥ 6` 位，内存字符数组用后立即 `fill('\u0000')` 擦除。
    - 云端恢复支持先检索 `appDataFolder` 中的密钥头，验证原主密码通过后自动拉取 `vault_manifest.vlt` 并还原全部文件夹、标签与收藏结构。

- **US-1.2 聚焦式锁屏页与上次登录方式记忆（[LockScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/LockScreen.kt)）**
  - *As a* 高频解锁用户，*I want to* 锁屏页默认只展示我上一次使用的解锁方式（开启指纹后默认仅显示指纹），并可通过底部「其他登录方式」切换密码，*so that* 界面极简高效且支持伪装密码入口。
  - **AC**：
    - 持久化 `lastUnlockMethod`（`BIOMETRIC` / `PASSWORD`）；未开启生物识别时恒为 `PASSWORD`，开启生物识别且无记录时默认 `BIOMETRIC`。
    - 等待 `settingsLoaded == true` 后再决定是否自动拉起系统 `BiometricPrompt`，杜绝上次用密码登录时误弹指纹框。
    - 指纹模式仅呈现居中发光指纹圆环卡片；密码模式仅呈现密码输入框与解锁按钮。
    - 卡片下方提供「其他登录方式」按钮，弹出 `ModalBottomSheet` 在「指纹 / 面容解锁」与「密码解锁（支持主密码/伪装密码）」间平滑切换；在系统指纹弹窗点击「改用主密码」时自动切回密码模式。

- **US-1.3 可配置后台解锁宽限期（[VaultGalleryApp.kt](../app/src/main/java/com/vaultgallery/app/VaultGalleryApp.kt)）**
  - *As a* 在 X/抖音与 VaultGallery 间频繁切换的用户，*I want to* 在切后台一定时间内返回免重复验证指纹，*so that* 兼顾高频体验与离开后的安全。
  - **AC**：
    - 设置页提供 `立即锁定 / 1分钟 / 5分钟（默认）/ 10分钟 / 30分钟` 五档选择。
    - 采用单调时钟 `SystemClock.elapsedRealtime()` 记录退后台时刻，配合后台定时器与返回前台 `onStart` 双重校验，免疫 Android Doze 休眠偏差。
    - 顶栏手动「锁定」按钮与传感器紧急锁屏（摇一摇 / 翻转）**绕过宽限期立即锁定并清零 RAM VMK**。
    - 调起系统相册选择器 / Google OAuth / 存储权限页时通过 `suppressAutoLock` 避免误锁。

- **US-1.4 多维极客隐私防护（[AppIconDisguiseManager.kt](../app/src/main/java/com/vaultgallery/app/security/AppIconDisguiseManager.kt)、[PanicLockSensorMonitor.kt](../app/src/main/java/com/vaultgallery/app/security/PanicLockSensorMonitor.kt)）**
  - **AC**：
    - **伪装空间（Decoy Vault）**：支持设置独立伪装密码；锁屏输入伪装密码进入独立加密数据库与目录，自动隐藏本地 Seal 扫描结果与下载队列，且不覆写真实空间的 `lastUnlockMethod`。
    - **桌面图标伪装**：通过 4 个 `activity-alias` 动态切换应用图标与名称（`VaultGallery` / `计算器` / `备忘录` / `系统工具`），先启用新别名再禁用旧别名防止桌面入口丢失。
    - **紧急锁屏（Panic Lock）**：支持开启「摇一摇」与「屏幕朝下翻转」加速度计监听，触发后立即锁屏并静音停止播放。
    - **防截屏录屏**：默认开启窗口 `FLAG_SECURE`（可在设置页开关）。

---

### 3.4 模块二：统一影库（Tab 1，[VaultGridScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/VaultGridScreen.kt)）

- **US-2.1 统一媒体聚合与极简视觉层级**
  - **AC**：
    - 加密保险箱（`.vlt`）与本地下载/Seal 隐藏目录（支持多目录扫描、合法前导点媒体识别、过滤未完成残片）统一聚合展示，共享同一套收藏与播放进度。
    - 顶部仅保留精简品牌标题（点击直达设置页）、同步/导入/下载旋转进度指示器（点击弹出详情 BottomSheet，不再单独占一行）、布局切换（宽屏列表 / 2 列大图 / 3 列紧凑）、搜索与锁定按钮。
    - 隐藏冗余总数统计条；「最近观看」横向续播栏作为列表首项，用户上滑浏览全部目录时自然收纳隐藏；Seal 已加载提示条带 `×` 关闭按钮且记住关闭状态直至新文件加入。

- **US-2.2 专业媒体管理、筛选排序与空间释放**
  - **AC**：
    - 支持按关键词（文件名 / `#标签`）实时检索；支持筛选（全部 / 仅视频 / 仅照片 / 收藏 / 未看完 / 仅云端 / 自定义文件夹）与排序（导入时间 / 视频时长 / 文件大小 / 名称）。
    - 宽屏列表卡片清晰呈现封面、视频时长、文件大小、底部观看进度细条、同步状态图标、收藏星标以及 `#标签` 胶囊。
    - 支持长按多选批量操作：批量收藏/取消收藏、移动到自定义文件夹、批量编辑 `#标签`、重命名、批量导出明文、批量删除、将 Seal 明文一键加密导入保险箱（可选删原文件）。
    - 同步详情与管理入口支持一键释放全部 `SYNCED` 本地密文为 `CLOUD_ONLY`。

- **US-2.3 主题与可读性适配（[Theme.kt](../app/src/main/java/com/vaultgallery/app/ui/theme/Theme.kt)）**
  - **AC**：支持 `跟随系统 / 浅色模式 / 深色模式` 三态切换，所有页面（含设置页与弹窗）使用统一语义色板 `VaultExtendedColors`，保证深浅模式下高对比度可读性。

---

### 3.5 模块三：零闪烁竖屏沉浸刷（Tab 2，[TikTokFeedScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/TikTokFeedScreen.kt)）

- **US-3.1 零闪烁、不拉伸、单共享引擎极速刷片**
  - **AC**：
    - 全页仅维护一个可复用 `ExoPlayer` 实例，搭配 Media3 `PlayerView`（`res/layout/tiktok_texture_player_view.xml`，`surface_type="texture_view"`）消除 `SurfaceView` 穿透黑闪。
    - 视频层在收到 `onRenderedFirstFrame()` 且 `videoSize` 有效后以 110ms 淡入（`alpha 0 → 1`），切换瞬间由等比例封面图无缝承接。
    - 默认 `RESIZE_MODE_FIT` 完整显示原始比例不拉伸；可在调校面板切换「全屏裁切铺满（`RESIZE_MODE_ZOOM`）」。

- **US-3.2 纯享手势与无冗余控制栏**
  - **AC**：
    - **单击屏幕**：切换清屏纯享模式，隐藏右侧操作栏、底部元数据/进度条以及底部全局 `FloatingGlassDock`，**清屏状态下仍可流畅上下滑切换视频**；再次单击恢复。
    - **双击屏幕**：弹出弹性红心动画并标记喜欢；**长按屏幕**：触发临时倍速（默认 2.0x）并震动反馈，松手即恢复常驻倍速。
    - 取消顶部重复菜单，所有功能收敛至右侧悬浮栏（喜欢、顺序/随机、调校/片源 Sheet、声音/静音、一键入库、进入影院播放器、快速锁定）。
    - 调校 BottomSheet 支持：片源筛选（全部 / 加密库 / Seal / 喜欢）、顺序循环 / 随机循环（支持重洗）、常驻倍速（`0.75x–2.0x`）、播完自动下划下一条（关则单条循环）、全屏裁切铺满、清屏纯享切换。

- **US-3.3 音频可靠性与全视频可拖拽进度条**
  - **AC**：
    - 每次切集前执行 `stop()` + `clearMediaItems()` 彻底重置 `DefaultAudioSink` / `AudioTrack`，禁用 Android 15 音频硬件卸载（`AUDIO_OFFLOAD_MODE_DISABLED`），绑定 `MediaSession` 并在 `MainActivity` 固定 `STREAM_MUSIC` 音量通道；取消静音时若系统媒体音量为 0 自动拉起系统音量条；无音轨视频明确显示「无音轨」标签。
    - 注入开启 `setConstantBitrateSeekingEnabled(true)` 与 `setConstantBitrateSeekingAlwaysEnabled(true)` 的 `DefaultExtractorsFactory`，并配合 `MediaMetadataRetriever` 异步时长兜底探测，保证无索引/分片下载视频均可流畅拖拽。
    - 采用 40dp 触控区自定义 `TikTokScrubBar`：拖拽期间保持容器宽高恒定（元数据通过 `alpha` 淡出不跳动）、主动消费横向手势防 `VerticalPager` 抢夺、拖拽中与 Seek 后 350ms 暂停轮询防回弹、同步弹出居中雪碧图帧预览与大字时间戳 HUD。

---

### 3.6 模块四：喜欢海报墙（Tab 3，[FavoritesScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/FavoritesScreen.kt)）

- **US-4.1 TikTok 主页风格收藏海报墙**
  - **AC**：
    - 顶部展示最新喜欢视频的磨砂渐变 Hero Banner、收藏总数以及「顺序刷喜欢 / 随机刷喜欢」快捷入口。
    - 下方为 3 列 `3:4` 竖版海报墙，展示时长与来源标识；点击任意海报直接跳转 Tab 2（沉浸刷）并精准定位到该条视频起播；支持菜单打开影院播放器或取消喜欢。

---

### 3.7 模块五：内置全能下载器与快捷分享下载（Tab 4，[DownloadScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/DownloadScreen.kt) & [QuickDownloadActivity.kt](../app/src/main/java/com/vaultgallery/app/download/QuickDownloadActivity.kt)）

- **US-5.1 多平台视频解析、预览与自动加密入库（[VaultDownloadManager.kt](../app/src/main/java/com/vaultgallery/app/download/VaultDownloadManager.kt)）**
  - **AC**：
    - 内置 `yt-dlp`（集成抖音 PR #17826 `ttwid/uifid/x-secsdk-web-signature` 与 `DouyinShortIE` `v.douyin.com` 短链补丁）+ `FFmpeg` 无损封装 MP4。
    - 升级覆盖安装时通过版本戳 `syncBundledYtDlpIfNeeded()` 自动替换设备上残留的旧版 `yt-dlp`；支持 `_NIGHTLY` 在线更新与高级弹窗一键「恢复抖音修复内核」。
    - 支持「解析预览」获取封面、标题、作者、时长及可选分辨率/预估体积；支持画质预设（最高画质 / 1080p / 720p / 仅音频）。
    - **默认自动加密导入影库**（`downloadAutoEncrypt = true`）：保险箱已解锁时下载完立即加密入库并删除明文；锁屏后台下载完成时写入 `pendingAutoEncryptPaths`，下次解锁自动静默加密入库。
    - 下载任务队列持久化于 Room `download_tasks` 表，配合 `VaultDownloadService` 前台服务与通知栏进度条，支持最多 2 路并发、取消、重试、清空已完成与直接播放。

- **US-5.2 系统分享悬浮快捷下载（[QuickDownloadActivity.kt](../app/src/main/java/com/vaultgallery/app/download/QuickDownloadActivity.kt)）**
  - **AC**：
    - 注册 `ACTION_SEND`（`text/plain`、`text/*`）与 `ACTION_VIEW`（`video/*`、`audio/*`），在 X / 抖音 / YouTube / 浏览器中点分享即可弹出半透明底部卡片，无需离开源 App。
    - 完整扫描 `EXTRA_TEXT`（`CharSequence`）、`EXTRA_HTML_TEXT`、`EXTRA_SUBJECT`、`EXTRA_TITLE`、`ClipData` 及自定义 Extra；覆写 `onNewIntent()` 适配 `singleInstance`。
    - `UrlExtractor` 采用纯正向 ASCII URL 正则（规避 Android ICU `IGNORE_CASE` 对 `\u017F`/`\u212A` 折叠截断 `s`/`k` 的陷阱），自动清理不可见 Unicode 控制符与 `&amp;`，并在含多个链接时过滤裸根域名、优先命中 `/status/`、`/video/`、`v.douyin.com/` 等媒体链接。
    - 若源 App 仅传出根域名，获焦时自动尝试从剪贴板补全完整链接，并提供一键粘贴与拦截提示。

- **US-5.3 全功能 Cookie 与高级网络同步（[CookieWebViewScreen.kt](../app/src/main/java/com/vaultgallery/app/ui/screens/CookieWebViewScreen.kt)、[WebViewCookieExtractor.kt](../app/src/main/java/com/vaultgallery/app/download/WebViewCookieExtractor.kt)）**
  - **AC**：
    - 内置全屏 `WebView`（显式 `MATCH_PARENT` 修复 SPA 高度坍塌、自动剔除 `; wv)` 与 `Version/4.0 ` UA 标识），内置 X / 抖音 / YouTube / Bilibili / TikTok 快捷入口。
    - 融合 WebView SQLite 与实时 `CookieManager.getCookie()`（兼容 Android 14/15 加密 SQLite），保留 `#HttpOnly_` 前缀、自动为 `.x.com` 补齐 `auth_token`/`ct0` 以适配 `api.x.com` 鉴权，并支持多站点合并保存不互相覆盖。
    - 高级配置支持：`cookies.txt` 文件选择器一键导入、HTTP/SOCKS 代理、自定义 User-Agent、强制 IPv4（`-4`）、并发分片数（1/2/4/8）、下载归档去重（`--download-archive`）、自定义 `yt-dlp` 参数、清空全部 Cookie 与一键清理 `Seal/tmp` 残片。

---

### 3.8 模块六：专业影院手势播放器（[VaultGestureVideoPlayer.kt](../app/src/main/java/com/vaultgallery/app/ui/player/VaultGestureVideoPlayer.kt)）

#### 手势仲裁规范（单周期互斥状态机）

| 手势操作 | 触发区域 | 行为定义 | 反馈与安全边界 |
| :--- | :--- | :--- | :--- |
| **单击屏幕** | 画面区域 | 切换顶/底控制栏显隐（3 秒自动隐藏） | 200ms 柔和淡入淡出 |
| **左/中/右双击** | 左 35% / 中 30% / 右 35% | 快退 / 播放暂停 / 快进（步长可配 `5s/10s/15s`，连击累加） | 涟漪 + 累计秒数动画 |
| **长按画面** | 非边缘区域（`> 300ms`） | 临时倍速（可配 `1.5x/2.0x/2.5x/3.0x`），松手立即恢复 | 顶部胶囊 + 触觉震动 |
| **左侧上下滑** | 左半区（避开边缘 `24dp`） | 调节应用内窗口亮度（0%–100%，退出自动恢复系统亮度） | 亮度进度 HUD |
| **右侧上下滑** | 右半区（避开边缘 `24dp`） | 调节系统媒体音量（`STREAM_MUSIC` 0%–100%） | 音量进度 HUD |
| **横向滑动** | 全屏（避开边缘 `24dp`） | 按视频时长动态映射精度拖拽时间轴，松手提交 Seek | 居中时间戳 + 加密雪碧图预览帧 |
| **双指捏合** | 全屏 | 1.0x–4.0x 无级缩放与单指平移 | 顶部倍率提示 |

#### 核心专业能力 AC
- **默认竖屏与单视频记忆**：所有视频默认竖屏进入；按单视频维度持久化记忆横竖屏方向、画面比例（适应 / 裁切填充 / 拉伸）与播放倍速；横屏时按返回键先退回竖屏。
- **断点续播与队列切换**：自动持久化 `lastPositionMs` 与 `lastPlayedAt`（距片尾 `< 3s` 自动归零），支持续播提示与「从头播放」；支持播放队列弹窗与上/下一个切换。
- **外挂字幕与时间轴同步**：通过 `DefaultMediaSourceFactory` + `SubtitleRoutingDataSourceFactory` 挂载本地 `.srt / .vtt / .ass` 外挂字幕，支持 `±0.1s / ±0.5s` 实时偏移微调及字体大小/颜色/背景/描边定制。
- **音频、定时与实用工具**：多音轨切换、`LoudnessEnhancer` 100%–200% 音量增益、睡眠定时（`15/30/60 分钟 / 播完本片`）、解码模式（自动 / 硬解优先 / 扩展软解兜底）、画中画（PiP）、手势防误触锁、隐私加密截帧（内存直接加密存入保险箱）、`MediaSession` 蓝牙/线控切歌暂停与耳机拔出自动暂停。

---

### 3.9 模块七：Google Drive `appDataFolder` 隐藏备份与密文流播

- **授权最小化**：通过 Google Play Services `AuthorizationClient` 仅申请 `https://www.googleapis.com/auth/drive.appdata`，不写入任何 Client Secret，密文对 Google Photos 不可见。
- **高可靠同步**：纯 OkHttp 实现 Google Drive v3 REST API，支持大视频 2 MiB 分片断点续传、Wi-Fi 仅限策略与 `WorkManager` 后台自动备份。
- **云端密文直播**：`VaultRemoteRangeDataSource` 按 `VLT1` 固定偏移公式 `32 + chunkIndex * (65536 + 16)` 发起 HTTP `Range` 请求边下边解，搭配本地密文 LRU 缓存池（`EncryptedChunkCache`，上限可在设置页配置并支持一键清空），遇 HTTP `401` 自动静默刷新 Token 重试。

---

### 3.10 Non-Goals（明确产品边界）
- 不提供公共云相册分享、外链分发或任何明文云端预览服务。
- 不内置任何第三方统计埋点、广告 SDK 或远程崩溃上报。
- 不托管、不索引任何第三方音视频内容，不包含任何 DRM 绕过机制。
- 不做重度移动端视频剪辑、滤镜或有损转码。

---

## 4. Technical Specifications（技术架构与数据规范）

### 4.1 总体技术架构

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose + Material 3)"]
        Lock["LockScreen / SetupRestoreScreen"]
        Tabs["VaultGrid / TikTokFeed / Favorites / Download"]
        PlayerUI["VaultGestureVideoPlayer (Cinema)"]
        Tools["Settings / CookieWebView / QuickDownloadActivity"]
    end

    subgraph VM["State & Orchestration"]
        ViewModel["VaultViewModel (Unified StateFlows)"]
        AppLife["VaultGalleryApp (ProcessLifecycle + Grace Timer)"]
    end

    subgraph Domain["Core Engines"]
        Crypto["ChunkedAesGcmCrypto (VLT1 AES-256-GCM)<br/>VaultKeyManager (PBKDF2 + Android Keystore)<br/>VaultSession (RAM VMK)"]
        Media["VaultEncryptedDataSource (Local O(1))<br/>VaultRemoteRangeDataSource (Cloud Range + LRU)<br/>VaultEncryptedImageFetcher (Coil RAM-only)<br/>VideoSpritePreviewManager"]
        DL["VaultDownloadManager (yt-dlp + FFmpeg)<br/>VaultDownloadService (FGS)<br/>WebViewCookieExtractor"]
        Cloud["GoogleDriveAuthManager + GoogleDriveClient<br/>VaultSyncManager + CloudBackupWorker"]
        Sec["AppIconDisguiseManager + PanicLockSensorMonitor"]
    end

    subgraph Storage["Persistence Layer"]
        Room["Room DB v4 (vault_media, vault_folders,<br/>download_tasks, local_media_meta)"]
        DS["DataStore Preferences"]
        FS["Encrypted .vlt / .thumb / .spr<br/>+ .nomedia Hidden Dir"]
    end

    UI --> ViewModel
    ViewModel --> Crypto & Media & DL & Cloud & Sec
    AppLife --> Crypto
    Crypto & Media & DL & Cloud --> Room & DS & FS
```

### 4.2 `VLT1` 端到端加密协议规范

| 层级 | 算法与参数 | 安全保障 |
| :--- | :--- | :--- |
| **主密钥信封（`vault_key_header.json`）** | `PBKDF2WithHmacSHA256`（210,000 次迭代，32B 随机 Salt）派生 KEK，AES-256-GCM 包裹 256-bit 随机 VMK | 改密仅重包 VMK，无需重加密存量 GB 级视频 |
| **生物识别门控** | Android Keystore 硬件密钥（`BIOMETRIC_STRONG`）包裹 VMK | 每次生物识别解锁须通过硬件强验证 |
| **单文件加密格式（`VLT1`）** | 32B 固定文件头（Magic `VLT1` + Version + ChunkSize `65536` + BaseNonce `12B` + PlaintextLength `8B`）+ 连续认证密文块（每块 `≤ 64 KiB` + `16B` GCM Tag） | 每文件通过 `HMAC-SHA256(VMK, baseNonce)` 派生独立 FileKey；每块派生独立 Nonce 并绑定 `chunkIndex` 与 `isFinal` 到 GCM AAD，防篡改、防乱序、防截断，同时支持 `offset = 32 + chunkIndex * 65552` 的 O(1) 随机 Seek |

### 4.3 数据库 Schema（Room v4）与云端清单

- **`vault_media`**（主媒体库）：`id`, `originalName`, `mimeType`, `mediaType`, `sizeBytes`, `durationMs`, `width`, `height`, `createdAt`, `importedAt`, `sha256`, `syncStatus`, `driveMediaFileId`, `driveThumbFileId`, `isDeleted`, `lastError`, `lastPositionMs`, `lastPlayedAt`, `isFavorite`, `folderId`, `tags`, `driveSpriteFileId`。索引：`sha256`, `importedAt`, `folderId`。
- **`vault_folders`**（自定义文件夹）：`id`, `name`, `createdAt`。
- **`download_tasks`**（持久化下载任务队列）：`id`, `url`, `title`, `qualityKey`, `formatId`, `autoEncrypt`, `statusName`, `progress`, `statusLine`, `outputFilePath`, `encryptedIntoVault`, `errorMessage`, `createdAt`。
- **`local_media_meta`**（本地 Seal 媒体时长/分辨率异步缓存）：`path`, `sizeBytes`, `lastModified`, `durationMs`, `width`, `height`。
- **迁移策略**：显式维护 `MIGRATION_1_2`、`MIGRATION_2_3`、`MIGRATION_3_4`，无损升级。
- **云端清单（`CloudManifest v2`）**：加密存储为 `vault_manifest.vlt`，完整同步 `folders` 与每条媒体的收藏、文件夹、标签、封面与雪碧图 ID，向下兼容 v1。

### 4.4 安全、开源合规与发布要求
- **许可证**：因集成 `io.github.junkfood02.youtubedl-android`（GPL-3.0），项目整体采用 **GNU GPL v3.0**（[LICENSE](../LICENSE)），并在 [THIRD_PARTY_LICENSES.md](../THIRD_PARTY_LICENSES.md) 中逐项声明全部开源依赖及许可证（含内置 `The Unlicense` 公有领域 `yt-dlp` 补丁包）。
- **零密钥入库**：`.gitignore` 严格排除 `local.properties`、`*.jks`、`*.keystore`、`client_secret*.json`、`google-services.json`、`*cookies*.txt` 及构建产物。
- **构建与打包**：`compileSdk = 35` / `minSdk = 26` / `targetSdk = 35`，`arm64-v8a`，Release 开启 `isMinifyEnabled = true` 与 `isShrinkResources = true`（[proguard-rules.pro](../app/proguard-rules.pro) 保活 Kotlinx Serialization、Media3、Room 与 `youtubedl-android`）。

---

## 5. Risks, Verification & Roadmap（风险分析、测试验证与演进路线）

### 5.1 关键技术风险与已落地缓解措施

| 风险点 | 潜在影响 | 已实施缓解策略 |
| :--- | :--- | :--- |
| **Android 14/15 WebView SQLite Cookie 加密** | 仅读 SQLite 数据库会丢失登录态，导致 X/抖音下载失败 | `WebViewCookieExtractor` 融合 SQLite 与 `CookieManager.getCookie()`，保留 `#HttpOnly_`、补齐 `.x.com` 子域 Cookie 并支持 `cookies.txt` 导入 |
| **Android ICU 正则 Unicode 大小写折叠** | `[^\u0080-\uFFFF]` + `IGNORE_CASE` 会把 `ſ`/`K` 折叠至 `s`/`k`，截断 `/status/` 链接 | `UrlExtractor` 采用纯正向 ASCII URL 字符集且不使用 `IGNORE_CASE`，并增加专项回归测试 |
| **Media3 单播放器切集音频卡死 / 无索引视频不可拖拽** | 沉浸刷偶发无声或部分下载视频进度条无法拖动 | 切集前执行 `stop()` + `clearMediaItems()`，禁用音频卸载、挂载 `MediaSession`、启用 `DefaultExtractorsFactory` CBR 拖拽并配备 40dp 防跳动自定义进度条与异步时长兜底 |
| **`youtubedl-android` 覆盖安装不刷新旧内核** | 老用户升级 APK 后仍运行旧版 `yt-dlp`，抖音持续报错 | `VaultDownloadManager.syncBundledYtDlpIfNeeded()` 校验版本戳并在初始化前自动替换旧二进制，同时提供一键「恢复抖音修复内核」 |
| **MP4 `moov` 在尾部 / OAuth Token 1 小时过期** | 云端流播 RTT 增多或长播途中 401 中断 | `VaultRemoteRangeDataSource` 按块缓存并拦截 `401` 自动静默刷新 Token 重试 |
| **主密码遗忘不可恢复** | 零知识架构下无法找回密文数据 | 在创建流程与 README 醒目提示妥善备份主密码，支持安全改密无需重加密文件 |

### 5.2 自动化单元测试覆盖（9 个测试套件）

| 测试文件 | 覆盖核心模块 |
| :--- | :--- |
| `ChunkedAesGcmCryptoTest` | `VLT1` 加解密往返、随机分块 O(1) 解密、防篡改/防截断校验 |
| `EncryptedChunkCacheTest` | 云端密文 LRU 缓存命中、淘汰与容量上限控制 |
| `BackgroundGracePolicyTest` | 后台宽限期策略（立即/1/5/10/30 分钟及边界耗时） |
| `LockMethodPolicyTest` | 上次登录方式记忆、未开启指纹强制回退密码、键值解析 |
| `PanicGestureDetectorTest` | 摇一摇 / 屏幕朝下翻转紧急锁屏判定阈值与防抖 |
| `SealFileFilterTest` | Seal 目录合法媒体识别（含前导点文件）与残片过滤 |
| `UrlExtractorTest` | 抖音无空格中文口令、X 不可见字符、根域名过滤与 `s`/`k` 字符完整性 |
| `WebViewCookieExtractorTest` | Netscape `#HttpOnly_` / BOM / CRLF / 浮点过期解析、多端合并、`.x.com` 镜像与 SRT/VTT 字幕偏移 |
| `TikTokScrubTest` | 沉浸刷进度条拖拽比例与边界时间戳计算 |

### 5.3 迭代里程碑与后续演进（Roadmap）

- **✅ v1.0（已发布）**：VLT1 分块加密、PBKDF2 信封密钥、生物识别、Media3 零明文播放、Coil 内存解密、Google Drive `appDataFolder` 分片续传与换机恢复。
- **✅ v1.1（已发布）**：专业影院手势播放器（全套互斥手势、断点续播、倍速/比例/横竖屏单视频记忆、隐私截帧、手势锁、多维筛选排序、一键释放空间）。
- **✅ v1.2（已发布）**：云端 HTTP Range 密文直播 + LRU 密文缓存、自定义加密文件夹与 `#标签` 同步（`CloudManifest v2`）、外挂字幕挂载与时间轴同步、雪碧图预览、音频增益与睡眠定时。
- **✅ v2.0（当前已发布基线）**：4-Tab 统一架构（影库 / 零闪烁沉浸刷 / 喜欢海报墙 / 内置 `yt-dlp`+`FFmpeg` 下载器）、系统分享悬浮快捷下载、抖音 PR #17826 内核内置、WebView + `cookies.txt` 双路 Cookie 管理、下载自动加密入库、伪装空间（Decoy Vault）、4 套桌面图标伪装、摇一摇/翻转紧急锁屏、可配置后台宽限期、聚焦式记忆登录页、深浅双主题与 GPL-3.0 开源合规发布。
- **🔮 v2.1+ 可选演进方向**：
  1. **多云后端扩展**：在 Google Drive `appDataFolder` 之外新增 WebDAV / S3 / OneDrive 可选密文同步后端。
  2. **本地局域网 Wi-Fi 传输**：支持电脑浏览器扫码加密直传大视频至手机保险箱。
  3. **多图/图文帖下载支持**：扩展 X / 抖音图文（Slides）批量下载并打包入库。
  4. **Media3 FFmpeg 软件解码扩展包（可选构建变体）**：针对 AC3 / DTS / 非标封装提供额外音视频解码兜底。
