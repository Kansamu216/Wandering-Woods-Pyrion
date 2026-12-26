# Wandering Woods: Pyrion 项目状态

> 跨会话交接记录位于 `docs/project-management/SESSION_HANDOFF.md`。
>
> 当前工作约定已经统一恢复为后台自动化客户端流程。游戏截图、视频和模型对照图通过 `.\gradlew.bat runClient` 配合脚本、命令或临时数据包生成，不使用电脑接管或手动摆放。候选模型在用户确认前保持在 `design/art-direction`，不写入正式资源。

更新时间为 2026 年 12 月 26 日。

## 当前已确认的发布规则

- 源代码采用 MIT 许可证，详见 `LICENSE`。
- 由项目作者创作的原创游戏资源采用 CC BY 4.0，详见 `LICENSE-ASSETS.md`。
- 第三方素材继续遵循各自的许可证，不纳入项目原创资源的 CC BY 4.0 声明。
- 玩家只发布一个模组 JAR，不发布需要额外安装的音频包。
- 玩家发布包必须控制在 20 MB 以内。
- 当前候选 JAR 为 12,169,997 bytes，约 11.60 MiB，低于 20 MB 上限。

## 当前基线

- Minecraft 1.21.1
- NeoForge 21.1.268
- 模组 ID 为 `pyrion`
- 主项目基线来自历史工程提交 `1442e73`
- 当前目录为唯一继续开发目录

## 已迁移内容

- 主模组源码与完整游戏资源
- `boss-engine` 首领战引擎
- `effects-engine` 特效引擎
- 世界生成、GameTest、资源审计和首领验证工具
- 最新渲染后端改动，包含可选 Flywheel、原生渲染路径和客户端画质策略
- 真菌方块改动，包含蜂蜜帽、面纱帽、巨型菌柄和灯菌褶
- 首领研究索引、战斗验证记录和沉城景观整改记录
- 完整首领研究素材库，位于 `design/combat/research`
- 一个内部音频归档，位于 `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`，不作为玩家安装依赖
- 原创游戏资源许可说明，位于 `LICENSE-ASSETS.md`
- GitHub 收尾计划位于 `docs/project-management/GITHUB_RELEASE_PLAN.md`
- 轻量音频资源已经接入模组，统一位于 `src/main/resources/assets/pyrion/sounds/final`
- 音频事件映射与可重复导入脚本，分别位于 `audio/design/mod-sound-map.json` 和 `tools/audio/integrate-final-audio.ps1`
- 发布前审计报告位于 `docs/project-management/release-audit/RELEASE_READINESS.md`
- 手工像素网格标识位于 `branding/pixel`，模组图标已接入 `src/main/resources/pyrion.png`

## 当前项目分区

| 目录 | 用途 |
| --- | --- |
| `src/main` | 主模组源码和完整资源 |
| `src/boss-engine` | 可独立测试的首领战逻辑 |
| `src/effects-engine` | 特效时间线与预算逻辑 |
| `tools` | 构建、资源审计、世界生成和首领验证 |
| `audio` | 音频包与声音设计索引 |
| `design/combat` | 首领研究、连段设计和实机验证资料 |
| `design/landscape` | 地形与景观整改记录 |
| `artifacts` | 已验证构建包和独立特效引擎包 |
| `docs/project-management` | 迁移记录、项目状态与后续路线 |

## 验证入口

```powershell
.\gradlew.bat compileJava
node tools/boss/verify.cjs
```

完整资源、游戏内联测与世界生成测试需要完整项目资源和 Minecraft 测试环境。

## 当前优先级

1. 保持新增内容冻结，先完成已有机械资产的真实游戏内对照审阅。
2. 使用 `.\gradlew.bat runClient` 配合后台脚本、命令或临时数据包生成截图和视频。
3. 用户确认候选后再写入正式资源，并运行构建和资源审计。
4. 以 Git 提交为单位继续开发，避免再从会话缓存目录直接延续。

## 发布候选状态

- 当前版本为 `0.1.0-alpha.1`
- 当前 JAR 已通过构建、资源审计、首领验证和 270 个离线世界生成 GameTest
- 发布主文件为 `build/libs/pyrion-0.1.0-alpha.1.jar`
- 音频整理 ZIP 保持未加密，属于内部归档，不是玩家发布包
- 完整客户端手动安装、公开反馈地址和可选联动版本矩阵仍需在发布前人工确认

## 当前美术重制阶段

- 已暂停新增内容，项目转入美术重制阶段。
- 目标路线为手工像素纹理加低复杂度定制模型。
- 第一批 12 个代表资产盘点表位于 `docs/project-management/art-direction/ART_ASSET_INVENTORY.md`。
- 具体执行计划位于 `docs/project-management/art-direction/ART_REWORK_PLAN.md`。
- 机械设备专项计划位于 `docs/project-management/art-direction/MECHANICAL_ASSET_REWORK_PLAN.md`。
- 当前从 A1 批次开始，优先处理燃素晶体、燃素钢剑、云冠树和金色草皮。
- 美术重制期间冻结新增方块、物品、生物、区域、首领和宣传片素材。
- A1 已改为增量优化，第一批和第二批候选已经写回正式资源。
- 之前的候选稿保留在 `design/art-direction/a1/`，只作为失败实验记录。
- 第一批对照图位于 `design/art-direction/a1/a1-incremental-review-sheet.png`。
- 第二批对照图位于 `design/art-direction/a1/a1-incremental-review-sheet-v2.png`。
- 第二批写入前快照位于 `design/art-direction/a1/previous-assets/formal-v1-before-v2/`。
- 当前处于机械资产 B1 评审阶段，优先处理核心工坊设备与共享机械材质。
- 机械资产盘点位于 `docs/project-management/art-direction/MECHANICAL_ASSET_INVENTORY.md`。
- 机械专项计划位于 `docs/project-management/art-direction/MECHANICAL_ASSET_REWORK_PLAN.md`。
- B1 共享机械材质候选已经生成，正式资源暂未覆盖，候选对照图位于 `design/art-direction/mechanical/b1-mechanical-texture-review-sheet.png`。
- B1 核心工坊模型候选已经生成，正式模型文件保持不变，候选 JSON 位于 `design/art-direction/mechanical/b1-model-candidates/`。
- B1 模型候选 JSON 位于 `design/art-direction/mechanical/b1-model-candidates/`，当前仅用于审阅。
- 旧的包围盒等距预览属于失败实验，不能作为审阅依据。后续必须通过后台自动化客户端生成真实游戏内原版与候选对照图。

## 最近完成

- 完成轻量音频包到 `sounds.json` 和 Java 事件调用点的接入。
- 为洛萨禁卫、深沟雷鳗和潮生双锋加入独立音乐事件与战斗音效事件。
- 清理旧音频目录，模组 JAR 内不再保留旧音频资源。
- 通过 `compileJava`、完整 `build`、资源路径审计和项目资源审计。
