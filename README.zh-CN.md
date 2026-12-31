# 漂泊之森：燃素 · Forge 1.20.1

[移植进度](ports/1.20.1-forge/README.md) · [1.21.1 主线](https://github.com/Kansamu216/Wandering-Woods-Pyrion/tree/1.21.1) · [English](README.md)

**开发中 · Alpha 9**。这个分支提供 Forge 1.20.1 源码，还没有发布对应的 JAR。下载页的 Beta 1 适用于 NeoForge 1.21.1。

工坊、五区和五场首领战已接入。地形生成、首领动作与判定、自动化和多人体验仍在调整。

## 构建与试玩

Forge 工程位于 [ports/1.20.1-forge](ports/1.20.1-forge)。仓库根目录保留了旧版 NeoForge 工程，构建 Forge 时请先切换目录。

使用 JDK 25 运行 Gradle，并为工具链安装 JDK 17。

~~~powershell
cd ports/1.20.1-forge
.\gradlew.bat clean build portingAcceptance
~~~

游戏使用 Java 17 和 Forge 47.4.20。将该子目录下 **build/libs** 的成品放入 mods，建议使用新存档。JEI 可选。机械动力、Flywheel 和 Curios 的联动还在完善。

[测试记录](ports/1.20.1-forge/docs/FORGE_1201_ACCEPTANCE.md) · [已知差异](ports/1.20.1-forge/PORTING_GAP_REPORT.md) · [代码许可](LICENSE) · [素材许可](LICENSE-ASSETS.md)
