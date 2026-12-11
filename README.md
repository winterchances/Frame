# 一帧（Frame）

本仓库保留原版网页原型，并在 `native-android` 分支维护 Kotlin 原生 Android 视频播放器。

## 分支

- `main`：原始 HTML/CSS/JavaScript 网页原型。
- `native-android`：Kotlin + Jetpack Compose 原生 Android 应用。

## 当前技术方案

- Kotlin、Jetpack Compose。
- SQLiteOpenHelper（数据库版本 19），不是 Room。
- AndroidX Media3，用于本地视频播放与媒体会话。
- Storage Access Framework（SAF）管理本地视频 URI 与持久化读取授权。
- 应用私有存储保存缩略图和自定义封面。
- JSON 手动备份/恢复；Android 系统自动备份通过 XML 规则排除应用数据。

## 构建

工作流：`.github/workflows/android-native.yml`。

该工作流仅支持手动触发（`workflow_dispatch`），构建签名 Release APK，并上传 `Frame-native-release` artifact。它不会因向分支推送提交而自动构建 APK。

## 数据安全约定

- 移出片库不删除视频记录及其关联的播放记录、随记、影评和评分。
- 删除本地视频、移出片库和删除记录是不同操作。
- 普通元数据更新不得覆盖片库可见状态或文件删除状态；这些状态通过专门的数据更新方法管理。
- 更换片源保留原视频记录 ID 与关联数据。
- 手动 JSON 备份/恢复与 Android 系统自动备份相互独立。
