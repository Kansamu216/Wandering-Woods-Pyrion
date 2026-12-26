# 发布质量与仓库卫生审计

审计日期为 2026 年 12 月 26 日。审计对象是当前工作树 `Wandering-Woods-Pyrion`。本次只读检查没有修改已有源码和游戏资源，只新增本报告。构建和验证脚本产生的内容位于已忽略的 `build` 目录。

> 本报告保留迁移前的历史审计结果。后续仓库整理已经完成，关于未提交工作区、旧分支、旧 JAR、资源保护目录和旧音频包的风险项均已由当前 `main`、`README.md`、`PROJECT_STATUS.md` 与最新构建结果取代。

## 总结

当前代码和资源构建结果可以通过项目内的自动化验证。仓库本身还不适合直接作为公开发布源，主要原因是工作区尚未提交、发布目录中的 JAR 已经落后于当前构建、根目录存在与正式资源目录不一致的忽略副本，以及素材许可说明没有覆盖音频包中列出的全部来源。

建议在发布前完成以下高优先级动作：

1. 将当前音频接入改动、资源删除、映射文件和导入脚本整理为提交，并创建对应版本标签。
2. 用当前 `build/libs/pyrion-0.1.0-alpha.1.jar` 替换 `artifacts/builds/pyrion-0.1.0-alpha.1.jar`，或明确规定发布流程只读取 `build/libs`。
3. 清理或移出根目录的 `assets`、`data` 副本，项目正式资源源目录应保持为 `src/main/resources`。
4. 把首领研究视频和截图移出主仓库，或单独建立研究资料归档，不要让它们继续作为仓库旁的隐含内容。
5. 补齐 `ASSETS.md` 和发布包中的第三方来源清单之间的差异，并为发布 JAR 提供可见的素材说明。
6. 在 README 和发布说明中明确版本号、下载位置、反馈渠道、依赖版本和当前已知限制。

## 风险清单

### 高风险

#### 1. 工作区尚未形成可发布提交

当前分支是 `master`，HEAD 为 `53f1b4e`。没有配置远程仓库，没有版本标签，也没有上游分支。审计初始采样时工作区包含 539 条状态记录：

- 10 个已修改文件
- 240 个已删除的旧音频文件
- 289 个未跟踪文件

未跟踪内容包括 287 个新的 `final` 音频资源、音频映射文件和可重复导入脚本。删除内容是旧音频目录的清理结果。它们目前都没有进入提交历史，因此重新克隆仓库无法得到当前工作树的发布状态。

审计期间并行发布工作又新增了两份标识文档和三份发布审计报告。收尾复核时工作区共有 544 条状态记录，这些新增文档也仍未提交。

建议在发布前先检查 `git diff`，将这次音频迁移拆成清晰的提交，确认删除和新增资源成对出现，再创建版本标签。发布平台应使用标签对应的提交生成源代码包。

#### 2. `artifacts/builds` 中的 JAR 是旧版本

检测到两个同版本号 JAR，但内容不同：

| 文件 | 大小 | 音频文件 | 音频目录 | SHA-256 |
| --- | ---: | ---: | --- | --- |
| `build/libs/pyrion-0.1.0-alpha.1.jar` | 11.60 MiB | 287 | `assets/pyrion/sounds/final` | `0063B8180C653A2165D7A8525A488434F5B140E57448DAB6DA223A352DBE30CA` |
| `artifacts/builds/pyrion-0.1.0-alpha.1.jar` | 17.38 MiB | 240 | 旧音频目录 | `1F74ECB7F9B92D919D56BD50EAE19CB14C37489BB3FFEEA0703C47B5BFD14C98` |

旧 JAR 仍含有 240 个旧音频资源，没有新的 `final` 目录。两个文件的条目数量也不同。`artifacts/README.md` 将 `artifacts/builds` 描述为已验证交付物，这会让发布时选错文件。

建议删除旧构建包或用当前构建包替换它，并在发布流程中只接受经过资源审计的 JAR。发布前应再次核对 JAR 的 SHA-256。

#### 3. 根目录的 `assets` 和 `data` 是被忽略的分叉副本

根目录有两套被 `.gitignore` 忽略的目录：

- `assets` 有 2,114 个文件，约 22.59 MiB
- `data` 有 581 个文件，约 0.27 MiB

Gradle 正式资源源目录是 `src/main/resources`。两套根目录副本与正式资源目录并不一致：

- `assets` 相比 `src/main/resources/assets` 有 280 个仅存在于根目录的文件、293 个仅存在于正式目录的文件，以及 47 个同名不同内容的文件
- `data` 相比 `src/main/resources/data` 有 4 个仅存在于根目录的文件、49 个仅存在于正式目录的文件，以及 13 个同名不同内容的文件

这些目录不会出现在新克隆的仓库中，却会留在本地工作区，容易造成编辑器索引、脚本输入和人工打包来源混乱。

建议确认 `src/main/resources` 是唯一正式源目录后，将根目录副本移出项目，或在项目文档中明确它们属于历史缓存并禁止用于构建。

#### 4. 被忽略的研究资料超过 1 GiB

`design/combat/research` 有 220 个文件，约 1,201.49 MiB，其中包括：

- 90 个 MP4
- 59 个 JPG
- 54 个 PNG
- `session-exports` 目录中的 103 个文件

这些资料当前被忽略规则排除，不会进入 Git 历史，但会显著增加项目目录备份、扫描和压缩的成本。迁移记录又把它描述为完整首领研究资料库，仓库使用者无法从 Git 判断它是否属于发布必需内容。

建议把研究资料移到独立归档或外部存储，保留一个带文件清单和校验值的索引。主仓库只保留设计结论、必要的缩略图和可再现的研究文档。

### 中风险

#### 5. 玩家音频包被忽略，发布流程没有绑定它

`audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip` 存在且大小为 18.35 MiB。包内有 1,170 个 OGG 和 13 个文档条目，没有发现 WAV、FLAC、MP3、压缩包嵌套或临时文件。它被 `.gitignore` 明确排除。

忽略音频包有利于保持 Git 仓库轻量，但 README 没有说明最终下载地址或发布附件名称的固定位置。只从 Git 标签制作发布包时，玩家会拿不到这份音频包。

建议把它明确作为发布平台附件，使用与 JAR 相同的版本号命名，并在发布说明中提供 SHA-256。若希望仓库快照自带它，应改用 Git LFS 或其他二进制发布存储。

#### 6. 第三方音频来源声明不完整

`ASSETS.md` 目前只列出 Kenney 的 `Impact Sounds` 和 `RPG Audio`。轻量音频包中的致谢文件还列出了：

- Kenney `Casino Audio`
- Kenney `Impact Sounds`
- Kenney `Interface Sounds`
- Kenney `RPG Audio`
- `VSCO-2-CE`

这些来源的 CC0 说明已经放在音频包的文档目录中，但主仓库素材说明没有同步。当前发布 JAR 只包含根目录 `LICENSE`，没有 `ASSETS.md`、第三方来源说明或 NOTICE 文件。玩家只拿到 JAR 时无法看到完整素材来源。

建议将音频包致谢合并到 `ASSETS.md` 或单独的 `THIRD_PARTY_NOTICES.txt`，并在发布 JAR 中携带这份说明。还应区分 Kansamu 原创素材、Kenney 素材、VSCO-2-CE 素材和 NeoForge 模板文件。

#### 7. 依赖版本信息分散且存在版本差异

项目当前声明了以下依赖关系：

- Minecraft `1.21.1`
- NeoForge `21.1.268`
- Curios API `9.6.1` 至 `10` 之前，必需
- Flywheel `1.0.7` 至 `2.0` 之前，可选
- Create 编译 API 使用 `6.0.11-346`
- JEI 编译 API 使用 `19.64.0.455`

README 的航空学联动说明仍写着 Create `6.0.10`，而 Gradle 构建使用 `6.0.11-346`。Create 和 JEI 是可选联动，未进入必需依赖元数据，这一设计本身合理，但测试版本、构建版本和玩家安装说明没有统一。

建议在 README 增加一个依赖表，区分必需运行依赖、可选联动依赖和仅用于开发测试的 API。Create 的测试版本应与实际验证版本保持一致，或明确说明两者的区别。

#### 8. README 缺少正式发布信息

README 已包含安装步骤、玩法介绍、构建命令和许可证链接，但没有明确写出 `0.1.0-alpha.1` 版本号，也没有直接下载链接、问题反馈地址或已知问题列表。NeoForge 元数据模板中的 `issueTrackerURL`、`displayURL`、`updateJSONURL` 和 `logoFile` 仍是注释状态，使用的是示例占位文本。

建议在 README 顶部加入版本、支持的 Minecraft 与 NeoForge 范围、下载入口、反馈入口和当前版本限制。发布前应为 NeoForge 元数据填入正式主页、问题反馈地址和模组图标，或删除不准备使用的更新检查字段。

### 低风险

#### 9. 项目管理目录有重复补丁文件

`docs/project-management/imports/development-after.patch` 和 `development-final.patch` 文件大小均为 43,627 字节，SHA-256 均为：

`238E711D76166F3A51DA442660A215DDC36DCA40F7E3B92A91606E51E62BB712`

它们是完全相同的文件，属于迁移过程的冗余记录。

建议保留一个文件，并在迁移说明中注明另一个名称已经合并。

#### 10. 独立特效引擎有两个未说明差异的发布包

`artifacts/fx` 中有两个被忽略的压缩包：

- `Pyrion-FX-独立引擎.zip`
- `Pyrion-FX-像素版独立引擎.zip`

两个包均为 47 个条目，都包含 README、LICENSE、源码和演示代码。当前 `artifacts/README.md` 只说明存在独立特效引擎整理包，没有说明两者的用途差异、推荐版本或发布范围。

建议在交付说明中标明两个包的差异和适用场景。若像素版只是历史试验包，应移出发布目录。

## 已确认通过的项目

以下项目在当前工作树中检查通过：

- `.\gradlew.bat build` 成功
- `node tools/alpha-audit.cjs` 成功，资源审计 `issues: 0`
- `node tools/boss/verify.cjs` 成功
- `node tools/worldgen/verify.cjs` 成功，270 个必需测试全部通过
- `git diff --check` 未发现空白错误
- `sounds.json` 注册 139 个声音事件
- 声音事件引用 287 个 OGG，缺失路径为 0
- 五种语言共有 836 个翻译键，123 个字幕键全部覆盖
- 当前 JAR 含 678 个类、287 个 OGG，没有发现旧音频目录
- 当前 JAR 未发现明显的 GameTest、Survey、NaturalWorld、CreateSteelLine 或其他开发残留条目
- 玩家发布只提供一个模组 JAR，独立音频包不再作为发布附件

## 实际检查范围

本次实际检查了以下范围：

- Git 分支、HEAD、工作区状态、未跟踪文件、远程仓库和标签
- `.gitignore`、`.gitattributes` 以及被忽略但仍存在的目录
- 根目录 `assets`、`data`
- `src/main/resources` 的资源布局、声音事件和音频文件
- `README.md`
- `ASSETS.md`
- `LICENSE`
- `TEMPLATE_LICENSE.txt`
- `src/boss-engine/LICENSE`
- `build.gradle`
- `gradle.properties`
- `src/main/templates/META-INF/neoforge.mods.toml`
- `audio/README.md`
- `audio/design/mod-sound-map.json`
- `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`
- `artifacts/README.md`
- `artifacts/builds/pyrion-0.1.0-alpha.1.jar`
- `build/libs/pyrion-0.1.0-alpha.1.jar`
- `artifacts/fx` 中的两个独立引擎 ZIP
- `design/combat/research` 的文件类型、数量和体积
- `docs/project-management` 中的迁移记录和补丁文件
- JAR 条目、LICENSE、声音资源和开发残留模式
- 音频 ZIP 条目、格式和文档目录
- JSON 资源、语言文件和字幕覆盖情况
- 项目构建、资源审计、首领验证和世界生成验证脚本
