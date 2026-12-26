# 迁移记录

## 来源

本次迁移整合了以下历史工作目录。

- `C:\Users\26703\Documents\Codex\2026-12-20\new-chat-3`
- `C:\Users\26703\Documents\Codex\2026-12-21\d-pyrion-combat-handoff-md-boss`
- `C:\Users\26703\Documents\Codex\2026-12-22\boss`

## 代码合并策略

`public-review` 工作树包含公开源码发布时的暂存删减。那些删减移除了美术、声音、语言文件和游戏数据，不适合作为私有完整工程的基线。因此项目从 `public-review` 的提交 `1442e73` 导出完整内容，没有采用公开发布工作树中的资源删除状态。

随后应用了 `development-final.patch`。该补丁记录了可选 Flywheel、原生渲染、客户端画质策略、灯菌方块和相关测试更新。

补丁中引用的五个新增 Java 类没有进入补丁文件，因此使用上一轮已经成功构建的 `pyrion-0.1.0-alpha.1.jar` 进行源码恢复。恢复文件如下。

- `FungalBlocks.java`
- `NativeDrive.java`
- `RenderBackend.java`
- `RenderConfig.java`
- `RenderPolicy.java`

JAR 中存在而完整源码基线缺失的资源也已补回。

## 音频迁移策略

音频会话产生了大量中间 WAV、FLAC、试听 MP3、分析脚本和临时缓存。本项目保留四个整理后的交付包，放在 `audio/packages`。

- `漂泊之森-燃素-全套音频.zip`
- `月落幡榕与五场首领战-第二版.zip`
- `五区探索_音效素材第三版.zip`
- `漂泊之森_工坊探索与日常音效_第二版.zip`

声音索引和素材使用信息放在 `audio/design`。原始中间文件没有继续复制。

## 保留与清理决定

已保留源码、完整资源、测试工具、首领研究资料、验证记录、整理后的音频包和独立特效引擎交付包。完整首领研究素材库位于 `design/combat/research`，因为体积较大而加入 Git 忽略规则。旧会话中的战斗演示视频、截图和对照页面位于 `design/combat/research/session-exports/new-chat-3`。

没有迁移旧会话中的 Gradle 缓存、Node 模块、浏览器缓存、重复截图、临时日志、原始分轨目录、试听导出和构建临时目录。

完成项目校验后，已删除旧会话中确认属于 Pyrion 的完整工作副本、输出目录、公开发布仓库副本和重复构建产物。旧会话目录已经清空并移除。
