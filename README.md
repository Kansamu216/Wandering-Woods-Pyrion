# 漂泊之森：燃素 · Wandering Woods: Pyrion

Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21 · 0.1.0-alpha.1

在工坊里把燃素晶石熔成液态燃素，用管道和燃素罐将它送入高炉。带上燃素钢装备，穿过传送门，在巨木林地采集鸣脂、探索盘根矿坑，前往翻船坞挑战背渡蟹。

Refine Pyrion crystals, forge steel equipment and explore the giant trees of the Wandering Woods. This is an early development build for NeoForge.

## 试玩

将构建出的模组 JAR 放入对应版本 NeoForge 实例的 `mods` 目录。建议用新存档体验世界生成，升级前备份存档。

- 用燃素工艺手册查看工坊操作。手持燃素图腾对空气右键，查看当前区块的燃素浓度。
- 在漂泊之森中手持图腾，潜行右键返回主世界。
- 已知问题是区块加载顺序可能影响局部林下植被的分布。

## 从源码构建

安装 JDK 21。在项目根目录运行 Gradle Wrapper，首次构建需要联网下载依赖。IntelliJ IDEA 用户可直接打开项目并将 Gradle JVM 设为 JDK 21。

| 任务 | Windows PowerShell | macOS / Linux |
| --- | --- | --- |
| 构建 | `.\gradlew.bat build` | `./gradlew build` |
| 启动开发客户端 | `.\gradlew.bat runClient` | `./gradlew runClient` |
| 运行 GameTest | `.\gradlew.bat --no-configuration-cache runGameTestServer` | `./gradlew --no-configuration-cache runGameTestServer` |

构建产物位于 `build/libs/`。遇到问题时，请在 Issues 中提供模组版本、复现步骤和实际表现，提交日志前请移除个人信息。

## 许可

项目源码采用 [MIT 许可证](LICENSE)。游戏内原创美术和声音素材的权利说明见 [ASSETS.md](ASSETS.md)。NeoForge 工程模板保留[原始许可](TEMPLATE_LICENSE.txt)。Gradle Wrapper 遵循 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)。
