# Wandering Woods：Pyrion 会话交接记录

更新时间为 2026 年 12 月 26 日。  
项目目录为 `C:\Users\26703\Documents\ChatGPT\Wandering-Woods-Pyrion`。

## 1. 这份记录的用途

这份文件用于恢复跨会话的项目上下文，作为当前项目管理的统一交接记录。后续开发、审计、资源迁移和美术评审都应先参考本文件、`PROJECT_STATUS.md` 以及对应专题文档。

本次整理依据项目目录中的正式文档、资源文件、Git 历史、审计记录和当前会话中已经确认的决定完成。早期会话的完整原文没有直接导入，因此少量过程细节可能仍需要以后从旧会话补录。

## 2. 项目基线

- 项目名称为 Wandering Woods：Pyrion
- Minecraft 版本为 1.21.1
- NeoForge 版本为 21.1.268
- Java 版本为 21
- Mod ID 为 `pyrion`
- 当前公开候选版本为 `0.1.0-alpha.1`
- 当前主分支为 `master`
- 当前基线提交为 `53f1b4e Reduce audio release package below 20 MB`
- 主要可选兼容项为 Curios 9.x、Flywheel、Create、JEI
- 源码许可为 MIT
- 原创游戏资源许可为 CC BY 4.0
- 素材不加密

项目已经迁移到当前唯一项目目录。不要重新建立第二个项目副本，也不要把旧会话中的临时导出目录直接当成正式资源目录。

## 3. 已确认的产品决定

### 音频发布方式

- 玩家最终只接触一个模组 JAR。
- 不再设计多个需要玩家选择的音频包。
- 大型音频优先删减、裁剪和压缩。
- 发布包目标大小为 20 MB 以内。
- 音频素材保持不加密。
- 当前轻量音频已经接入模组资源、`sounds.json` 和事件调用点。
- 音频压缩包仅作为项目内部或开发辅助归档，不作为玩家安装依赖或第二个发布包。

当前相关位置如下：

- 正式资源：`src/main/resources/assets/pyrion/sounds/final`
- 音频映射：`audio/design/mod-sound-map.json`
- 集成脚本：`tools/audio/integrate-final-audio.ps1`
- 内部归档：`audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`

### 美术路线

项目已经放弃大规模 AI 批量生成的统一外观，采用以下路线：

- 手工像素纹理
- 低复杂度定制模型
- 保留 Minecraft 游戏内识别度
- 通过少量结构细节、材质分层和功能标识建立差异
- 避免全表面渐变、过度发光、随机装饰和相似模组常见的同质化形状

用户已经明确选择“优化现有贴图”作为主要工作方式。后续优先在现有资源上做增量改进，只有在现有结构无法修复时才考虑替换模型。

## 4. A1 资产重制状态

A1 批次包含以下四个代表资产：

- 燃素晶体
- 燃素钢剑
- 云冠树
- 金色草皮

A1 的工作原则是保留原轮廓、像素密度、透明边缘和游戏内识别度，只修正材质层次、明暗组织、局部高光和颜色关系。

相关记录如下：

- 计划：`docs/project-management/art-direction/ART_REWORK_PLAN.md`
- 资产清单：`docs/project-management/art-direction/ART_ASSET_INVENTORY.md`
- 优化说明：`design/art-direction/a1/A1_INCREMENTAL_OPTIMIZATION_NOTES.md`
- 审计记录：`design/art-direction/a1/A1_INCREMENTAL_AUDIT.md`
- 二次审计：`design/art-direction/a1/A1_INCREMENTAL_AUDIT_V2.md`
- 评审图：`design/art-direction/a1/a1-incremental-review-sheet.png`
- 二次评审图：`design/art-direction/a1/a1-incremental-review-sheet-v2.png`

A1 已经正式写回资源目录。最终验证结果如下：

```text
A1 first-pass verified: 11/11
A1 second-pass verified: 12/12
A1 mismatches: 0
formal workshop model diffs: 0
candidate model JSON errors: 0
node tools/alpha-audit.cjs: issues: 0
.\gradlew.bat build: passed
node tools/boss/verify.cjs: passed
```

正式贴图位于 `src/main/resources/assets/pyrion/textures`。

## 5. 机械模型与贴图重制状态

机械资产的统一方向已经确定为：

- 深色外壳
- 数量较少且清晰的外露结构
- 可读的管道、把手、观察窗和通风口
- 固定的材质层级
- 每个设备保留一个主要功能符号
- 状态变化集中在炉芯、观察窗和关键发光部件
- 避免把整张纹理简单换色来表达状态

B1 优先处理核心工作坊设备：

- `pyrion_blast_furnace`
- `forging_table`
- `assembly_table`
- `kiln_core`

相关记录如下：

- 机械重制计划：`docs/project-management/art-direction/MECHANICAL_ASSET_REWORK_PLAN.md`
- 机械资产清单：`docs/project-management/art-direction/MECHANICAL_ASSET_INVENTORY.md`
- B1 模型审计：`design/art-direction/mechanical/B1_MODEL_AUDIT.md`
- B1 模型候选说明：`design/art-direction/mechanical/B1_MODEL_CANDIDATE_NOTES.md`
- B1 贴图说明：`design/art-direction/mechanical/B1_MECHANICAL_TEXTURE_NOTES.md`
- B1 贴图评审图：`design/art-direction/mechanical/b1-mechanical-texture-review-sheet.png`
- B1 候选模型目录：`design/art-direction/mechanical/b1-model-candidates`

当前状态如下：

- A1 正式资源已经完成写回。
- B1 模型候选仍然是设计稿，尚未写入 `src/main/resources`。
- B1 正式模型资源保持原样。
- B1 贴图评审可以继续作为二维材质比较依据。

## 6. 失败尝试和禁止重复的做法

### 失败的模型预览

曾经生成过 `design/art-direction/mechanical/b1-model-candidate-review-sheet.png`。

这张图使用了简化的包围盒等距渲染，存在透明面重叠、光照不符合 Minecraft、没有正确采样真实纹理、没有正确表达元素旋转等问题。它只是失败的实验产物，不能作为模型通过依据，也不能作为美术方向参考。

用户已经明确反馈这类预览不可接受。以后不要用工程示意图替代游戏内模型预览。

### 预览资源的错误覆盖方式

早期临时资源包直接覆盖了 Pyrion 正式模型，导致原版与候选无法并列比较。后来已经改为仅在临时资源包中借用测试方块模型槽位：

- `minecraft:stone` 作为未点亮候选
- `minecraft:glowstone` 作为点亮候选

正式 Pyrion 模型没有被这次临时预览覆盖。

### 预览和录制流程

用户已经明确恢复之前的工作方式：

- 通过 `.\gradlew.bat runClient` 启动 NeoForge 客户端
- 由后台脚本、数据包或测试命令自动进入世界
- 自动摆放方块、设置时间、天气、位置和镜头
- 自动生成截图或录制视频
- 不进行鼠标点击、键盘接管或人工摆放
- 不使用 CUA 作为这个项目的截图和录制流程

“启动客户端后由后台自动操作”是本项目的默认预览流程。

## 7. 模型评审的正确流程

后续模型评审应遵守以下顺序：

1. 候选模型只放在 `design/art-direction/mechanical`。
2. 正式资源目录保持不变。
3. 通过 `.\gradlew.bat runClient` 启动客户端。
4. 使用后台脚本或临时数据包自动创建测试场景。
5. 自动设置对照组、时间、天气、视角和截图路径。
6. 先展示原版与候选的实际游戏内对照图。
7. 用户确认后再写入正式资源。
8. 写入后运行构建和资源审计。

燃素高炉 0 号模型的当前评审只针对 `cell=0` 的孤立模型。它可以用于检查单元模型的结构和材质，但不能代替完整 3×2×3 多方块结构的最终验收。

## 8. 正式资源写回规则

- 用户没有明确确认前，候选模型和候选贴图不得写入正式资源。
- A1 已确认并完成正式写回。
- B1 模型候选仍然只保留在设计目录。
- 临时资源包、临时数据包和截图脚本不得进入最终发布包。
- 任何删减、迁移或覆盖操作都要先确认目标路径属于当前项目目录。
- 不要通过重置 Git 或批量删除来清理历史工作。应保留可追溯的项目记录。

## 9. 常用验证命令

```powershell
.\gradlew.bat build
node tools/alpha-audit.cjs
node tools/boss/verify.cjs
```

音频发布前还需要检查最终 JAR 和发布目录的体积，确保单一玩家发布包不超过 20 MB 的目标。若开发依赖导致构建产物超过目标，应区分开发构建产物和玩家发布包，不能把无关开发文件带入发布包。

## 10. 当前工作状态和下一步

当前应暂停新增内容，继续做已有资产的增量优化和发布收尾。

下一项工作是使用后台自动化流程制作燃素高炉 0 号的真实游戏内原版与候选对照图，暂时不写入正式资源。预览完成后再根据用户反馈决定是否进入 B1 正式改造。

GitHub 仓库收尾计划位于 `docs/project-management/GITHUB_RELEASE_PLAN.md`。本地工作区形成可审阅的单一提交后，再同步远端仓库和发布页。

本文件记录的工作原则优先于旧会话中临时形成的做法。若旧会话与当前项目文件发生冲突，以正式资源、审计记录和本文件共同确认的状态为准。
