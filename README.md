# Wandering Woods: Pyrion

漂泊之森：燃素是一套面向 Minecraft 1.21.1 的探索、工坊与首领战模组。
玩家从主世界工坊出发，研究燃素钢，穿过林门探索五个区域，再把区域材料
带回工坊继续成长。

## 首测版本

当前整合候选是 `0.1.0-alpha.5`。

- Minecraft 1.21.1
- NeoForge 21.1.268
- Java 21
- 模组 ID `pyrion`
- 发布产物只有一个模组 JAR
- 音频已经压缩并内置在模组 JAR

试玩版建议使用全新世界。旧区块不会自动重建后续版本新增的地形与地标。

## 安装

必须安装：

- NeoForge 21.1.268 或同一 Minecraft 1.21.1 系列的兼容版本
- Curios API 9.6.1 或更高的 1.21.1 版本

可选安装：

- Create。用于机械动力联动和 Ponder 思索
- Flywheel 1.0.7。Create 已经提供兼容版本时无需重复安装
- JEI。用于查看配方
- Iris 与 Sodium。用于光影和客户端性能测试

Pyrion 不打包 Create、Flywheel、JEI、Iris 或 Sodium 的实现。

## 游戏内容

- 工坊、研究台、炼金与燃素钢成长
- 驱动装备、赤纹钢强化和机械动力联动
- 维拉密林、洛萨沉城、埃兰群岛、索瓦雪国和地热峡谷
- 五场首领挑战
- 首领动作、格挡、闪避和机制破招
- 可选战斗附属 [Pyrion Combat 0.1.0-alpha.8](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-alpha.8) 与独立 Pyrion Engine 接口
- 像素化特效和 Flywheel 兼容渲染路径


战斗附属可以独立安装。首测若需要翻滚、闪避、精准格挡和武器战技，请额外安装 Pyrion Combat 0.1.0-alpha.8。它不需要 Create、Flywheel、Kinetics、Curios 或 JEI。

进入世界后先查看燃素手记。手记会记录基础研究、区域线索、装备路线和
战后回工坊的下一步。

## 构建

项目使用 Java 21 和 Gradle Wrapper。

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
node tools/alpha-audit.cjs
node tools/boss/verify.cjs
node tools/worldgen/verify.cjs --create
```

发布 JAR 位于 `build/libs`。`audioRelease` 会构建同一个单文件发布产物，
不会生成玩家需要额外安装的音频包。

```powershell
.\gradlew.bat audioRelease
```

音频资源位于 `src/main/resources/assets/pyrion/sounds`。`compactAudio` 是
维护任务，需要本机提供 FFmpeg 和 Python。普通构建直接使用仓库中已经压缩
好的 OGG 文件，不依赖这两个工具。

## 许可证

- 代码使用 [MIT](LICENSE)
- 原创游戏资源使用 [CC BY 4.0](LICENSE-ASSETS.md)
- 资源范围与第三方来源见 [ASSETS.md](ASSETS.md)
- 第三方声明见 [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt)
- NeoForge 模板说明见 [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt)

再利用原创资源时请保留署名
`Wandering Woods: Pyrion by Kansamu`。

