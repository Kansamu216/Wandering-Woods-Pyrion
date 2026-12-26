# Forge 1.20.1 Optional API Build Report

## Scope

- 工程目录：`C:\Users\26703\Documents\Codex\2026-12-20\new-chat-3\ports\1.20.1-forge`
- 验证日期：2026-12-26
- Forge：`1.20.1-47.4.20`
- Java：JDK 25.0.3
- 未修改 `D:\Minecraft-1.21.1-Mod`
- 未推送 GitHub

本次探针只在 `-PwithOptionalApis` 存在时加入 `src/optional/java`。默认构建不会编译或打包这些类。

## Optional dependency coordinates

| API | Gradle coordinate | 解析结果 | 版本限制或备注 |
|---|---|---|---|
| Create | `com.simibubi.create:create-1.20.1:6.0.8-291:slim` | 成功 | `mods.toml` 的可选 Create 约束为 `[6.0,7)`。该版本的默认坐标 POM 没有可用主 JAR，必须使用 `slim` classifier |
| Curios | `top.theillusivec4.curios:curios-forge:5.14.1+1.20.1` | 成功 | `mods.toml` 的可选 Curios 约束为 `[5.14,6)` |
| JEI common API | `mezz.jei:jei-1.20.1-common-api:15.75.0.244` | 成功 | 仅作为可选编译 API 使用，没有加入 `mods.toml` 运行时依赖 |
| JEI Forge API | `mezz.jei:jei-1.20.1-forge-api:15.75.0.244` | 成功 | 依赖同版本 JEI common API，没有加入 `mods.toml` 运行时依赖 |
| Flywheel | `dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.6` | 成功 | 仅作为可选编译 API 使用，没有加入 `mods.toml` 运行时依赖 |
| Minecraft | `1.20.1` | 成功 | `mods.toml` 约束为 `[1.20.1]` |
| Forge | `47.4.20` | 成功 | `mods.toml` 约束为 `[47,48)` |

## Probes

| 文件 | 最小 API 使用 |
|---|---|
| `src/optional/java/dev/kansamu/pyrion/optionalapi/CreateApiProbe.java` | 引用 `Create.ID`，调用 `Create.asResource(...)` |
| `src/optional/java/dev/kansamu/pyrion/optionalapi/CuriosApiProbe.java` | 引用 `CuriosApi.MODID`，调用 `CuriosApi.getSlot(...)` |
| `src/optional/java/dev/kansamu/pyrion/optionalapi/JeiApiProbe.java` | 实现 `IModPlugin`，使用 `@JeiPlugin` 并返回插件 UID |
| `src/optional/java/dev/kansamu/pyrion/optionalapi/FlywheelApiProbe.java` | 引用 `Flywheel.ID` |

## Dependency resolution

### Default classpath

Command:

```text
.\gradlew.bat dependencies --configuration compileClasspath --offline --console=plain
```

Result: `BUILD SUCCESSFUL`

默认 `compileClasspath` 只有 Forge 1.20.1 及其传递依赖。

### Optional classpath

Command:

```text
.\gradlew.bat dependencies --configuration compileClasspath --offline -PwithOptionalApis --console=plain
```

Result: `BUILD SUCCESSFUL`

关键解析结果：

```text
+--- com.simibubi.create:create-1.20.1:6.0.8-291
+--- top.theillusivec4.curios:curios-forge:5.14.1+1.20.1
+--- mezz.jei:jei-1.20.1-common-api:15.75.0.244
+--- mezz.jei:jei-1.20.1-forge-api:15.75.0.244
+--- dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.6
\--- net.minecraftforge:forge:1.20.1-47.4.20
```

初始离线探测发生在依赖尚未下载时。那次结果把四个可选依赖显示为 `FAILED`，原因是本地缓存没有对应 JAR。联网解析并完成一次可选构建后，实际 JAR 已进入 Gradle 缓存，最终离线依赖解析成功。

## Build results

### Default offline build

Command:

```text
.\gradlew.bat clean build --offline --console=plain
```

Result: `BUILD SUCCESSFUL`

产物检查结果：

- `build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar` 成功生成
- JAR 中没有 `dev/kansamu/pyrion/optionalapi/` 类

### Optional API build

Command:

```text
.\gradlew.bat clean build -PwithOptionalApis --console=plain
```

Result: `BUILD SUCCESSFUL`

产物检查结果：

- 同名 JAR 成功生成
- JAR 中包含以下四个探针类

```text
dev/kansamu/pyrion/optionalapi/CreateApiProbe.class
dev/kansamu/pyrion/optionalapi/CuriosApiProbe.class
dev/kansamu/pyrion/optionalapi/JeiApiProbe.class
dev/kansamu/pyrion/optionalapi/FlywheelApiProbe.class
```

## Compile errors and warnings

最终可选 API 编译没有错误。

出现的警告：

- 现有 `PyrionForge.java` 使用的 `FMLJavaModLoadingContext.get()` 已标记为过时
- JEI 探针使用的 `ResourceLocation(String, String)` 构造器已标记为过时
- Curios 探针触发了弃用 API 提示
- ForgeGradle 输出 `Renamer Gradle not present with legacy Forge version`，没有阻止构建

## Failed approaches and version/tooling limits

1. 直接使用 Create 的无 classifier 坐标时，POM 可以解析，但没有可供编译器使用的默认主 JAR。改为同版本 `slim` classifier 后成功。
2. `fg.deobf(...)` 在本工程的 ForgeGradle 7.0.42 扩展上不存在，配置阶段失败。
3. `net.minecraftforge.renamer` 的尝试要求 Java 8 工具链。当前机器只有 JDK 21 和 JDK 25，因此移除该转换层，直接使用已经可读取的官方命名 JAR 做 `compileOnly` 探针。
4. 最初使用 JDK 21 配置工程时，ForgeGradle 的 Mavenizer 要求 Java 25。最终构建统一使用 JDK 25。

## Conclusion

`-PwithOptionalApis` 现在可以解析并编译 Create 6.0.8-291、Curios 5.14.1+1.20.1、JEI 15.75.0.244 和 Flywheel 1.0.6 的最小 API 探针。默认离线最小工程仍可独立构建，且默认产物不包含可选探针。
