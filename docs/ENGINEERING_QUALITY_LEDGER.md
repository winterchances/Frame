# 一帧工程质量台账

- 核验日期：2026-12-11
- 仓库：`winterchances/Frame`
- 核验基线：`native-android` @ `e1b9d9855a7b7b5c01988f7305c0e43dce0df618`
- 说明：本台账记录可由当前仓库文件、提交、PR 和 Actions 运行记录复核的事实。代码存在、测试存在、CI 通过和真机验证是不同证据等级，不互相替代。

## 1. 当前分支与交付状态

| 项目 | 当前核验结果 | 状态 |
|---|---|---|
| 原生 Android 开发线 | `native-android`，HEAD 为 `e1b9d98` | 已确认 |
| 默认分支 | `main`，保留网页原型；与原生分支历史分叉 | 已确认，不应把 main 当作 Android 当前代码 |
| 数据库 | `SQLiteOpenHelper`，版本 19，不是 Room | 已确认 |
| 最近提交 | 新增元数据状态回归测试，并清理导入诊断日志 | 已提交 |
| PR #2–#8 | 均已合并到原生开发线；其中 PR #7 为替换片源，PR #8 为 Android 自动备份排除 | 已确认 |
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

- 最新测试运行：Actions run #125，提交 `e1b9d98`，`gradle --no-daemon :app:testDebugUnitTest` 成功。
- 测试工作流只执行 JVM/Robolectric 单元测试；当前工作流没有 Android Lint、静态分析、设备端 instrumentation 或真实 SAF 提供方测试步骤。
- Release 工作流 `.github/workflows/android-native.yml` 仅支持手动 `workflow_dispatch`，不随 push 自动构建。
- 最近一次 Release APK 构建：run #464，提交 `499cdb5`，成功并上传 `Frame-native-release` artifact（约 13.76 MB，核验时未过期）。
- run #464 对应的是最新基线的前一个提交，不是 `e1b9d98`。因此当前 HEAD 有最新单元测试通过证据，但没有在该精确 SHA 上重新构建 Release APK 的证据。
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
- **尚未证明跨 URI 同一底层文件的 inode 路径有自动化覆盖。**现有测试 `documentIdentityRequiresMatchingProviderAuthority` 和 `folderImportPrefersExistingLibraryRecordWhenDuplicateRowsShareDocument` 主要验证同一 provider 的文档 ID/别名，不会实际打开两个 URI 并断言相同 inode。
- 还需特别验证：resolver-aware 身份比较在同 scheme/authority 但 document ID 不同的情况下会提前返回 false，不会进入 inode 比较。是否影响真实 SAF provider 的文件移动/别名场景，需要用代表性 provider 测试确认。
- 替换片源测试目前主要验证 VideoStore 数据层；真实文件选择器、持久化授权、真实文件移动后重新扫描的端到端场景，仍缺设备级自动化证据。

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
| P0 | 跨 URI 同一底层文件身份测试 | 用两个不同 URI 打开同一真实文件，覆盖同 provider 不同 document ID、跨 provider URI；断言同一记录被复用且不新建重复条目 |
| P0 | 替换片源后移动文件/文件夹并重新扫描的端到端回归 | 覆盖用户报告的 A/B 场景，确认片库仅保留一个 B，原记录 ID 和关联数据不变 |
| P1 | 在当前 HEAD `e1b9d98` 上构建 Release APK | 目前最近成功 APK 构建对应前一提交 `499cdb5` |
| P1 | 数据库中间版本升级覆盖 | 当前测试覆盖 v1→v19 和 v18→v19；应评估是否需要补充其他历史版本快照/迁移边界 |
| P1 | 真机 SAF 与权限生命周期 | 覆盖 URI 授权、撤销权限、文件移动/删除、不同文件提供方 |
| P2 | CI 质量门禁 | 评估加入 Android Lint/静态检查；区分 JVM 测试、Release 构建与设备测试 |
| P2 | 文档与分支清理 | 修正文档过时测试数/合并状态；审查旧 Draft PR #1 和旧分支，确认后再关闭或删除 |

## 6. 本轮操作边界

- 本轮只核对仓库、提交、测试文件、PR、Actions 和文档。
- 没有修改 Kotlin 代码、数据库 schema、UI 或交互。
- 没有删除分支、关闭 PR 或改变合并关系。
- 本台账以 `e1b9d98` 为核验基线；后续提交后应更新 HEAD、测试数量、CI 运行和待验证状态，不应复制旧状态。
