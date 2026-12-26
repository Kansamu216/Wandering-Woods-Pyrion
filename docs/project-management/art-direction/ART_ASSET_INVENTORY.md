# Wandering Woods: Pyrion 美术重制资产盘点

更新时间为 2026 年 12 月 26 日。

## 盘点结论

当前方块纹理大多已经使用 16×16，实体纹理主要使用 64×64 或 128×128。项目的主要问题集中在形状语言、配色关系、材质表达和资产之间的统一性。继续提高分辨率无法单独解决这些问题。

本次盘点把高频出现、能代表项目世界观和玩法的资产列为第一批重制对象。功能逻辑、注册名、配方、掉落、碰撞和战斗行为暂时保持不变。

## 12 个代表资产

| 编号 | 资产 | 当前资源范围 | 重制重点 | 当前状态 |
| --- | --- | --- | --- | --- |
| 01 | 燃素晶体 | `textures/item/pyrion_crystal.png`、`models/item/pyrion_crystal.json`，以及 `pyrion_ore` 的方块资源 | 建立燃素的核心形状、暖光色阶和矿物识别度 | 待重绘 |
| 02 | 燃素钢剑 | `textures/item/pyrion_steel_sword.png`、`models/item/pyrion_steel_sword.json`、`models/item/pyrion_steel_sword_held.json` | 建立玩家装备的轮廓、握持方向和机械材质规则 | 待重绘 |
| 03 | 云冠树 | `cloudcrown_log`、`cloudcrown_leaves`、`cloudcrown_sapling` 的方块状态、模型和纹理 | 建立森林主树种的树皮、叶片层次和枝干比例 | 待重绘 |
| 04 | 金色草皮 | `blockstates/golden_sod.json`、`models/block/golden_sod.json`、`textures/block/golden_sod*.png` | 建立地表颜色、土层侧面和远景重复节奏 | 待重绘 |
| 05 | 蜂蜜帽与面纱帽 | `honey_cap`、`honey_cap_block`、`veil_cap_block` 的方块状态、模型和纹理 | 建立菌类的轮廓差异、菌褶结构和发光强度 | 待重绘 |
| 06 | 晶兰 | `crystal_orchid` 的方块状态、模型、物品模型和多种样本纹理 | 建立花朵与宝石样本的颜色关系和开合状态 | 待重绘 |
| 07 | 锻造台 | `blockstates/forging_table.json`、`models/block/forging_table.json`、`textures/block/forge/` | 减少零散材质，明确木、铜、陶、钢和燃素的结构层级 | 待重绘 |
| 08 | 燃素灯 | `PyrionLantern.java`、`LanternRenderer.java`、`pyrion_lantern` 方块资源和灯冠纹理 | 建立移动光源的结构、发光区域和远距离识别度 | 待重绘 |
| 09 | 水车 | `DriveBlock.java`、`DriveRenderer.java`、`water_wheel` 方块资源 | 建立木轮、铜轴、绑带和水流的低复杂度模型组合 | 待重绘 |
| 10 | 树皮獾 | `BadgerRenderer.java`、`textures/entity/bark_boar.png`、`textures/entity/silk_hare.png` | 修正生物轮廓、背部菌类和条纹材质的统一性 | 待重绘 |
| 11 | 冠角鹿王 | `CrownStagRenderer.java`、`WoodlandModel.java`、鹿王使用的实体纹理和特效色 | 建立首领的树皮、苔藓、骨角、燃素饰物和攻击特效关系 | 待重绘 |
| 12 | 燃素手记界面 | `textures/gui/field_journal.png`、`journal_brass.png`、`journal_plates.png`、`journal_sketches.png`、`textures/item/workshop_guide.png` | 建立手记作为世界观核心界面的纸张、铜件、标记和图标规则 | 待重绘 |

## 第二批候选

第一批完成并通过验收后，再处理以下资产。

- 洛萨禁卫、深沟雷鳗和潮生双锋
- 机械釜、燃素高炉和装配台
- 其他四种树种及其木板套件
- 五区的岩石、冰层、珊瑚和矿石套件
- 其余普通生物和装备套件

## 当前文件观察

- 方块纹理的基础规格已经适合手工像素重绘
- 锻造台使用了大量 `textures/block/forge/` 材质，重制时需要先做材质合并和结构层级整理
- 冠角鹿王主要由 Java 模型和颜色分层驱动，重制重点会落在轮廓、颜色分区和特效配色
- 洛萨生物使用 128×128 实体纹理和独立发光层，暂时放入第二批以避免首批范围膨胀
- `pyrion_lantern` 的基础方块模型为空，视觉主要由客户端渲染器提供。重制时需要同时检查模型和渲染器

