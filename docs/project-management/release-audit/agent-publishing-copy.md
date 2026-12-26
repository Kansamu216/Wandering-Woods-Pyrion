# Wandering Woods: Pyrion 公开发布文案与宣传准备审计

审计日期为 2026 年 12 月 26 日。本文件只记录发布审计结果，不改写现有 README、项目状态文档或音频说明。

## 审计结论

项目已经具备发布页面所需的主体内容，当前最适合标记为早期测试版。

发布页面可以确认以下内容。

- 项目名称为 `漂泊之森：燃素`，英文名为 `Wandering Woods: Pyrion`
- 模组 ID 为 `pyrion`
- 当前版本为 `0.1.0-alpha.1`
- Minecraft 版本为 `1.21.1`
- NeoForge 基线为 `21.1.268`
- Java 运行环境为 21
- Curios API 为必需依赖，版本范围为 `9.6.1` 至小于 `10`
- Flywheel 为可选客户端依赖，版本范围为 `1.0.7` 至小于 `2.0`
- 源代码采用 MIT 许可证
- 原创美术、模型、贴图和声音的再利用需要遵循 [ASSETS.md](../../../ASSETS.md) 中的授权说明
- 已验证构建包名称为 `pyrion-0.1.0-alpha.1.jar`
- 当前已验证模组 JAR 约为 11.60 MB，其中音频资源约为 7.35 MB
- 轻量音频整理包约为 18.35 MB，位于 `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`

公开页面仍有若干字段需要补齐或确认。最重要的两个事项是确定 Create 联动的正式支持范围，以及明确音频 ZIP 是否作为附加资料。模组 JAR 已经包含游戏内所需的音频资源，平台玩家通常只需要下载模组 JAR。

## 统一项目身份

| 字段 | 当前值 | 发布建议 |
| --- | --- | --- |
| 中文名称 | 漂泊之森：燃素 | CurseForge、Modrinth 和 GitHub Release 统一使用 |
| 英文名称 | Wandering Woods: Pyrion | 平台标题建议使用这一版本 |
| 模组 ID | `pyrion` | 保持不变 |
| 当前版本 | `0.1.0-alpha.1` | 明确标注为 Alpha |
| Minecraft | `1.21.1` | 只填写 `1.21.1` |
| NeoForge | `21.1.268` 基线 | 公开页面填写 `21.1.268 or newer within the 1.21.1 line`，前提是发布前完成后续版本验证 |
| Java | 21 | 放入安装要求 |
| 必需依赖 | Curios API `9.6.1` 至小于 `10` | 平台依赖栏和安装说明都要列出 |
| 可选依赖 | Flywheel `1.0.7` 至小于 `2.0` | 说明 Create 会提供自己的 Flywheel |
| 可选联动 | Create、JEI、森罗物语、机械动力航空学 | 当前工程支持相关代码或说明，但依赖版本矩阵还不完整 |
| 作者 | Kansamu | 与模组元数据一致 |
| 源码许可证 | MIT | 只描述源码许可范围 |
| 素材许可 | 见 `ASSETS.md` | 公开页面需要单独声明素材复用限制 |
| 官网 | `https://kansamu216.github.io/Wandering-Woods-Pyrion/` | 可作为项目主页和截图图鉴链接 |
| 问题反馈 | 未填写 | 需要补 GitHub Issues 或其他固定反馈入口 |

## 当前功能概览

以下内容可以作为公开宣传的事实基础，来源主要是 [README.md](../../../README.md)、[PROJECT_STATUS.md](../PROJECT_STATUS.md) 和当前源码。

### 探索内容

- 通过燃素手记引导开局、研究、炼金和探索路线
- 探索维拉密林、洛萨沉城、埃兰群岛、索瓦雪国和地热峡谷五个区域
- 体验巨树、地下洞穴、暗河、沉城、水下区域、雪地和地热峡谷地形
- 发现区域特产，并将材料加工成样品、核心、装备和工具
- 使用燃素图腾进入林门区域，并通过返程门返回主世界

### 工坊与成长

- 采集粗燃素矿，制作燃素晶石和燃素钢
- 使用熔炼炉、高炉、曲柄、管道、罐、凝结室和研究台推进生产
- 通过炼金和研究系统解锁特产加工、装备核心和高级配方
- 制作燃素钢装备、驱动装备、专用工具、武器、护盾和饰物
- 可选接入机械动力相关的动力、传动、粉碎和航空联动

### 战斗与首领

- 维拉密林包含冠角鹿王和燃素锻造傀儡两场首领挑战
- 洛萨沉城包含洛萨禁卫、深沟雷鳗和潮生双锋三场水下挑战
- 首领战包含阶段、招式、躲避窗口、反制、首领提示和奖励结算
- 当前轻量音频资源已经接入环境声、工坊音效、首领音效和首领音乐

### 视觉与联动

- 支持原生渲染路径
- 可选使用 Flywheel 进行实例化渲染
- 客户端画质可在 `AUTO`、`LOW`、`BALANCED`、`HIGH` 和 `ULTRA` 之间选择
- JEI、Create、森罗物语和机械动力航空学提供可选联动内容

## 发布平台字段清单

| 字段 | 当前状态 | 缺口或风险 | 建议处理 |
| --- | --- | --- | --- |
| 项目标题 | 已有中英文名称 | 两种语言的标点和排序需要固定 | 使用 `Wandering Woods: Pyrion` 作为平台标题，中文名放在简介首行 |
| 版本号 | 已有 `0.1.0-alpha.1` | 尚未确认是否作为正式公开版本 | 若发布首个公开测试版，沿用该版本并明确 Alpha |
| 游戏版本 | 已有 `1.21.1` | 不能扩写成整个 1.21 系列 | 只选择 Minecraft 1.21.1 |
| 模组加载器 | 已有 NeoForge | README 中使用“NeoForge 21.1.268 起”，没有说明测试基线 | 写明 NeoForge 21.1.268，后续版本兼容性需要单独验证 |
| Java 版本 | 已有 Java 21 | 平台字段和安装说明可能遗漏 | 放入安装要求和故障排查 |
| Curios 依赖 | 元数据声明为必需 | README 使用“9.x”和最低版本，平台玩家可能误解为任意 9.x | 使用 `Curios API 9.6.1 or newer, below 10` |
| Flywheel 依赖 | 元数据声明为可选客户端依赖 | Create 会自带 Flywheel，重复安装可能造成冲突 | 明确写成可选项，并说明使用 Create 时无需另装 Flywheel |
| Create 依赖 | 工程有编译和运行联动路径 | 没有平台元数据声明，也缺少稳定支持矩阵 | 在确认版本前只写“可选联动”，不要写“完整兼容” |
| JEI 依赖 | 代码按可选 API 使用 | 没有平台元数据声明 | 写成可选联动 |
| 许可证 | 模组元数据为 MIT | MIT 不能自动覆盖原创素材 | 同时链接 `LICENSE` 和 `ASSETS.md` |
| 项目主页 | README 有图鉴站点 | `displayURL` 仍为空 | 发布平台填写图鉴站点，发布后再考虑写入模组元数据 |
| 问题反馈 | 未见固定反馈地址 | 玩家无法确认反馈入口 | 创建或确认 GitHub Issues 地址后再发布 |
| Logo | 未发现专用平台图标或封面文件 | `logoFile` 为空，现有 `icon_*.png` 是游戏内材质 | 制作独立项目标识、方形图标和横幅 |
| 截图 | `docs/media` 有大量区域和物品图片 | 尚未整理成发布页精选图 | 选择区域、工坊、首领、装备和界面截图各一组 |
| 视频 | 项目记录中存在本地研究视频和演示导出 | 大部分不适合直接作为公开链接 | 只使用已确认可公开访问的视频 |
| 更新日志 | 没有独立的公开版 Changelog | 玩家无法快速了解首版内容 | 在 GitHub Release 和平台版本页各写一份短变更记录 |
| 安装说明 | README 内容完整但偏开发记录 | 平台玩家需要更短的安装流程 | 只保留依赖、放置位置、新建世界和 Alpha 提醒 |
| 已知问题 | 分散在 README 和研究记录 | 平台页面没有集中列出 | 发布页增加已知问题和测试范围 |
| 文件校验 | 当前本地 JAR 已有内部验证 | 没有公开 SHA-256 字段 | 发布时记录最终上传文件的 SHA-256 |
| 音频附件 | ZIP 在项目目录中存在且被 Git 忽略 | 容易被误认为安装必需包 | 平台只上传模组 JAR，音频 ZIP 作为可选附加资料或不公开 |

## 容易误导的表述

### Create 版本描述存在冲突

`build.gradle` 使用 Create `6.0.11-346` 作为编译 API。README 的航空学联动说明写的是 Create `6.0.10`、Sable `2.0.6` 和 Flywheel `1.0.7` 的测试组合，并额外说明 Create `6.0.11` 会触发航空学随附 Simulated 的冲突。

平台文案暂时不要写成“支持 Create 6.0.11”或“支持所有 Create 6.x”。发布前需要固定一套可复现的运行组合，并说明以下内容。

- Pyrion 单独运行时是否稳定
- 只安装 Create 时的支持范围
- 安装 Create 和独立 Flywheel 时是否需要移除重复的 Flywheel
- 机械动力航空学与 Sable 的具体版本
- Create `6.0.10` 和 `6.0.11` 是否都需要列为已知差异

在矩阵确认前，建议使用“Create、JEI 和机械动力航空学为可选联动，具体版本以发布说明为准”。

### 音频 ZIP 的定位容易被理解为必需文件

`audio/README.md` 同时说明模组资源已经包含选定音频，又写着玩家只需要处理 `Wandering-Woods-Pyrion-Audio-Release.zip`。这会让玩家误以为下载模组后还要安装一个音频包。

建议发布页面采用以下解释。

> 模组 JAR 已包含游戏运行所需的轻量音频资源。`Wandering-Woods-Pyrion-Audio-Release.zip` 是独立的音频整理包，供素材归档和试听使用。安装模组时不需要额外下载它。

为了保持安装流程只有一个文件，CurseForge、Modrinth 和 GitHub Release 建议只上传最终模组 JAR。若需要公开音频整理包，应将它标记为可选附件，并避免把它放进依赖或安装步骤。

### “NeoForge 21.1.268 起”需要限制在 Minecraft 1.21.1

项目元数据对 Minecraft 使用精确范围 `[1.21.1]`，对 NeoForge 使用 `[21.1.268,)`。公开页面应同时写清楚两层限制，避免玩家把它理解为可运行在 Minecraft 1.21.2 或其他版本。

建议使用以下措辞。

> Minecraft 1.21.1 only. Requires NeoForge 21.1.268 or newer in the Minecraft 1.21.1 line.

### “完整测试”需要说明测试边界

项目拥有资源审计、GameTest、首领验证和世界生成验证工具。现有研究记录也说明部分测试使用预置材料、目标区块或模拟生存玩家，尚未完成从空背包出发且不使用传送的连续五区通关，也没有完整覆盖多人网络延迟和所有客户端文字排版。

宣传文案可以写“通过自动化资源、配方、世界生成和首领机制测试”。建议避免写成“所有内容已经完整实机验证”。

### 迁移文档不适合作为公开链接

`MIGRATION.md` 和部分 `design/combat` 记录包含本机绝对路径、历史会话目录、内部提交和迁移决策。这些内容适合项目维护，不适合出现在 CurseForge、Modrinth 或 GitHub Release 的玩家导航中。

公开页面应只链接以下内容。

- `README.md`
- 项目图鉴站点
- `LICENSE`
- `ASSETS.md`
- 发布版 Changelog
- Issue Tracker

## 建议的短描述

### 中文短描述

在《漂泊之森：燃素》中探索五个异域区域，研究燃素炼金，搭建工坊，打造燃素钢装备，并挑战五场拥有独立机制的首领战。

### English short description

Explore five regions, research Pyrion alchemy, build a living workshop, forge Pyrion steel gear, and face five boss encounters with distinct mechanics.

## 建议的 CurseForge 或 Modrinth 长描述

以下内容适合放入平台项目描述。依赖版本和反馈链接确认后再发布。

```markdown
# Wandering Woods: Pyrion

Wandering Woods: Pyrion is an exploration, alchemy, workshop, and boss-combat mod for Minecraft 1.21.1 on NeoForge.

Begin with a field journal and three Pyrion crystals. Explore five regions, gather local materials, research new reactions, and build the workshop needed to refine Pyrion steel. Machines, pipes, tanks, condensers, driven equipment, curios, and optional Create integrations support a longer survival progression.

The world includes the Veyra Woodland, Lossa Sunken City, Elan Isles, Sova Snowlands, and the Geothermal Canyon. Each region adds terrain, resources, flora, fauna, structures, and exploration routes. The Veyra Woodland and Lossa Sunken City contain five boss encounters in total, including the Crown Stag, Forge Golem, Lossa Guardian, Deep Trench Eel, and Tidespawn Twin Fins.

The mod includes a field journal, research and alchemy systems, Pyrion processing, workshop machines, driven armor and tools, curios, regional materials, client rendering options, and integrated sound effects and boss music.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.268 or newer within the Minecraft 1.21.1 line
- Java 21
- Curios API 9.6.1 or newer, below 10

Flywheel, Create, JEI, and other integrations are optional. Create provides its own Flywheel. Check the release notes for the tested integration versions.

## Alpha notice

This is an early test release. A new world is recommended. Enable structure generation. Existing worlds may require newly generated chunks to see updated terrain and structures. Some multiplayer balance, network-latency behavior, and full client presentation checks are still in progress.

## License

The source code is available under the MIT License. Original artwork, textures, models, and sounds have separate reuse terms described in `ASSETS.md`.
```

## 建议的 GitHub Release 文案

### 标题

`Wandering Woods: Pyrion 0.1.0-alpha.1 · First public alpha`

### 正文

```markdown
## Wandering Woods: Pyrion 0.1.0-alpha.1

This is the first public alpha for Wandering Woods: Pyrion.

### Included

- Five explorable regions with custom terrain, resources, flora, fauna, and structures
- Field journal, research, alchemy, and Pyrion processing progression
- Workshop machines, pipes, tanks, condensers, driven equipment, curios, and tools
- Five boss encounters across the Veyra Woodland and Lossa Sunken City
- Boss phases, encounter hints, rewards, combat effects, and integrated audio
- Native rendering path with optional Flywheel support
- Five language files and resource audit coverage

### Requirements

- Minecraft 1.21.1
- NeoForge 21.1.268 or newer within the Minecraft 1.21.1 line
- Java 21
- Curios API 9.6.1 or newer, below 10

### Before playing

- Create a new world for the cleanest first playthrough
- Enable structure generation
- Treat this release as an early alpha
- Review the tested optional integration versions before installing Create or related add-ons

The mod JAR contains the required lightweight in-game audio. The separate audio release ZIP is optional and does not need to be installed.
```

## 建议的 CurseForge 或 Modrinth 字段值

| 字段 | 建议值 |
| --- | --- |
| Project name | `Wandering Woods: Pyrion` |
| Display name | `漂泊之森：燃素` |
| Version name | `0.1.0-alpha.1` |
| Release type | Alpha |
| Game version | Minecraft 1.21.1 |
| Loader | NeoForge |
| Summary | `Explore five regions, research Pyrion alchemy, build a living workshop, forge Pyrion steel gear, and face five boss encounters with distinct mechanics.` |
| Author | Kansamu |
| License | MIT for source code, with asset terms in `ASSETS.md` |
| Required dependency | Curios API 9.6.1 or newer, below 10 |
| Optional dependencies | Flywheel, Create, JEI, and other integrations after version matrix confirmation |
| Primary download | `pyrion-0.1.0-alpha.1.jar` |
| Additional audio download | Do not list as required. Publish only as an optional archive if there is a clear reason |
| Homepage | `https://kansamu216.github.io/Wandering-Woods-Pyrion/` |
| Issue tracker | Add a confirmed GitHub Issues URL before publishing |

## 宣传素材准备清单

### 必须准备

- 独立方形项目图标
- 横幅或首图
- 一张五区总览图
- 一张燃素工坊图
- 一张研究手记或炼金界面图
- 一张装备或工具图
- 一张维拉密林首领战图
- 一张洛萨沉城水下首领战图
- 一段 20 至 60 秒的公开演示视频，或暂时不放视频
- 发布版 Changelog
- Issue Tracker

### 可选准备

- 中文和英文宣传短帖
- 首领音乐试听片段
- 工坊流程动图
- 五区地图或探索路线图
- 性能和渲染后端说明图

当前 `docs/media` 已有可用于筛选的区域、物品和首领图片。现有工程没有发现专用项目 Logo、平台图标或封面文件。游戏内的 `icon_*.png` 材质可以作为视觉参考，但不应直接当作最终平台标识。

## 发布前阻塞项

以下事项完成前，建议保持为内部收尾状态。

1. 确认 Create、Flywheel、JEI、机械动力航空学和 Sable 的正式支持版本矩阵。
2. 决定音频 ZIP 的公开方式，并在平台安装说明中明确它不是必需依赖。
3. 准备项目图标、横幅和精选截图。
4. 确认 GitHub Issues 或其他长期反馈入口。
5. 生成最终上传 JAR 后记录 SHA-256，并确认文件名与版本号一致。
6. 在干净的 Minecraft 1.21.1 NeoForge 实例中完成一次安装启动检查。
7. 用全新世界确认结构生成、首领入口、研究手记和首锭燃素钢流程。
8. 发布前复核素材许可、第三方依赖名称和公开截图来源。

## 公开文案的禁用表述

发布页面暂时不要使用以下说法。

- “支持所有 1.21 版本”
- “支持所有 Create 6.x 版本”
- “无需任何前置”
- “所有内容已经完整实机验证”
- “下载模组后还需要安装音频包”
- “所有美术、模型和声音都采用 MIT 许可”
- “五区已经完成无缺陷的连续生存通关”

这些表述与当前元数据、README、构建配置或素材许可范围不一致。

## 参考文件

- [README.md](../../../README.md)
- [项目状态](../PROJECT_STATUS.md)
- [迁移记录](../MIGRATION.md)
- [音频说明](../../../audio/README.md)
- [素材说明](../../../ASSETS.md)
- [音频事件映射](../../../audio/design/mod-sound-map.json)
- [最终音频导入脚本](../../../tools/audio/integrate-final-audio.ps1)
