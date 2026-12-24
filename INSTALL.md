# 漂泊之森：燃素 · 安装与升级

[打开 Alpha 4 下载页](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-alpha.4) · [返回首页](README.md)

## 首次安装

1. 使用 Java 21，创建 Minecraft Java 1.21.1 实例，安装 [NeoForge](https://neoforged.net/) 21.1.268 或更新的 21.1.x。
2. 下载适配 NeoForge 1.21.1 的 [Curios API](https://modrinth.com/mod/curios) 9.x，最低 9.6.1。将其放入当前实例的 `mods` 文件夹。
3. 从 Release 的 Assets 中选一个本体 JAR，放入同一个 `mods` 文件夹。GitHub 自动生成的 Source code 压缩包供开发使用。
4. 启动游戏，在模组列表中确认有 `pyrion` 和 `curios`。建议开启结构生成，新建世界。第一次进入会拿到《燃素手记》，手持右键打开。

| 文件 | 放置位置 | 适用情况 |
| --- | --- | --- |
| `pyrion-0.1.0-alpha.4-full.jar` | `mods` | 开箱即用，含 23 首配乐 |
| `pyrion-0.1.0-alpha.4-lite.jar` | `mods` | 保留战斗、交互、工坊、环境声和 16 段短乐句，沿用游戏的背景音乐选择 |
| `pyrion-soundtrack-0.1.0-alpha.4.zip` | 客户端 `resourcepacks` | 轻量版可选，补回同一套 23 首配乐 |

**两个本体的模组 ID 都是 `pyrion`，同一实例只能装一个。** 两版玩法与音效一致。Alpha 4 为减小下载体积，绝大多数音频采用 8 kHz 采样率，高频细节较上一版减少。

## 启用独立配乐

仅轻量版客户端需要这一步。保留 ZIP 文件名和扩展名，无需解压。在「选项 → 资源包」中将 **Pyrion Soundtrack** 移至已选列表，点击「完成」。关闭资源包即可停用长配乐，战斗预警、环境音和短乐句仍会播放。

若列表里找不到它，用游戏里的「打开资源包文件夹」确认路径。配乐包依赖 Alpha 4 本体的加载器。进入工坊、林门或首领场地后再检查效果，并确认「音乐和声音」里的音乐音量已打开。

## 联机与可选附属

- 客户端与服务端均安装同版本本体和 Curios。服务器推荐轻量版，配乐 ZIP 只需装在玩家客户端。
- [Pyrion Combat 0.1.0-alpha.8](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-alpha.8) 提供闪避、格挡反击和战技，联机建议两端安装。
- [Pyrion Kinetics 0.3.0-alpha.5](https://github.com/Kansamu216/Pyrion-Engine/releases/tag/kinetics-v0.3.0-alpha.5) 仅客户端安装，内置 Flywheel 1.0.7。使用 Iris 光影时可提供飞轮适配。已有 Iris Flywheel Compat 时，Kinetics 会让出对应的渲染后端。
- 机械动力（Create）提供机械联动和思索，已附带 Flywheel。无论是否使用 Kinetics，都无需为本体单独下载飞轮。Boss 和特效引擎已经随本体提供。

## 升级与回退

先退出游戏并停止服务器，备份存档和原模组文件。移走旧版 `pyrion` 本体，再放入新的 Full 或 Lite。若从轻量版切换为完整版，可以同时停用独立配乐包。保留仍需使用的 Combat 和 Kinetics 附属。

发现异常时可下载 [Alpha 3](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-alpha.3)，配合升级前的存档备份回退。[反馈问题](https://github.com/Kansamu216/Wandering-Woods-Pyrion/issues)时请注明本体版本、Full 或 Lite、资源包和附属组合，并附上相关日志。
