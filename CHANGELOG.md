# 更新日志 (Changelog)

本项目所有主要版本的变更记录均记录于此文件。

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
