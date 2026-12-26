# Wandering-Woods-Pyrion 发布前代码与构建审计

审计日期为 2026-12-26。审计范围覆盖根 Gradle 配置、模组元数据、`src/main` 源码与资源、音频资源、资源路径、测试入口、构建产物和现有验证脚本。

本次审计只运行读取、编译、构建和独立验证命令，没有修改主源码。Gradle 和验证脚本产生的文件位于 `build/`，主源码目录未被写入。

> 本报告保留迁移前的构建审计记录。发布前应以当前 `build/libs` 产物、`README.md` 和 `RELEASE_READINESS.md` 为准，旧的 `artifacts/builds` 与独立音频包描述不再代表发布流程。

## 结论

当前源码可以通过根项目构建。资源审计、音频引用审计、独立首领引擎验证和离线世界生成 GameTest 均通过。

发布前必须先处理一个高风险问题。`build/libs/pyrion-0.1.0-alpha.1.jar` 是当前构建产物，`artifacts/builds/pyrion-0.1.0-alpha.1.jar` 仍是旧产物。两个文件的大小、哈希、音频目录和音频数量都不同。发布流程如果直接使用 `artifacts/builds`，会发布旧的音频布局。

## 风险清单

### 高风险

#### 1. `artifacts/builds` 中存在过期 JAR

当前构建产物位于 `build/libs/pyrion-0.1.0-alpha.1.jar`。

| 项目 | 当前构建 | `artifacts/builds` 旧产物 |
| --- | ---: | ---: |
| 文件大小 | 12,161,536 bytes | 18,224,870 bytes |
| SHA-256 | `0063B8180C653A2165D7A8525A488434F5B140E57448DAB6DA223A352DBE30CA` | `1F74ECB7F9B92D919D56BD50EAE19CB14C37489BB3FFEEA0703C47B5BFD14C98` |
| OGG 数量 | 287 | 240 |
| 音频路径 | `assets/pyrion/sounds/final/...` | 旧的分类目录 |
| 旧音频路径数量 | 0 | 240 |

风险在于两个文件名称相同，且 `artifacts/builds` 被 `.gitignore` 忽略。发布时容易误拿旧文件。

复现命令如下。

```powershell
Get-FileHash build/libs/pyrion-0.1.0-alpha.1.jar -Algorithm SHA256
Get-FileHash artifacts/builds/pyrion-0.1.0-alpha.1.jar -Algorithm SHA256
jar tf build/libs/pyrion-0.1.0-alpha.1.jar
jar tf artifacts/builds/pyrion-0.1.0-alpha.1.jar
```

建议在发布流程中固定使用 `build/libs/pyrion-0.1.0-alpha.1.jar`，并在上传前重新生成 SHA-256。若保留 `artifacts/builds`，应在发布前刷新它，或删除其中的旧副本。

### 中风险

#### 2. 标准 Gradle 测试任务没有测试源

项目没有 `src/test`。根项目执行 `test` 时输出 `NO-SOURCE`。实际测试入口位于主源码中的 34 个 `*GameTest.java` 文件，并通过 `runGameTestServer` 或世界生成验证脚本运行。

本次离线世界生成验证通过了 270 个必需 GameTest。

复现命令如下。

```powershell
.\gradlew.bat test --no-daemon
node tools/worldgen/verify.cjs --offline
```

建议把 `node tools/worldgen/verify.cjs --offline` 或等价的 `runGameTestServer` 检查纳入发布门禁。单独依赖 `gradlew test` 会得到成功状态，但不会覆盖当前主要测试集合。

#### 3. 工作区仍处于未收尾状态

`git status --short` 显示大量音频迁移产生的修改、删除和未跟踪文件。当前状态符合前序音频整合工作，但不适合作为发布版本的来源状态。

复现命令如下。

```powershell
git status --short
git diff --check
```

建议在发布前完成一次审阅、提交和标签操作，并记录最终 JAR 的 SHA-256。音频包和 `artifacts/builds` 目录目前被 `.gitignore` 忽略，发布所需文件需要单独确认保存和上传。

### 低风险

#### 4. 发布仓库写法触发 Gradle 弃用警告

`build.gradle:247` 使用了旧式 Groovy 写法。

```groovy
url "file://${project.projectDir}/repo"
```

执行 `.\gradlew.bat compileJava test check build --no-daemon --warning-mode all` 时，Gradle 9.2.1 报告该写法将在 Gradle 10 移除。

建议改为显式赋值写法。

```groovy
url = uri("file://${project.projectDir}/repo")
```

本次任务没有修改主源码，因此该建议保留到后续收尾提交。

#### 5. 模组发布元数据没有正式主页、问题追踪地址和模组图标

`src/main/templates/META-INF/neoforge.mods.toml` 中 `issueTrackerURL`、`displayURL` 和 `logoFile` 仍是注释状态。当前 JAR 根目录没有模组 logo 文件。

这不会阻止 NeoForge 加载模组，但会影响模组列表中的识别度和发布页面的完整性。建议在标识设计完成后，把正式图标放入 JAR 根目录，并补充可长期访问的主页和问题反馈地址。

## 通过项目

### Gradle 配置

- `build.gradle` 使用 NeoForge ModDev Gradle `2.0.150`
- `gradle.properties` 指定 Minecraft `1.21.1`
- NeoForge 版本为 `21.1.268`
- Java toolchain 为 Java 21
- 模组 ID 为 `pyrion`
- 模组版本为 `0.1.0-alpha.1`
- Curios `9.6.1` 作为必需依赖写入模组元数据
- Flywheel 作为客户端可选依赖写入模组元数据
- Create 作为可选联动处理，README 和源码均使用运行时检测

### 构建结果

以下命令全部成功。

```powershell
.\gradlew.bat tasks --all --no-daemon
.\gradlew.bat compileJava test check build --no-daemon --warning-mode all
```

构建结果包括以下内容。

- `compileJava` 成功
- `processResources` 成功
- `jar` 成功
- `check` 成功
- `test` 返回 `NO-SOURCE`
- JAR 打包检查没有发现开发测试类或本地路径引用

### 主资源和音频

当前资源审计结果如下。

- `sounds.json` 事件数量为 139
- `PyrionSounds.java` 注册事件数量为 139
- Java 注册名与 `sounds.json` 对照结果为 139 对 139
- `sounds.json` 引用的音频文件缺失数量为 0
- 模组资源 OGG 数量为 287
- 模组资源音频大小为 7,702,476 bytes
- 当前 JAR 中 OGG 数量为 287
- 当前 JAR 中旧音频目录数量为 0
- 当前 JAR 中 WAV、FLAC、MP3 数量为 0

### 资源与数据审计

`node tools/alpha-audit.cjs` 通过，结果如下。

```text
json: 1833
blocks: 164
models: 1006
locales: 5
translations: 836
journal: 547
recipes: 172
unlocked: 118
loot: 178
issues: 0
```

### 独立引擎与世界生成验证

`node tools/boss/verify.cjs` 通过。首领引擎探针覆盖阶段、阈值、恢复、几何、跳跃、脉冲归属、计数器和通道过期。

`node tools/worldgen/verify.cjs --offline` 通过。输出包含 `All 270 required tests passed` 和 `BUILD SUCCESSFUL`。

## 实际检查过的文件

### 构建和元数据

- `build.gradle`
- `gradle.properties`
- `settings.gradle`
- `.gitignore`
- `src/main/templates/META-INF/neoforge.mods.toml`
- `src/main/resources/pyrion.mixins.json`
- `README.md`
- `ASSETS.md`
- `src/boss-engine/build.gradle`
- `src/boss-engine/settings.gradle`
- `src/effects-engine/build.gradle`
- `src/effects-engine/settings.gradle`

### 源码和资源

- `src/main/java/`
- `src/boss-engine/src/main/java/`
- `src/effects-engine/src/main/java/`
- `src/main/resources/`
- `src/main/resources/assets/pyrion/sounds.json`
- `src/main/resources/assets/pyrion/sounds/final/`
- `src/main/resources/data/`
- `src/main/resources/assets/pyrion_journal/lang/`

### 测试和验证入口

- `tools/alpha-audit.cjs`
- `tools/boss/verify.cjs`
- `tools/boss/EngineProbe.java`
- `tools/worldgen/verify.cjs`
- `tools/worldgen/compare.cjs`
- `tools/worldgen/tests/`
- 34 个 `src/main/java/dev/kansamu/pyrion/*GameTest.java`

### 构建产物

- `build/libs/pyrion-0.1.0-alpha.1.jar`
- `artifacts/builds/pyrion-0.1.0-alpha.1.jar`
- `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`

## 实际运行过的命令

```powershell
git status --short
Get-ChildItem -Recurse -Force
Get-Content build.gradle
Get-Content gradle.properties
Get-Content settings.gradle
Get-Content src/main/templates/META-INF/neoforge.mods.toml
Get-Content README.md

.\gradlew.bat tasks --all --no-daemon
.\gradlew.bat compileJava test check build --no-daemon --warning-mode all
.\gradlew.bat dependencies --configuration runtimeClasspath --no-daemon --console=plain

node tools/alpha-audit.cjs
node tools/boss/verify.cjs
node tools/worldgen/verify.cjs --offline

jar tf build/libs/pyrion-0.1.0-alpha.1.jar
jar tf artifacts/builds/pyrion-0.1.0-alpha.1.jar
Get-FileHash build/libs/pyrion-0.1.0-alpha.1.jar -Algorithm SHA256
Get-FileHash artifacts/builds/pyrion-0.1.0-alpha.1.jar -Algorithm SHA256
git diff --check
```

另外执行了 PowerShell 资源审计，解析 `sounds.json`，对照 `PyrionSounds.java` 注册名，检查 287 个 OGG、JAR 内音频目录、旧格式音频和旧音频路径。

