# 接手与贡献指南

## 从干净检出开始

使用 JDK 21，在仓库根目录运行 Gradle Wrapper 9.2.1。Windows PowerShell 将下文的 `./gradlew` 换成 `.\gradlew.bat`。首次构建需联网下载依赖。

```sh
./gradlew --version
./gradlew build
```

公开源码默认构建完整版，产物为 `build/libs/pyrion-<mod_version>.jar`。轻量版与独立配乐包见[安装说明](INSTALL.md)。版本见 [gradle.properties](gradle.properties)，依赖解析见 [build.gradle](build.gradle)，运行约束见 [模组元数据](src/main/templates/META-INF/neoforge.mods.toml)。

- 本体面向 Minecraft 1.21.1，构建使用 NeoForge 21.1.268。客户端和服务端都需要 Curios API 9.6.1 至 10 之前的版本。
- 编译还会解析 Create 6.0.11-346（自动提取 Ponder）、Flywheel 1.0.7 和 JEI 19.64.0.455 API。三者运行时可选。排查环境差异时检查 `.gradle/pyrion-api` 和 `run/mods` 中的本地覆盖。

## 选一个模块独立贡献

根工程将两个引擎的 Java 源码直接编入本体。各引擎有独立的 Gradle 配置，可用根目录 Wrapper 加 `-p` 单独构建。保持核心逻辑独立于游戏类，接入改动再回根工程验证。

| 范围 | 可接手的小任务 | 验证方式 |
| --- | --- | --- |
| [首领核心](src/boss-engine) · `dev.kansamu.boss` | 在 [EngineProbe](tools/boss/EngineProbe.java) 补齐齐射倍率切换前后的断言，具体招式留在本体 | `./gradlew -p src/boss-engine build`，再用 Node.js 运行 `node tools/boss/verify.cjs` 做无游戏模拟 |
| [特效核心](src/effects-engine) · `dev.kansamu.fx` | 检查 `FxCurve.at` 在首尾关键帧及区间外的取值，记录输入与预期 | `./gradlew -p src/effects-engine build` 只覆盖核心编译与打包。改动 `fx/minecraft` 适配层时用根工程启动客户端复查 |
| [本体](src/main/java/dev/kansamu/pyrion) · `dev.kansamu.pyrion` | 从 `Pyrion` 和 `PyrionClient` 区分公共与客户端入口。修复窑炉交互时，参照 `KilnGameTest.blockedSightGlass` 补遮挡用例 | `./gradlew runGameTestServer`，再进游戏复现原操作 |

## 按改动验证

- `./gradlew build` 包含 `check`，会执行 `verifyJarLicenses` 和 `verifyProtectedResources`。GameTest 需另跑，检查 `run-gametest` 下的日志，确认相关用例实际执行。
- 用 `./gradlew runClient` 检查界面和渲染，用 `./gradlew runServer` 检查专服启动。联动改动先测无可选模组，再分别运行 `./gradlew runClient -PtestWithCreate`、`./gradlew runClient -PtestWithFlywheel`。测试 JEI 时另放匹配的运行版到 `run/mods`。

## 资产边界

[MIT](LICENSE) 覆盖代码，包括代码实现的建模、动画和渲染。原创贴图、模型、动画资源、音效、文本和游戏数据中的原创表达适用 [素材许可](ASSETS.md)，第三方内容遵循各自条款。图鉴截图和网页图形仅供展示。

保留 `assets-protected/resources.pya` 和 `audio-credits/` 中的来源及许可说明。若 SHA-256 校验失败，从同一修订恢复归档和 `resources.pya.sha256`。按 [打包规则](gradle/protection.gradle)，发行 JAR 内嵌 `META-INF/pyrion/resources.pya`，排除散装 `assets/` 和 `data/`。请勿提交解密素材或单独分发归档。兼容补丁可引用资源 ID，替换素材须为自创或另获授权。

## PR 交接与维护

一个 PR 聚焦一个行为。写清基线提交、复现步骤、预期与实际结果、涉及模块及接口、存档兼容性和回退办法。列出运行过的命令、依赖组合、结果和未测项。视觉改动附自行录制的对比画面。提交前检查差异，移除缓存、构建产物、运行目录和本机路径。

建议维护者按以下顺序发布。

1. 升级依赖时同步核对构建声明、元数据范围与安装说明。确认 `mod_version`，从干净检出运行 `./gradlew clean build`，随后运行 `node tools/alpha-audit.cjs` 审计成品。
2. 复跑相关模拟和 GameTest，用候选 JAR 加 Curios 验证客户端与专服，再复测受影响的可选联动。记录提交、JAR 的 SHA-256 和已知问题。
3. 由维护者核对 `v<mod_version>` 标签与候选提交，向 GitHub Release 上传已验证的 Full、Lite 和原声包，说明依赖、升级风险和回退版本。Gradle 的 `publish` 仅写入本地 `repo/`。
