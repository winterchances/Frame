# 一帧工程质量台账

- 核验日期：2026-12-11
- 仓库：`winterchances/Frame`
- 核验基线：`native-android` @ `d71a277bea7de0b9ad224197d3782e09d7e9075e`（本次仅更新文档）
- 说明：本台账记录可由当前仓库文件、提交、PR 和 Actions 运行记录复核的事实。代码存在、测试存在、CI 通过和真机验证是不同证据等级，不互相替代。

## 1. 当前分支与交付状态

| 项目 | 当前核验结果 | 状态 |
|---|---|---|
| 原生 Android 开发线 | `native-android`，HEAD 为 `d71a277` | 已确认 |
| 默认分支 | `main`，保留网页原型；与原生分支历史分叉 | 已确认，不应把 main 当作 Android 当前代码 |
| 数据库 | `SQLiteOpenHelper`，版本 19，不是 Room | 已确认 |
| 最近提交 | 新增元数据状态回归测试，并清理导入诊断日志 | 已提交 |
| PR #7 | 替换片源保留记录，已合并到原生开发线 | 已确认 |
| PR #8 | Android 自动备份排除，已合并到原生开发线 | 已确认 |
| 其他历史 PR | 本轮不据此台账推断 #2–#6 的逐项合并状态 | 未在本轮逐项复核 |
| PR #1 | 仍是未合并的旧 Draft PR，目标为 native-android；其描述中的 CI/交付状态已过时 | 待整理，不应直接合并 |
| 其他分支 | 存在多个旧 fix、feature、backup 分支及重复/近似分支 | 待分类；本轮未删除任何分支 |

## 2. 自动化测试与 CI

当前 `app/src/test/java/com/frame/cinema` 下有 4 个测试文件，共 **53 个 `@Test`**：

| 测试文件 | 测试数 | 主要覆盖 |
|---|---:|---|
| `VideoStoreIntegrationTest.kt` | 32 | 数据库迁移、导入恢复、播放进度、记录关联、事务回滚、替换片源的数据保留、文件身份基础规则 |
| `ReviewDataIntegrityTest.kt` | 14 | 记录 owner 校验、备份 schema、资源共享引用、封面原子写入、符号链接安全、缓存清理 |
| `RecordSearchAndSortingTest.kt` | 5 | 详情字段搜索、隐藏记录备份、记录时间排序 |
| `VideoCardTitleFallbackTest.kt` | 2 | 中英文标题回退 |

证据与限制：

- 最新测试运行：Actions run #126，提交 `d71a277`，结论 `success`。该次运行由本台账文档提交触发，测试工作流成功。
- 前一轮应用代码提交 `e1b9d98` 的测试 run #125 也成功；本次 `d71a277` 仅变更文档，没有 Kotlin、资源或构建配置变更。
- 测试工作流只执行 JVM/Robolectric 单元测试；当前工作流没有 Android Lint、静态分析、设备端 instrumentation 或真实 SAF 提供方测试步骤。
- Release 工作流 `.github/workflows/android-native.yml` 仅支持手动 `workflow_dispatch`，不随 push 自动构建。
- 最近一次 Release APK 构建：run #464，提交 `499cdb5`，成功并上传 `Frame-native-release` artifact（约 13.76 MB，核验时未过期）。
- run #464 对应应用代码提交 `e1b9d98` 之前的提交 `499cdb5`。其后 `e1b9d98` 的测试 run #125 成功；`d71a277` 是纯文档提交，未改变 APK 输入。因此不把文档提交误列为需要重新构建 APK 的代码变更；当前仍没有 `e1b9d98` 精确 SHA 的 Release APK 构建证据。
- 历史 run #119 在提交 `9e068ad` 上因 Kotlin 编译错误失败；后续提交 `55f4389` 修正了循环标签，run #120 单元测试和 run #463 Release 构建均成功。历史失败已由后续成功运行覆盖，但仍应保留失败记录，不能只报成功。

## 3. 已有工程成果（当前原生分支可见）

### 数据完整性与备份恢复

- 数据完整性审计分支 `fix/audit-data-integrity` 的基线提交 `5bd8e91` 是当前 `native-android` 的祖先；当前分支包含该审计成果及其后续提交。
- 已有测试覆盖备份恢复关联记录和辅助数据、无效数据拒绝、替换失败回滚、旧版备份缺少 `reviews` 数组时的兼容、未来 schema 版本拒绝、资源去重和共享封面引用。
- 关键测试包括 `replaceAllRestoresLinkedRecordsAndAuxiliaryLibraryData`、`failedReplaceAllRollsBackAndKeepsPreviousLibraryData`、`legacyBackupsWithoutReviewsArrayRemainValid`。
- 手动 JSON 导入/导出仍是应用功能；视频二进制文件不包含在 JSON 备份中，需依赖设备上的原始文件及持久化 URI 授权。
- 自动备份排除 PR #8 已合并。当前 Manifest 仍为 `allowBackup=true`，同时引用旧版和 Android 12+ 规则文件；规则排除了应用私有文件、数据库、偏好设置和设备保护存储等域。该配置已做源码核对，尚无 Android 系统云备份/设备迁移的真机验证。

### 播放进度与状态一致性

- 已有测试覆盖进度保存/清零、播放完成、重开数据库恢复、旧播放快照不能覆盖新状态、旧 URI 的异步快照不能更新同 ID 的新视频，以及后台待写入观看时长刷新。
- 最新提交 `e1b9d98` 新增 `metadataUpdateCannotOverwriteNewerLibraryAndFileDeletionState`，验证旧元数据快照不能覆盖更新后的移出片库和本地文件删除状态。
- 当前状态：自动化测试覆盖较多；没有真机强制结束、进程回收、系统权限撤销等完整生命周期验收记录。

### 替换片源与文件身份识别

- 替换片源功能 PR #7 已合并。数据层测试验证原视频 ID、随记、影评、观看时长、评分、分类、详情和封面引用保留，并更新新片源的时长/进度。
- 当前代码通过 SAF 文档 ID 比较 URI；在可继续检查的情况下，也实现了通过文件描述符 `fstat` 的 device/inode 比较底层文件身份。
- **功能状态：已解决，用户设备实测反馈通过。**用户反馈：替换为视频 B、移动其文件夹并重新扫描后，片库没有再次出现重复的 B 条目。该反馈是实际设备使用证据；本台账不再把此问题列为待修复缺陷。
- **回归测试状态：可加强，但不是当前功能故障。**现有测试 `documentIdentityRequiresMatchingProviderAuthority` 和 `folderImportPrefersExistingLibraryRecordWhenDuplicateRowsShareDocument` 未证明两个不同 URI 实际打开同一底层文件并命中 inode 比较路径。后续若改动文件身份识别/扫描逻辑，可补充真实文件描述符身份测试，验证同一文件被复用、不同文件不误判。
- 替换片源测试目前主要验证 VideoStore 数据层；真实文件选择器、持久化授权、真实文件移动后重新扫描的端到端场景，缺少设备级自动化证据，但用户已反馈该具体场景在设备上正常。

### 文件与缓存安全

- 已有符号链接测试覆盖临时缓存清理、缩略图目录、影评封面目录，验证清理/恢复不会沿符号链接误删外部文件。
- 已有测试覆盖影片缩略图和随记/影评封面共享引用时的保留规则。
- 当前证据来自 JVM 测试；不同 Android 文件系统、OEM 环境和真实存储权限场景仍需设备验证。

## 4. 已确认的文档不一致

- `docs/DATA_INTEGRITY_AUDIT.md` 仍写着“35 项 JVM 测试”，当前四个测试文件实际有 53 个 `@Test`。
- 该审计文档还写着修复仅保留在 `fix/audit-data-integrity`、尚未合并；Git 历史比较显示该分支基线已进入当前 `native-android`。这段交付状态已过时。
- `README.md` 与 `docs/MIGRATION_AUDIT.md` 对原生分支、SQLiteOpenHelper v19、手动 JSON 备份和手动 Release 工作流的描述，与当前源码基本一致。
- `docs/NATIVE_PORTING_CHECKLIST.md` 是原版迁移验收基准，不应把清单存在误认为所有视觉/交互项目均已完成。

## 5. 当前待验证项（不是重复安排已完成的审计）

| 优先级 | 待验证项 | 原因 / 完成标准 |
|---|---|---|
| P1（建议） | 跨 URI 同一底层文件身份自动化回归测试 | 作为文件身份/扫描逻辑未来变更时的防回归保护；不是当前已复现缺陷 |
| P1 | Release APK 构建证据 | 最近成功 APK 构建为 run #464（提交 `499cdb5`）；当前 `d71a277` 为纯文档提交，应用代码未变。下一次应用代码变更应在对应代码 SHA 上构建验证 |
| P1 | 数据库中间版本升级覆盖 | 当前测试覆盖 v1→v19 和 v18→v19；应评估是否需要补充其他历史版本快照/迁移边界 |
| P1 | 真机 SAF 与权限生命周期 | 覆盖 URI 授权、撤销权限、文件移动/删除、不同文件提供方 |
| P2 | CI 质量门禁 | 评估加入 Android Lint/静态检查；区分 JVM 测试、Release 构建与设备测试 |
| P2 | 文档与分支清理 | 修正文档过时测试数/合并状态；审查旧 Draft PR #1 和旧分支，确认后再关闭或删除 |

## 6. 本轮操作边界

- 本轮只核对仓库、提交、测试文件、PR、Actions 和文档。
- 没有修改 Kotlin 代码、数据库 schema、UI 或交互。
- 没有删除分支、关闭 PR 或改变合并关系。
- 本台账以 `d71a277` 为核验基线；本次修正视频 B 问题状态、PR 合并描述和 CI 运行记录。后续提交后应更新 HEAD、测试数量、CI 运行和待验证状态，不应复制旧状态。
