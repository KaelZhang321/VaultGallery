# VaultGallery（视频优先隐私加密相册）竞品分析与产品需求文档 (PRD)

> **版本**：v1.1 规划文档  
> **定位**：面向个人重度视频用户的端到端加密隐私相册保险箱（Android 原生）  
> **技术基座**：Kotlin + Jetpack Compose + Material 3 + Media3 ExoPlayer + VLT1 分块 AES-256-GCM + Google Drive `appDataFolder`

---

## 第一部分：GitHub 同类开源产品全景分析

围绕“**隐私加密保险箱 + 云端同步 + 相册组织 + 视频播放体验**”四个维度，对 GitHub 上最具代表性的 14 款开源 Android 项目进行了横向调研。

### 1. 竞品分类与核心能力矩阵

| 类别 | 项目（GitHub） | 核心技术栈 | 加密与云端机制 | 视频播放与交互亮点 | 短板 / 局限性 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **本地加密保险箱** | **Photok** (`leonlatsch/Photok`) | Kotlin / Android Views | 本地 AES-256，内存解密；仅支持手动导出备份包 | 支持基础相册分组、生物识别解锁、隐藏桌面图标 | 无云端自动同步；视频播放器基础，缺少专业手势与倍速 |
| **本地加密保险箱** | **Valv** (`Arctosoft/Valv-Android`) | Java/Kotlin | 本地 ChaCha20 + PBKDF2-SHA512；**零权限**；支持**多密码独立保险箱** | 支持记住视频播放进度（含旋转恢复）、文件夹与文件备注 | 无自动云备份；无专业播放器手势；界面偏工具风 |
| **本地加密保险箱** | **LibreVault** (`TeamLibreVault/LibreVault`) | Kotlin + Compose (M3) | Android Keystore + 生物识别 | 现代 Material 3 界面 | 偏早期项目，无云端同步与进阶视频控制 |
| **加密文件系统** | **DroidFS** (`hardcore-sushi/DroidFS`) | Kotlin / gocryptfs | 挂载虚拟加密卷（兼容 gocryptfs / CryFS）；内置相机直拍加密 | 内置防落盘媒体查看器，不写明文缓存 | 本质是文件管理器，缺乏相册流/视频缩略图管理与播放器手势 |
| **云端 E2EE 相册** | **Ente Photos** (`ente-io/ente`) | Flutter + Go 服务端 | 全开源零知识 E2EE；支持加密隐藏空间与多端同步 | **加密 HLS 流式视频播放**；支持双击 ±5s、长按 2x 倍速 | 需依赖 Ente 服务或自建服务端；移动端流式转码受视频时长与算力限制 |
| **自托管相册** | **Immich** (`immich-app/immich`) | Flutter + TypeScript | 自建服务器备份（非客户端零知识 E2EE） | 极速时间轴、服务端转码流播、丝滑缩略图预览 | 需要自建 NAS/服务器，无端到端客户端加密 |
| **云盘加密容器** | **Cryptomator** (`cryptomator/android`) | Kotlin / Java | 客户端加密同步到 Google Drive / OneDrive / WebDAV | 跨平台加密协议成熟、安全性经过审计 | 非相册形态，视频浏览体验弱，无缩略图墙与手势播放器 |
| **创意云备份相册** | **CloudGallery** (`AKS-Labs/CloudGallery`) | Kotlin + Compose | 借用 Telegram Bot 免费存储；本地 Keystore 加密凭证 | 极简 Material 3 同步体验 | 依赖 Telegram 通道（有单文件大小限制与风控），非端到端密文视频流播 |
| **现代开源相册** | **ReFra** (`IacobIonut01/ReFra`) | Kotlin + Compose (M3) | 无加密（纯本地相册） | **Media3 ExoPlayer 帧级跳转**、动态胶片条预览、触觉反馈、投屏 | 无隐私加密与云端私密备份 |
| **现代开源相册** | **Aves** (`deckerst/aves`) | Flutter + Kotlin | 无加密（纯本地隐私无遥测） | 极强的**标签/筛选/元数据检索**、支持 360° 全景视频与多格式 | 无端到端加密与云同步 |
| **现代开源相册** | **Fossify Gallery** (`FossifyOrg/Gallery`) | Kotlin / Views | 仅隐藏目录/应用锁（非文件加密） | 轻量、响应极快、可无缝调用外部播放器 | 内部视频播放能力弱，无加密保护 |
| **云同步开源相册** | **LesPas** (`scubajeff/lespas`) | Kotlin | Nextcloud 远端相册双向同步 | 远端视频直接流播 + 本地空间释放机制 | 强绑定 Nextcloud，无端到端客户端加密 |
| **开源视频播放器** | **Next Player** (`anilbeesetti/nextplayer`) | **Kotlin + Compose + Media3** | 无加密（本地/SMB/WebDAV 播放器） | **移动端视频交互标杆**：左亮度/右音量、横滑精准进度、双指缩放、画面锁屏、比例切换、FFmpeg 解码扩展、PiP | 纯播放器，无隐私加密保险箱与云端备份 |
| **开源视频播放器** | **mpvKt** (`abdallahmehiz/mpvKt`) | Kotlin + Compose + `libmpv` | 无加密 | 桌面级格式通吃、极致渲染画质、复杂字幕、全套滑动手势 | `libmpv` 接入加密流较复杂，APK 体积较大 |

---

### 2. 核心产品洞察（针对“视频文件居多”场景）

综合以上 14 款开源项目，市场存在一个非常清晰的产品空白：

1. **加密保险箱不懂视频体验**：`Photok`、`Valv`、`DroidFS` 的核心精力在加解密与隐藏，视频播放大多停留在基础 `VideoView` 或简陋控件，**缺少亮度/音量手势、长按倍速、双击快进退、断点续播、锁屏防误触、上下滑切换视频**等高频刚需。
2. **专业播放器不懂隐私与云同步**：`Next Player`、`mpvKt` 拥有极致的观影手感，但文件明文暴露在系统存储中，会被系统相册和第三方 App 扫描。
3. **云端 E2EE 相册处理大视频成本高**：`Ente` 为了解决大视频不能边下边播的问题，必须额外在客户端或桌面端生成加密 HLS 分片；而 `VaultGallery` 已采用 **64 KiB 固定步长分块 AES-256-GCM（`VLT1` 格式）**，天然具备 **O(1) 字节偏移映射能力**——不仅本地播放零明文落盘，未来还可直接配合 **Google Drive HTTP Range 请求实现云端密文秒开流播**，完全无需转码！

**结论**：`VaultGallery` 的最优整合方向是——**“Next Player 级的 Media3 专业手势播放器 + Aves/Valv 级的视频效率管理 + VLT1 零明文分块加密与 Google Drive 隐藏云流播”**。且 `Next Player`、`ReFra` 与 `VaultGallery` 同为 **Kotlin + Jetpack Compose + Media3 ExoPlayer** 技术栈，设计模式可以 100% 原生融合。

---

## 第二部分：VaultGallery（Video-First）产品需求文档 (PRD)

### 1. Executive Summary（执行摘要）

- **Problem Statement（核心痛点）**：个人在手机中管理大量私密视频时，面临“本地明文易泄露、Google Photos 隐藏文件夹无法被第三方读取或跨工具管理、传统加密保险箱视频播放体验简陋（无手势/无续播/大视频占满手机空间）”三大痛点。
- **Proposed Solution（产品方案）**：基于已落地的 `VaultGallery`（VLT1 分块 AES-256-GCM + Google Drive `appDataFolder`），将其升级为**视频优先（Video-First）的端到端加密私人影库**——集成全套专业播放器手势、快捷操作、断点续播、智能分类与空间释放，并支持云端密文按需 HTTP Range 流式解密播放。
- **Success Criteria（可量化成功指标）**：
  1. **零明文落盘率 = 100%**：视频导入、缩略图渲染、任意进度拖拽播放、云端流播全链路不向闪存写入任何未加密临时文件。
  2. **本地加密视频首帧起播延迟 ≤ 300ms**（1080p MP4），**拖拽 Seek 响应延迟 ≤ 150ms**。
  3. **单手手势误触率低、操作帧率 ≥ 60fps**：亮度/音量/进度滑动手势识别死区清晰，不与 Android 系统边缘返回手势冲突。
  4. **空间释放效率**：已同步至 Google Drive 的视频支持一键清理本地密文，单机存储占用降低 **≥ 80%**，同时保留毫秒级网格缩略图浏览体验。
  5. **云端大视频流播起播（v1.2）**：在 Wi-Fi 下点击 `CLOUD_ONLY` 加密视频，无需等待完整下载即可在 **≤ 3 秒内**开始解密播放。

---

### 2. User Experience & Functionality（用户体验与功能设计）

#### 2.1 目标用户画像（User Persona）
- **核心用户**：开发者/个人自用者，隐私库中 **70%–90% 为视频文件**（包含数秒短视频至数十分钟、数百 MB/GB 的长视频），习惯单手或夜间卧床观看，重视流畅拖拽、倍速筛选、快速切视频、防误触以及换机数据不丢失。

#### 2.2 核心功能一：专业级加密视频播放与手势系统（借鉴 Next Player + ReFra + Ente）

##### 完整手势映射规范

| 手势操作 | 触发区域 | 功能行为 | 视觉与触觉反馈 |
| :--- | :--- | :--- | :--- |
| **单击屏幕** | 全屏任意区域 | 切换顶/底控制栏显隐（3 秒无操作自动隐藏） | 柔和淡入淡出（200ms） |
| **左侧双击** | 屏幕左 35% | 快退 `10s`（支持设置 `5s / 10s / 15s`），连续点击自动累加（`-10s → -20s → -30s`） | 左侧半透明涟漪 + `-10s` 图标动画 |
| **右侧双击** | 屏幕右 35% | 快进 `10s`（连续点击累加 `+10s → +20s`） | 右侧半透明涟漪 + `+10s` 图标动画 |
| **中部双击** | 屏幕中 30% | 播放 / 暂停切换 | 居中播放/暂停图标脉冲 |
| **长按屏幕** | 任意非边缘区域 | 临时开启 **2.0x 倍速播放**（可配 `1.5x / 2.0x / 2.5x / 3.0x`），松手立即恢复原倍速 | 顶部胶囊提示 `2.0x >>` + 轻触震动（`HapticFeedback`） |
| **左侧上下滑动** | 屏幕左半区（避开左边缘 24dp） | 调节**应用内窗口亮度**（0%–100%，不污染系统全局亮度） | 左侧/居中亮度进度 HUD |
| **右侧上下滑动** | 屏幕右半区（避开右边缘 24dp） | 调节**媒体音量**（0%–100%，支持静音） | 右侧/居中音量进度 HUD |
| **任意区域左右滑动** | 全屏（避开左右边缘 24dp） | 高精度拖拽时间轴（滑动距离按视频时长动态映射灵敏度：短视频精细、长视频平滑） | 居中大字显示 `04:12 / 18:30 (+00:25)`，松手提交 Seek |
| **双指捏合缩放** | 全屏 | 画面无级缩放（`1.0x – 4.0x`）并支持放大后单指平移查看细节 | 顶部显示缩放倍率 `1.8x` |
| **上下轻扫切视频（可选模式）** | 播放页（关闭手势锁时，可切换为“沉浸流模式”） | 类似短视频流快速切换上/下一个视频 | 平滑竖向翻页过渡 |

##### User Stories 与 Acceptance Criteria

- **Story 1（沉浸观影与全手势操控）**：作为重度视频用户，我希望在播放加密视频时仅靠单手手势就能完成亮度、音量、精准进度拖拽、双击快进退和长按 2x 倍速，从而获得媲美专业播放器的观影体验。
  - **AC**：
    - 所有手势统一由自定义 `PlayerGestureOverlay` 仲裁，同一手势周期内互斥（锁定为横滑进度、左亮度、右音量、长按倍速或双指缩放之一），不发生并发冲突。
    - 屏幕左右边缘 `24dp` 留作系统返回手势安全区，手势触发死区为 `12dp`。
    - 亮度调节仅修改 `Activity.window.attributes.screenBrightness`，退出播放页自动恢复 `BRIGHTNESS_OVERRIDE_NONE`。
    - 长按超过 `300ms` 触发临时倍速并震动提示，手指抬起 `≤ 50ms` 内恢复原倍速。

- **Story 2（防误触与快捷控制栏）**：作为夜间/卧床观影用户，我希望一键锁定屏幕手势、自由切换横竖屏与画面比例、切换倍速和循环模式，避免误触退出或画面裁切不适。
  - **AC**：
    - 播放页提供 **手势锁按钮**：开启后屏蔽除“点击浮现解锁按钮”之外的所有手势与菜单；再次点击解锁按钮恢复。
    - 提供 **一键强制横竖屏切换按钮**，支持忽略系统旋转锁；同时提供“按视频原始宽高比自动横屏”默认选项（宽 > 高时横屏全屏）。
    - 提供 **倍速快捷切换**（`0.5x / 0.75x / 1.0x / 1.25x / 1.5x / 2.0x / 3.0x`）、**画面比例切换**（适应 / 填充裁切 / 拉伸）、**单曲循环 / 顺序连播切换**。
    - 提供 **隐私视频截图按钮**：直接截取当前帧在内存中加密保存为 `.vlt` 图片存入保险箱，不写入系统相册。

- **Story 3（断点续播与连续切换）**：作为管理大量长视频的用户，我希望退出再进入视频时自动从上次观看位置继续播放，并能快捷切换上一个/下一个视频。
  - **AC**：
    - 播放退出、切换视频或锁屏时，自动将当前 `lastPositionMs` 持久化至 Room 数据库；若距离片尾 `< 3 秒` 或播放完成，自动重置为 `0`。
    - 再次打开该视频时自动 `seekTo(lastPositionMs)` 并弹出轻提示 `已续播至 12:34`（附 `从头播放` 快捷点击）。
    - 控制栏提供 `上一个 / 下一个` 切换按钮（也可开启横向滑动切换列表中的相邻视频）。

#### 2.3 核心功能二：视频优先的库管理与快捷操作（借鉴 Aves + Valv）

- **Story 4（高效筛选、排序与分类）**：作为拥有数百个视频的用户，我希望按视频时长、体积大小、收藏状态、观看进度和自定义标签/文件夹快速定位目标视频。
  - **AC**：
    - 顶部提供快捷筛选与排序菜单：
      - 筛选：`全部`、`仅视频`、`仅照片`、`收藏`、`未看完`、`仅本地`、`仅云端`。
      - 排序：`导入时间（新→旧 / 旧→新）`、`视频时长（长→短 / 短→长）`、`文件大小（大→小）`、`名称`。
    - 支持创建自定义加密文件夹/标签（元数据加密保存在 `vault_manifest.vlt` 中，随 Google Drive 跨设备同步）。
    - 网格卡片角标清晰展示：视频时长、文件大小（可选显示）、收藏星标、观看进度细条（底部 2dp 进度条，类似 YouTube/Next Player！）、云端同步状态图标。

- **Story 5（视频多帧预览与快捷操作）**：作为想快速确认某个视频内容的用户，我希望不用点开完整视频就能预览关键画面，并能通过快捷菜单完成高频操作。
  - **AC**：
    - 导入视频时可选抽取 4 帧关键画面拼成轻量加密雪碧图（`.spr`，约 40–80 KB），在网格中**长按预览**或在播放器进度条拖拽时展示**缩略图预览浮窗**。
    - 网格中提供 **一键释放空间** 快捷入口：自动汇总所有 `SYNCED` 状态的本地加密文件总大小，一键清理本地 `.vlt` 转为 `CLOUD_ONLY`，瞬间释放手机存储。
    - **紧急隐藏 / 快速锁屏（Panic Lock）**：支持在播放页/主界面顶栏一键秒锁，且可选开启“翻转手机屏幕朝下 / 摇一摇立即锁定并静音”。

#### 2.4 核心功能三：云端大视频流式解密播放（VLT1 架构独有优势）

- **Story 6（云端密文秒开流播，免完整下载）**：作为把大视频仅留云端以节省手机空间的用户，我希望点击 `CLOUD_ONLY` 视频即可直接流式解密播放并支持拖拽进度条，而不是干等几百 MB 全部下载完成。
  - **AC**：
    - 实现 `VaultRemoteRangeDataSource`：利用 Google Drive v3 `GET /files/{id}?alt=media` 的 `Range: bytes=start-end` 请求头，直接按 `VLT1` 固定偏移公式 `32 + chunkIndex * 65552` 拉取所需加密块并实时解密喂给 ExoPlayer。
    - 配合本地加密分块缓存（LRU 上限默认 1 GB，可配置），已缓冲过的分块二次拖拽零网络请求，所有缓存块均保持原始密文形态（无明文落盘）。
    - 保留“完整下载到本地离线保存”按钮，满足无网离线观看需求。

#### 2.5 Non-Goals（明确不做的边界）
- 不做公共社交分享、链接外发或云端明文预览（严格坚守端到端个人隐私边界）。
- 不做完整系统相册替代（不扫描全机公开目录，保持零多余存储权限的极简保险箱形态）。
- 不做客户端重度视频剪辑/转码（避免发热、耗电与包体膨胀）。
- 不引入第三方统计、崩溃上报 SDK 或广告组件。

---

### 3. Technical Specifications（技术架构与升级设计）

#### 3.1 系统数据流架构（本地 + 云端双引擎零明文流播）

```mermaid
flowchart TD
    UI["Compose 播放页 (MediaViewerScreen)"] --> Gesture["PlayerGestureOverlay (手势仲裁与 HUD)"]
    UI --> Exo["Media3 ExoPlayer"]
    Exo --> Router["VaultDataSourceRouter"]
    Router -->|"本地已存在 .vlt"| LocalDS["VaultEncryptedDataSource (RandomAccessFile O(1) 分块解密)"]
    Router -->|"仅云端 CLOUD_ONLY"| RemoteDS["VaultRemoteRangeDataSource (Drive HTTP Range + 密文 LRU 缓存)"]
    LocalDS --> Crypto["ChunkedAesGcmCrypto (VLT1 / 64 KiB AES-256-GCM)"]
    RemoteDS --> Crypto
    RemoteDS --> DriveAPI["Google Drive v3 REST API (appDataFolder)"]
    Crypto --> Session["VaultSession (RAM VMK / 切后台立即清零)"]
    UI --> Room["Room DB (断点续播 / 收藏 / 文件夹 / 同步状态)"]
```

#### 3.2 手势仲裁状态机设计（防误触核心）
为避免亮度/音量/进度/缩放/系统返回互相打架，自定义 Compose `Modifier.pointerInput` 遵循严格的**单周期锁定状态机**：
1. `IDLE`：等待触摸按下；若初始 `x < 24.dp` 或 `x > width - 24.dp`，直接放行给系统边缘返回手势。
2. `LONG_PRESS_SPEED`：单指静止超过 `300ms` 且位移 `< 12.dp` → 进入临时倍速（`player.setPlaybackSpeed(2.0f)`），直至 `ACTION_UP` 恢复。
3. `HORIZONTAL_SEEK`：单指位移超过 `12.dp` 且 `|dx| > |dy| * 1.25` → 锁定水平进度拖拽，禁用垂直响应，按 `deltaSeconds = (dx / width) * seekSpanSeconds` 实时更新 HUD，松手执行一次 `player.seekTo()`。
4. `VERTICAL_BRIGHTNESS` / `VERTICAL_VOLUME`：单指位移超过 `12.dp` 且 `|dy| >= |dx| * 1.25` → 左半区锁亮度、右半区锁音量，禁用水平响应。
5. `PINCH_ZOOM`：检测到 2 根手指 → 立即取消其他单指手势，进入缩放/平移模式。

#### 3.3 数据库与云端清单 Schema 升级（v1 → v2）
- **`VaultMediaEntity` 新增字段**（Room Migration `1 -> 2`）：
  - `lastPositionMs: Long = 0L`（断点续播进度）
  - `isFavorite: Boolean = false`（收藏标记）
  - `folderId: String? = null`（所属文件夹 ID）
  - `tags: String = ""`（逗号分隔或 JSON 标签）
  - `driveSpriteFileId: String? = null`（可选多帧预览雪碧图云端 ID）
- **新增 `VaultFolderEntity`**：`id`, `name`, `createdAt`, `sortOrder`。
- **`CloudManifest` 升级为 `version = 2`**（向后兼容 v1 反序列化默认值），同步收藏、文件夹与标签结构，换机完整还原分类。

#### 3.4 视频格式兼容增强策略
- Media3 ExoPlayer 默认已覆盖绝大多数主流手机视频（H.264 / H.265 HEVC / VP9 / AV1 / MP4 / MKV / WebM / AAC / Opus）。
- 若个人视频库存在老旧或非标音视频编码（如 AC3 / E-AC3 / DTS / FLAC / FLV / MPEG-2），可按需引入开源 **Jellyfin/NextPlayer 预编译 Media3 FFmpeg 音频/视频解码扩展（`NextLib`）**，开启 `EXTENSION_RENDERER_MODE_ON` 作为硬件解码兜底，保持零外部播放器泄露风险。

---

### 4. Risks & Phased Roadmap（风险与分阶段落地计划）

#### 4.1 主要技术风险与缓解措施

| 风险点 | 影响 | 缓解策略 |
| :--- | :--- | :--- |
| **MP4 `moov` 元数据位于文件尾部** | 云端 HTTP Range 流播时，ExoPlayer 需先跳到文件末尾再跳回开头，增加 1 次 Range 请求 | `VaultRemoteRangeDataSource` 对单次 Range 预读放大到 `256 KiB`（4 个 VLT1 块）并缓存首尾块，减少 RTT 往返；导入时可选提示/保留原文件无损结构。 |
| **Google OAuth Access Token 1 小时过期** | 长时间流播云端大视频中途可能遇到 HTTP `401` | `VaultRemoteRangeDataSource` 拦截 `401` 后调用 `GoogleDriveAuthManager.getAccessTokenSilently()` 静默刷新 Token 并自动重试当前分块请求。 |
| **视频多帧雪碧图增加导入耗时** | 批量导入几十个大视频时抽帧偏慢 | 导入主流程仅抽 1 张封面（保证秒级完成），雪碧图改为低优先级后台 `WorkManager` 异步生成。 |
| **紧急锁屏/后台锁屏与播放冲突** | 切后台或熄屏时忘记暂停视频，导致声音继续播或资源泄漏 | `VaultSession.lock()` 触发时，播放页 `DisposableEffect` 立即释放 `ExoPlayer` 并清空 `PlayerView` 表面帧。 |

#### 4.2 分阶段迭代路线图

- **✅ v1.0 MVP（已完成并编译通过）**
  - VLT1 分块 AES-256-GCM 加密、PBKDF2 信封密钥、Android Keystore 生物识别、Media3 零明文视频播放、Coil 内存解密图片、Google Drive `appDataFolder` 分片续传与换机恢复。
- **🎯 v1.1 视频播放体验与快捷操作核心升级（下一阶段最高优先级）**
  1. 自研 Compose 播放器控制层 `PlayerGestureOverlay`：左亮度 / 右音量 / 横滑精准进度 / 双击 ±10s / 长按 2x 倍速 / 双指缩放 / 画面比例切换 / 手势防误触锁 / 一键横竖屏切换。
  2. 断点续播（Room 持久化 `lastPositionMs` + 卡片底部观看进度细条）+ 单曲循环 / 列表连播 / 上下视频快捷切换。
  3. 视频专项筛选与排序（按时长、大小、收藏、未看完、仅云端）+ 网格卡片长按快捷操作 + 一键释放本地空间。
  4. 隐私加密截帧（视频画面直接加密存回保险箱）。
- **🚀 v1.2 云端大视频流播与组织增强**
  1. `VaultRemoteRangeDataSource`（`CLOUD_ONLY` 视频直接 HTTP Range 分块解密流播 + 本地密文 LRU 缓存池，点击秒开免完整下载）。
  2. 自定义加密文件夹 / 标签体系与 `CloudManifest v2` 同步。
  3. 后台异步生成加密视频雪碧图，支持进度条拖拽预览帧。
- **🔒 v2.0 极客隐私与全格式兼容**
  1. 可选集成 Media3 FFmpeg 解码扩展（覆盖 AC3/DTS/非标 MKV）。
  2. 伪装密码多保险箱（Decoy Vault，参考 `Valv`：输入伪装密码进入一个无害的空/常规保险箱）。
  3. 摇一摇/翻转手机紧急锁屏 + 图标伪装（如伪装为计算器/笔记图标，参考 `Photok`）。
