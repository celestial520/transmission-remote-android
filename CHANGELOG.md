# 更新日志 (Changelog)

本项目所有主要版本的变更记录均记录于此文件。

## [v1.0.9] - 2026-12-12

### 新增功能
- **应用内直接下载更新与进度条**：
  - 新增流式下载器 [ApkDownloader.kt](app/src/main/java/com/transmission/remote/core/network/ApkDownloader.kt)，在「关于」页面点击「应用内下载」即可直接在 App 内下载最新 APK，实时展示进度条、百分比与已下载/总大小，并支持随时取消。
  - 配置 `FileProvider`（[file_paths.xml](app/src/main/res/xml/file_paths.xml)）与 `REQUEST_INSTALL_PACKAGES` 权限适配（[AndroidManifest.xml](app/src/main/AndroidManifest.xml)），下载完成后自动调起系统安装器（并在首次需要时引导开启「安装未知应用」权限），同时保留「浏览器打开」备用选项。
- 新增 [ApkDownloaderTest.kt](app/src/test/java/com/transmission/remote/core/network/ApkDownloaderTest.kt) 单元测试验证流式下载进度与文件完整性。

## [v1.0.8] - 2026-12-12

### 调整
- GitHub 仓库名称调整为 `transmission-android`。
- 同步更新「关于」页面仓库地址与手动检查更新接口 URL 至 `celestial520/transmission-android`。

## [v1.0.7] - 2026-12-12

### 新增功能
- **关于页面与手动检查更新**：
  - 在「选项」底部新增 **关于** 入口（[AboutScreen.kt](app/src/main/java/com/transmission/remote/ui/screens/AboutScreen.kt)），展示应用名称、当前版本号（`BuildConfig.VERSION_NAME` / `VERSION_CODE`）、开源协议及 GitHub 仓库入口。
  - 新增 **检查更新** 按钮（[UpdateChecker.kt](app/src/main/java/com/transmission/remote/core/network/UpdateChecker.kt)）：仅支持手动点击检查，不后台自动弹出或静默更新；发现新版本时展示更新日志、安装包体积，并提供一键下载 `Transmission-release.apk` 或打开 Release 页面。
- 补充 [UpdateCheckerTest.kt](app/src/test/java/com/transmission/remote/core/network/UpdateCheckerTest.kt) 单元测试覆盖语义化版本比较与 Release JSON 解析。

## [v1.0.6] - 2026-12-12

### 闪退修复与诊断增强
- **修复打开侧边栏后返回桌面再打开应用闪退（`NetworkOnMainThreadException` 与抽屉返回生命周期冲突）**：
  - 将 `MainViewModel.onForegroundChanged()` 切回前台时的 `rpc.evictIdleConnections()` 移至 `startPolling` 的 `Dispatchers.IO` 协程中执行，彻底消除主线程关闭 HTTPS/TCP Socket 导致的 `NetworkOnMainThreadException`。
  - 移除 `AndroidManifest.xml` 中的 `enableOnBackInvokedCallback="true"`，在 `MainScreen` 增加安全 `BackHandler` 与抽屉开合协程异常保护，并将 `MainDrawer` 排序箭头动画合并为单一状态，避免 Android 14/15 预测性返回与 `ModalNavigationDrawer` 后台/前台切换冲突。
- **新增闪退堆栈持久捕获**：
  - 在 `TransmissionApp` 注册全局未捕获异常处理器，发生异常时自动落盘并在下次启动时导入到「运行日志」中，方便一键查看和导出堆栈。

## [v1.0.5] - 2026-12-12

### Bug 修复与稳定性加固
- **修复切换夜间模式闪退的问题**：
  - `AndroidManifest.xml` 为 `MainActivity` 增加 `configChanges="uiMode|orientation|screenSize|screenLayout|smallestScreenSize"`，避免切换系统深色模式或旋转屏幕时重建 Activity 引发异常。
  - 优化 `Theme.kt`：移除根组件上触发全树高并发重组的 `ColorScheme` 逐帧颜色动画，改为安全直切主题方案并保留局部平滑动效；为 Android 12+ `dynamicDarkColorScheme` / `dynamicLightColorScheme` 增加异常兜底（兼容定制 ROM 资源异常）；安全解包 `Activity` 窗口再设置状态栏/导航栏图标明暗；抽屉夜间模式图标切换改用轻量的 `Crossfade`。
  - 完善 `proguard-rules.pro` 混淆规则，明确保留序列化模型、备份数据结构及 `WorkManager` 后台 Worker 类。
- **消除其它潜在闪退点**：
  - 修复种子详情页 `TrackersTab` 与 `PeersTab` 在服务端返回重复地址/ID 时 `LazyColumn` 重复 Key 崩溃问题；为主列表及目录管理列表补充去重保护。
  - 限制添加本地 `.torrent` 文件读取上限（10 MB）并补充错误提示；为日志分享补充无可用分享应用的异常捕获。

### 功能体验优化
- **添加/移动种子保存目录支持点击文件夹图标选择**：
  - 点击「保存目录」输入框左侧的文件夹图标，即可弹出 **服务器保存目录选择器**，展示服务端默认目录、常用预设目录以及当前已有种子使用的所有目录及其可用空间，并支持在弹窗内直接新增路径并选定。

## [v1.0.4] - 2026-12-12

### 新增功能与签名固定
- **账号与设置备份 / 导入恢复**：
  - 在「选项」页面新增 **导出配置备份** 与 **导入配置恢复**（支持保存/读取 `.json` 文件，也支持一键复制/从剪贴板导入）。
  - 备份涵盖所有服务器配置（名称、地址、端口、HTTPS、账号密码、默认目录）以及全部应用设置（主题、色板、更新间隔、排序、目录列表、通知与浮动按钮开关）。
  - 导入时支持先预览备份内容，并可选择 **完全覆盖恢复** 或 **仅合并服务器（保留当前设置）**。
- **永久固定发布签名**：接入持久化正式签名证书，从 `v1.0.4` 起后续所有新版本均支持直接覆盖升级、保留全部本地数据。

## [v1.0.3] - 2026-12-11

### 问题修复与稳定性增强
- **修复切后台再切回应用报错的问题**：
  - `MainActivity` 与 `MainViewModel` 接入前后台生命周期感知（`onStart` / `onStop`）：应用退至后台时自动暂停轮询，避免系统冻结后台网络导致误报连接错误；切回前台时自动清理失效连接池（`evictIdleConnections`）并立即刷新恢复。
  - 修复 `TransmissionRpcClient` 重试次数不足问题：将 `executeRpc` 重试次数从 2 次提升至 3 次，并在捕获网络异常时自动清理过期连接，避免「失效 Socket 断线 + 409 Session-Id 过期」叠加时直接报错。
  - 修复协程 `CancellationException` 被 `catch (Exception)` 误捕获为连接错误并弹出红条提示的问题，以及修改主题/排序/保存目录时意外反复取消并重启轮询任务的问题。
  - 为 `fetchAll` 添加 `Mutex` 串行保护，防止手动刷新与定时轮询并发竞态。
  - JSON 解析启用 `coerceInputValues = true`，兼容部分 Transmission 服务端返回的 `null` 字段（如 `labels`、`creator`、`comment`）。
- 补充单元测试覆盖「连接断开 + 409 Session 恢复」与 `null` 字段容错场景。

## [v1.0.2] - 2026-12-11

### 外观与图标
- 采用 **W01 极简白底红灰方案** 重新制作自适应矢量图标（[ic_launcher_background.xml](app/src/main/res/drawable/ic_launcher_background.xml)、[ic_launcher_foreground.xml](app/src/main/res/drawable/ic_launcher_foreground.xml)）：纯净微渐变白底搭配亮红 `T` 横杆与深炭灰连体下载箭头，适配桌面圆角矩形（Squircle）及 Android 13+ 单色主题图标。

### 构建与发布
- 版本号升级至 `1.0.2`（`versionCode = 3`）。
- 构建工作流（[build-release.yml](.github/workflows/build-release.yml)）新增固定签名密钥（GitHub Secrets：`SIGNING_KEYSTORE_BASE64` 等）支持，并统一正式版 APK 产物命名为 `Transmission-release.apk`。

---

## [v1.0.1] - 2026-12-11

### 名称与图标调整
- 将应用显示名称由 `Transmission Remote` 简化为 **`Transmission`**。
- 首次改版仿 One UI / ColorOS 风格的圆角矩形自适应图标并支持单色主题层（`monochrome`）。
- 完善 [README.md](README.md) 中的 Releases 下载说明。
- 版本号升级至 `1.0.1`（`versionCode = 2`）。

---

## [v1.0.0] - 2026-12-11

### 首次发布
- 基于 **Kotlin + Jetpack Compose + Material 3** 构建的 Transmission Android 远程控制客户端，遵循 Google Edge-to-Edge、MVVM 与单向数据流规范。
- **多服务器管理**：支持 HTTP/HTTPS、自签名证书信任、Basic Auth 认证、实时连接测试及侧边栏下拉切换。
- **种子列表与 10 种排序**：支持队列顺序、`Activity`、添加日期、最后活动、名称、进度、大小、`State`、剩余时间、分享率（升降序切换）、状态过滤、实时搜索、长按多选批量操作及服务器可用空间显示。
- **标签查看与管理**：支持侧边栏标签筛选、独立标签浏览器（查看各标签数量/体积/活动数与任务预览）以及种子详情标签编辑。
- **默认保存目录选择**：同步 `download-dir`、查询各目录 `free-space` 剩余空间、管理常用保存目录并在添加或移动种子时下拉选择。
- **限速设置**：顶栏一键切换备用限速（龟速模式），支持全局限速、备用限速计划时段及单种限速与优先级调节。
- **运行日志**：记录 RPC 通信、连接与通知事件，支持按级别过滤、搜索、详情展开、复制、分享与清空。
- **选项与主题**：支持更新间隔自定义、种子完成后台通知（WorkManager）、添加种子浮动按钮显示开关、自动模式 / 白天模式 / 夜间模式切换、Material You 动态取色与 5 套内置色板及流畅转场动画。
- **开源与 CI/CD**：添加 MIT 开源协议（[LICENSE](LICENSE)）与 GitHub Actions 自动测试、打包、签名及 Release 发布工作流。
