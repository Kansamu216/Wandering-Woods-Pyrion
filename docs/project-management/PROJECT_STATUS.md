# Wandering Woods: Pyrion 项目状态

更新时间为 2026 年 12 月 26 日。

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
- 一个整理后的音频发布包，位于 `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`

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

1. 完成编译和资源审计，确认迁移后基线可重复构建。
2. 对渲染后端和新增真菌方块进行一次独立 GameTest 与客户端验证。
3. 把音频包中的最终音效按游戏事件映射回 `sounds.json` 和调用点。
4. 将首领音乐、战斗分轨和战斗音效接入五场挑战的阶段状态。
5. 以 Git 提交为单位继续开发，避免再从会话缓存目录直接延续。
