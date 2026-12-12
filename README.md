# Transmission (Android)

遵循 Google Material 3 / Jetpack Compose 标准开发的 Transmission 远程管理客户端（Kotlin + MVVM + Edge-to-Edge + Dynamic Color）。

## 下载安装

前往本仓库右侧的 **[Releases](https://github.com/celestial520/transmission-android/releases)** 页面下载最新构建的 APK（`Transmission-release.apk` 或 `app-debug.apk`）直接安装到 Android 8.0+ 设备。

## 核心功能

- **多服务器管理**：支持 HTTP / HTTPS、自签名证书信任（内网 NAS）、Basic Auth 认证、实时连接测试及侧边栏下拉快速切换。
- **种子列表与 10 种排序**：
  - 支持队列顺序、`Activity`、添加日期、最后活动、名称、进度、大小、`State`、剩余时间、分享率（支持升序/降序切换）。
  - 顶部状态筛选（全部 / 下载中 / 做种中 / 活动中 / 已暂停 / 已完成 / 错误）、实时搜索、下拉刷新、长按多选批量操作。
  - 侧边栏底部实时显示服务器**可用空间**。
- **标签查看与管理**：
  - 侧边栏快速按标签或「未标签」筛选。
  - 独立「标签查看」页面：展示每个标签的任务数量、总大小、活动数，支持展开预览任务列表及一键跳转筛选。
  - 种子卡片点击标签快速筛选，种子详情支持增删标签。
- **默认保存目录选择**：
  - 同步 Transmission 服务端 `download-dir`，调用 `free-space` 实时查询各目录剩余空间，支持管理常用保存目录并在添加种子/迁移目录时直接下拉选择。
- **限速设置**：
  - 顶栏一键开关备用限速（龟速模式），快速限速面板与完整限速设置页支持全局下载/上传上限、备用限速值及按星期/时段自动计划。
  - 种子详情页支持单种限速与带宽优先级调节。
- **运行日志**：
  - 记录 RPC 通信、连接状态、通知事件与错误详情，支持按级别（RPC / 信息 / 警告 / 错误）过滤、关键词搜索、复制、分享与清空。
- **选项与通知**：
  - 更新间隔自定义、种子完成后台通知（WorkManager + Android 13+ 通知权限适配）、显示/隐藏「添加种子」浮动按钮、高级选项（未完成目录、做种率、Peer 端口、UPnP、加密、DHT/PEX/LPD/uTP、队列限制）。
- **外观与流畅动画**：
  - 支持 **自动模式（跟随系统）/ 白天模式 / 夜间模式** 平滑切换。
  - 支持 Android 12+ **Material You 动态取色** 及 5 套内置主题色板（海蓝青、极光紫、珊瑚红、森林绿、琥珀金）。
  - 采用 Material Emphasized 缓动页面转场、`LazyColumn` 弹簧物理排序动画、`AnimatedContent` / `AnimatedVisibility`、可滑动详情页签。

## 本地构建

使用 **Android Studio Ladybug (2024.2+)** 或更高版本打开本目录，等待 Gradle Sync 完成后即可直接运行或打包 APK；也可通过 GitHub Actions 自动测试、编译并发布 Release。

## 历史更新

完整版本变更记录请查看 **[CHANGELOG.md](CHANGELOG.md)** 或前往 **[Releases](https://github.com/celestial520/transmission-android/releases)** 页面：

- **v1.0.8**：仓库名称更新为 `transmission-android`，同步更新「关于」页面仓库地址与手动检查更新接口。
- **v1.0.7**：在「选项」中新增 **关于** 页面，展示当前版本号与 **手动检查更新** 按钮（从 GitHub Releases 检查并支持直接下载安装包）。
- **v1.0.6**：修复切出后台（含打开侧边栏返回桌面）再切回应用时因主线程关闭连接池及抽屉预测性返回导致的闪退，并新增崩溃堆栈自动捕获至运行日志。
- **v1.0.5**：修复切换夜间模式闪退及列表重复 Key/ProGuard 等潜在崩溃问题；添加/移动种子时点击保存目录左侧文件夹图标可弹出文件夹选择器并查看剩余空间。
- **v1.0.4**：新增所有服务器账号与设置的一键备份导出 / 导入恢复（支持 `.json` 文件与剪贴板），并启用永久固定签名以支持后续直接覆盖升级。
- **v1.0.3**：修复登录/连接后切出后台再切回报错、协程取消误报、JSON `null` 字段容错及重连握手机制。
- **v1.0.2**：更换为 W01 纯白极简红灰 TR 自适应矢量图标；构建工作流支持固定签名密钥 Secrets，正式包更名为 `Transmission-release.apk`。
- **v1.0.1**：应用名称简改为 `Transmission`；初版 One UI 风格图标改版并支持单色主题层。
- **v1.0.0**：首次开源发布，包含 10 种排序、标签查看、默认保存目录选择、限速设置、运行日志、自动/白天/夜间模式与 Material You 动态配色。

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
