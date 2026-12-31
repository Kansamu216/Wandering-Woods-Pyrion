# Wandering Woods: Pyrion · Forge 1.20.1

[Port overview](ports/1.20.1-forge/README.md) · [NeoForge 1.21.1](https://github.com/Kansamu216/Wandering-Woods-Pyrion/tree/1.21.1) · [简体中文](README.zh-CN.md)

**Alpha 9 · Source only.** This branch tracks the Forge port. The downloadable Beta 1 JAR requires NeoForge 1.21.1.

The workshop, five regions and five boss encounters are in place. Work continues on terrain generation, boss animations and hit detection, automation and multiplayer balance.

## Build and play

The Forge project lives in [ports/1.20.1-forge](ports/1.20.1-forge). The root project still targets an earlier NeoForge build. Run Gradle from the Forge directory with JDK 25 and keep JDK 17 available for the toolchain.

~~~powershell
cd ports/1.20.1-forge
.\gradlew.bat clean build portingAcceptance
~~~

Use Minecraft 1.20.1, Forge 47.4.20 and Java 17. Copy the remapped JAR from the port’s **build/libs** directory into **mods** and start a fresh world. JEI is optional. Create, Flywheel and Curios support is still partial.

[Acceptance results](ports/1.20.1-forge/docs/FORGE_1201_ACCEPTANCE.md) · [Known gaps](ports/1.20.1-forge/PORTING_GAP_REPORT.md) · [MIT code](LICENSE) · [CC BY 4.0 assets](LICENSE-ASSETS.md)
