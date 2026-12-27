# NEXT_CONTENT_SLICE_AUDIT

> 本文保留为 2026-12-26 的历史缺口审计。自 2026-12-27 起，本文中的端口现状、缺口文件和迁移顺序不再是当前状态。当前状态请查看 `PORTING_GAP_REPORT.md`、`README.md` 和 `MACHINE_MIGRATION_1201_FORGE_AUDIT.md`。

审计日期为 2026-12-26。本文是对 Minecraft 1.20.1 Forge 端口的只读内容缺口审计，审计期间没有修改源码、资源或构建文件。唯一新增文件应为本报告。

## 审计范围与参考工程

目标端口

- `ports/1.20.1-forge`

端口当前实际入口和注册文件

- `src/main/java/dev/kansamu/pyrion/forge/PyrionForge.java`
- `src/main/java/dev/kansamu/pyrion/forge/PyrionForgeRegistries.java`
- `src/main/java/dev/kansamu/pyrion/forge/PyrionForgeCapabilities.java`
- `src/main/java/dev/kansamu/pyrion/recipes/forge1201/PyrionForgeRecipeRegistries.java`
- `src/main/resources/assets/pyrion/lang/en_us.json`
- `src/main/resources/assets/pyrion/lang/zh_cn.json`
- `src/main/resources/data/pyrion/recipes/`

本地 1.21.1 主模组参考快照

- `C:/Users/26703/Documents/ChatGPT/Wandering-Woods-Pyrion`
- Git HEAD `6e7dc0a545c719120714d36cc7c4929479cf966d`
- HEAD 时间为 `2026-12-26 16:64:11 +0800`
- 提交说明为 `Refresh Alpha5 source commit`

交接文档记录的 `D:/Minecraft-1.21.1-Mod` 在当前环境中不可用，因此本次使用上述本地 Git 工程快照核对主线注册和资源。这个路径选择是本报告的审计前提。


## 当前源码核对摘要（2026-12-27）

- 端口已有 Kiln、钢炉、锻造台、装配台和 Brew Pot 的方块、BlockItem、方块实体和共享菜单注册。
- `WorkshopMachine` 已提供当前机器切片的三槽库存、基础处理、NBT 保存和 Forge `ITEM_HANDLER`。
- Brew Pot 已提供服务端水处理、玩家交互、NBT 保存以及 Forge `ITEM_HANDLER` 和 `FLUID_HANDLER`。
- `ForgeForgingRecipe`、serializer 和对应 GameTest 已存在。完整主线配方家族仍未迁移。
- 当前工作树包含 85 个 `@GameTest` 声明，分布在 20 个文件中。最新干净验收记录为 85 / 85 通过。

下面的原审计内容只用于说明当时的决策依据。
## 端口现状结论（历史快照）

历史审计结论如下。端口已经有普通物品、普通方块、Tank 基础切片、Research 配方、音频注册和资源完整性验证。2026-12-26 当时的 `PyrionForgeRegistries.java` 没有 Kiln、钢炉、锻造台或装配台的方块、BlockItem、方块实体或菜单注册，端口也没有这些机器的运行时 Java 类。

端口已经存在 `PyrionForgeCapabilities.java`，但它目前是 Tank 辅助实现，使用 `minecraft:water` 作为临时可接受流体。它不能直接作为主线 Pyrion 流体和机器端口的实现证据。

因此，下一批可以安全安排为分层迁移。先落地不依赖外部模组的物品、方块、BlockItem、静态模型、语言和原版 crafting/smelting 配方。机器控制器、自动化端口、Pyrion 流体和自定义配方必须在专门的 Forge 适配切片中完成。

## 优先级摘要

| 优先级 | 内容切片 | 可独立迁移程度 | 当前主要阻塞 |
| --- | --- | --- | --- |
| P0 | Kiln 核心方块的注册、BlockItem、静态资源、`kiln_core` 原版配方 | 高，适合先做静态可用切片 | 真实 Kiln 行为依赖多方块框架、方块实体、菜单和输出流体 |
| P0 | 钢炉方块的注册、BlockItem、静态资源、`pyrion_blast_furnace` 原版配方 | 中高 | 主线注册会选择 Create 替换，原生钢炉仍依赖多方块、Pyrion 流体和菜单 |
| P1 | 锻造台和装配台的方块注册、BlockItem、静态资源 | 中 | 两者依赖 `WorkshopFrame`、端口能力、方块实体、菜单和客户端渲染 |
| P1 | 锻造台与装配台的原版组装配方 | 低 | 配方输入包含端口尚未注册的物品、方块和流体系统 |
| P1 | `pyrion:forging` 钢制工具、武器和装备配方 | 低 | 依赖自定义 `ForgingPlan` serializer、Forge 适配、缺失材料和装备逻辑 |

## Slice 1：Kiln 核心静态内容

### 主线精确来源文件

注册和运行时来源

- `src/main/java/dev/kansamu/pyrion/Pyrion.java`
  - `CORE` 注册 ID 为 `kiln_core`
  - `KILN_BE` 注册 ID 为 `kiln`
  - `KILN_MENU` 注册 ID 为 `kiln`
  - `WORKSHOP_PORT` 将 `CORE` 纳入机器端口方块集合
- `src/main/java/dev/kansamu/pyrion/KilnBlock.java`
- `src/main/java/dev/kansamu/pyrion/Kiln.java`
- `src/main/java/dev/kansamu/pyrion/KilnMenu.java`
- `src/main/java/dev/kansamu/pyrion/KilnScreen.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopFrame.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopMachine.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopPort.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopItems.java`

主线精确资源和配方文件

- `assets/pyrion/blockstates/kiln_core.json`
- `assets/pyrion/models/item/kiln_core.json`
- `assets/pyrion/models/block/workshop/kiln_core_0.json`
- `assets/pyrion/models/block/workshop/kiln_core_0_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_1.json`
- `assets/pyrion/models/block/workshop/kiln_core_1_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_2.json`
- `assets/pyrion/models/block/workshop/kiln_core_2_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_3.json`
- `assets/pyrion/models/block/workshop/kiln_core_3_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_4.json`
- `assets/pyrion/models/block/workshop/kiln_core_4_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_5.json`
- `assets/pyrion/models/block/workshop/kiln_core_5_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_6.json`
- `assets/pyrion/models/block/workshop/kiln_core_6_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_7.json`
- `assets/pyrion/models/block/workshop/kiln_core_7_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_8.json`
- `assets/pyrion/models/block/workshop/kiln_core_8_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_9.json`
- `assets/pyrion/models/block/workshop/kiln_core_9_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_10.json`
- `assets/pyrion/models/block/workshop/kiln_core_10_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_11.json`
- `assets/pyrion/models/block/workshop/kiln_core_11_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_12.json`
- `assets/pyrion/models/block/workshop/kiln_core_12_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_13.json`
- `assets/pyrion/models/block/workshop/kiln_core_13_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_14.json`
- `assets/pyrion/models/block/workshop/kiln_core_14_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_15.json`
- `assets/pyrion/models/block/workshop/kiln_core_15_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_16.json`
- `assets/pyrion/models/block/workshop/kiln_core_16_lit.json`
- `assets/pyrion/models/block/workshop/kiln_core_17.json`
- `assets/pyrion/models/block/workshop/kiln_core_17_lit.json`
- `assets/pyrion/textures/block/kiln_clay.png`
- `data/pyrion/recipe/kiln_core.json`

`kiln_core.json` 是 `minecraft:crafting_shaped`，输入只有 `pyrion:firebrick`、`minecraft:copper_ingot` 和 `minecraft:furnace`。端口已经有 `firebrick`、`unfired_brick` 和相关原版配方，因此这个 recipe 是四个机器目标中最适合先迁移的原版配方。

### 端口精确缺口文件

以下目标路径当前不存在

- `src/main/java/dev/kansamu/pyrion/forge/KilnBlock.java`
- `src/main/java/dev/kansamu/pyrion/forge/KilnBlockEntity.java`
- `src/main/java/dev/kansamu/pyrion/forge/KilnMenu.java`
- `src/main/java/dev/kansamu/pyrion/forge/KilnScreen.java`
- `src/main/resources/assets/pyrion/blockstates/kiln_core.json`
- `src/main/resources/assets/pyrion/models/item/kiln_core.json`
- `src/main/resources/assets/pyrion/textures/block/kiln_clay.png`
- `src/main/resources/data/pyrion/recipes/kiln_core.json`

### 阻塞原因

- 主线 `KilnBlock` 继承并使用 `WorkshopFrame` 的多方块 cell、朝向、锚点和端口逻辑。端口没有 Forge 版 `WorkshopFrame`、`WorkshopPort` 或 `MachineBlock` 适配。
- 主线 `Kiln` 使用方块实体库存、原版熔炼配方、燃料时间、输出 `FluidTank`、`WorldlyContainer` 和更新包。端口没有 Pyrion 流体注册，也没有该机器的 Forge capability provider。
- 主线菜单和屏幕依赖 `ContainerData`、方块坐标构造、客户端屏幕注册和 1.21.1 GUI API。不能只复制资源后宣称 Kiln 可交互。
- `data/pyrion/recipe/kiln_core.json` 本身可以按 1.20.1 端口格式迁移，但必须把主线 `result.id` 改为当前端口已验证的 1.20.1 配方结果格式，端口现有 `firebrick.json` 已显示该格式边界。

### 建议落地边界

第一步只迁移 `kiln_core` 的 Forge 普通 Block、BlockItem、blockstate、物品模型、所需静态模型、纹理、语言键和 crafting 配方。机器方块的真实多方块行为留在后续 Kiln 垂直切片。

## Slice 2：钢炉基础注册与原版组装配方

### 主线精确来源文件

注册和运行时来源

- `src/main/java/dev/kansamu/pyrion/Pyrion.java`
  - `STEEL_FURNACE` 注册 ID 为 `pyrion_blast_furnace`
  - `STEEL_FURNACE_BE` 注册 ID 为 `steel_furnace`
  - `STEEL_FURNACE_MENU` 注册 ID 为 `steel_furnace`
  - `STEEL_FURNACE` 在主线有 Create 条件替换
- `src/main/java/dev/kansamu/pyrion/SteelFurnaceBlock.java`
- `src/main/java/dev/kansamu/pyrion/SteelFurnace.java`
- `src/main/java/dev/kansamu/pyrion/SteelFurnaceMenu.java`
- `src/main/java/dev/kansamu/pyrion/SteelFurnaceScreen.java`
- `src/main/java/dev/kansamu/pyrion/FurnacePorts.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopFrame.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopMachine.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopPort.java`

主线精确资源和配方文件

- `assets/pyrion/blockstates/pyrion_blast_furnace.json`
- `assets/pyrion/models/item/pyrion_blast_furnace.json`
- `assets/pyrion/textures/block/steel_furnace_front.png`
- `assets/pyrion/textures/block/steel_furnace_front_lit.png`
- `assets/pyrion/textures/block/steel_furnace_side.png`
- `assets/pyrion/textures/block/steel_furnace_top.png`
- `data/pyrion/recipe/pyrion_blast_furnace.json`

`pyrion_blast_furnace.json` 是原版 `minecraft:crafting_shaped`，输入为 `pyrion:firebrick`、`minecraft:iron_ingot`、`pyrion:pyrion_crystal` 和 `minecraft:blast_furnace`。这些输入中，主线 `pyrion_crystal` 已在端口注册，但钢炉本身仍没有 Forge 注册。

### 端口精确缺口文件

- `src/main/java/dev/kansamu/pyrion/forge/SteelFurnaceBlock.java`
- `src/main/java/dev/kansamu/pyrion/forge/SteelFurnaceBlockEntity.java`
- `src/main/java/dev/kansamu/pyrion/forge/SteelFurnaceMenu.java`
- `src/main/java/dev/kansamu/pyrion/forge/SteelFurnaceScreen.java`
- `src/main/resources/assets/pyrion/blockstates/pyrion_blast_furnace.json`
- `src/main/resources/assets/pyrion/models/item/pyrion_blast_furnace.json`
- `src/main/resources/assets/pyrion/textures/block/steel_furnace_front.png`
- `src/main/resources/assets/pyrion/textures/block/steel_furnace_front_lit.png`
- `src/main/resources/assets/pyrion/textures/block/steel_furnace_side.png`
- `src/main/resources/assets/pyrion/textures/block/steel_furnace_top.png`
- `src/main/resources/data/pyrion/recipes/pyrion_blast_furnace.json`

### 阻塞原因

- 主线注册表达式包含 `withCreate() ? CreateDrive.furnace() : new SteelFurnaceBlock(...)`。Forge 端口不能把 Create 类型放进基础注册路径。第一阶段必须只注册原生 Forge 方块，Create 替换另开可选源集或延后。
- 钢炉是多方块加工机器，依赖 `FurnacePorts` 的物品端口、Pyrion 流体入口、配方三元组、菜单同步和方块实体存档。
- 主线方块模型依赖 `steel_furnace_front_lit`、side 和 top 纹理，缺少其中任何一个都会造成资源完整性失败。
- 原版组装配方可以迁移，但钢炉的实际炼钢配方不是 `minecraft:smelting` 或 `minecraft:blasting`，不能用这个 crafting recipe 代替机器配方。

### 建议落地边界

可以把方块和原版组装配方作为静态注册批次，机器实体和菜单必须等 Forge 版机器基础层完成后再接入。不要在该批次加入 Create 适配。

## Slice 3：锻造台基础资源

### 主线精确来源文件

注册和运行时来源

- `src/main/java/dev/kansamu/pyrion/Pyrion.java`
  - `FORGING_TABLE` 注册 ID 为 `forging_table`
  - `FORGING_BE` 注册 ID 为 `forging_table`
  - `FORGING_MENU` 注册 ID 为 `forging_table`
- `src/main/java/dev/kansamu/pyrion/ForgingTableBlock.java`
- `src/main/java/dev/kansamu/pyrion/ForgingTable.java`
- `src/main/java/dev/kansamu/pyrion/ForgingMenu.java`
- `src/main/java/dev/kansamu/pyrion/ForgingScreen.java`
- `src/main/java/dev/kansamu/pyrion/ForgingPlan.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopFrame.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopMachine.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopPort.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopItems.java`

主线精确资源和配方文件

- `assets/pyrion/blockstates/forging_table.json`
- `assets/pyrion/models/item/forging_table.json`
- `assets/pyrion/models/block/forging_table.json`
- `assets/pyrion/models/block/forging_table_lit.json`
- `assets/pyrion/textures/block/forge/` 下由上述模型引用的纹理文件
- `data/pyrion/recipe/forging_table.json`
- `data/pyrion/recipe/forging/plate.json`
- `data/pyrion/recipe/forging/driven_chestplate.json`

### 阻塞原因

- `forging_table.json` 的输入包含 `pyrion_steel_ingot`、`ring_iron_ingot`、`pyrion_pipe`、`redheart_planks` 和 `ring_resin`。端口当前没有这些完整注册对象或对应资源闭包。
- `ForgingTable` 使用自定义 `ForgingPlan`，物品端口和 Pyrion 流体入口都依赖 Forge capability 适配。
- `data/pyrion/recipe/forging/*.json` 不是原版 crafting 配方。端口必须先迁移自定义 recipe type、serializer、匹配逻辑和 GameTest，不能直接放入当前 `data/pyrion/recipes/`。
- 主线方块模型包含 lit 状态和 workshop 纹理依赖，缺少 `WorkshopFrame` 的 Forge 状态属性时，静态资源无法代表可用机器。

### 可先迁移内容

可以先迁移 `smithing_hammer` 这个无外部依赖的普通物品切片。它的主线精确来源是

- `src/main/java/dev/kansamu/pyrion/Pyrion.java` 中 `HAMMER` 注册
- `src/main/java/dev/kansamu/pyrion/SmithingHammer.java`
- `assets/pyrion/models/item/smithing_hammer.json`
- `assets/pyrion/textures/item/smithing_hammer.png`
- `data/pyrion/recipe/smithing_hammer.json`

该配方只使用原版铁锭和木棍。端口已有普通物品注册和原版配方验证框架，因此它是锻造台链中最安全的独立前置内容。

## Slice 4：装配台基础资源

### 主线精确来源文件

注册和运行时来源

- `src/main/java/dev/kansamu/pyrion/Pyrion.java`
  - `ASSEMBLY_TABLE` 注册 ID 为 `assembly_table`
  - `ASSEMBLY_BE` 注册 ID 为 `assembly_table`
  - `ASSEMBLY_MENU` 注册 ID 为 `assembly_table`
- `src/main/java/dev/kansamu/pyrion/AssemblyBlock.java`
- `src/main/java/dev/kansamu/pyrion/AssemblyTable.java`
- `src/main/java/dev/kansamu/pyrion/AssemblyMenu.java`
- `src/main/java/dev/kansamu/pyrion/AssemblyScreen.java`
- `src/main/java/dev/kansamu/pyrion/EquipmentAssembly.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopFrame.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopMachine.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopPort.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopItems.java`

主线精确资源和配方文件

- `assets/pyrion/blockstates/assembly_table.json`
- `assets/pyrion/models/item/assembly_table.json`
- `assets/pyrion/models/block/assembly_table.json`
- `assets/pyrion/models/block/assembly_table_lit.json`
- `assets/pyrion/models/block/workshop/assembly_table_0.json` 至 `assets/pyrion/models/block/workshop/assembly_table_23.json`
- `assets/pyrion/models/block/workshop/assembly_table_0_lit.json` 至 `assets/pyrion/models/block/workshop/assembly_table_23_lit.json`
- `data/pyrion/recipe/assembly_table.json`
- `data/pyrion/recipe/pyrion_steel_axe.json`
- `data/pyrion/recipe/pyrion_steel_boots.json`
- `data/pyrion/recipe/pyrion_steel_bow.json`
- `data/pyrion/recipe/pyrion_steel_chestplate.json`
- `data/pyrion/recipe/pyrion_steel_crossbow.json`
- `data/pyrion/recipe/pyrion_steel_helmet.json`
- `data/pyrion/recipe/pyrion_steel_hoe.json`
- `data/pyrion/recipe/pyrion_steel_leggings.json`
- `data/pyrion/recipe/pyrion_steel_pickaxe.json`
- `data/pyrion/recipe/pyrion_steel_shield.json`
- `data/pyrion/recipe/pyrion_steel_shovel.json`
- `data/pyrion/recipe/pyrion_steel_spear.json`
- `data/pyrion/recipe/pyrion_steel_sword.json`

### 阻塞原因

- `assembly_table.json` 的输入包含 `pyrion_steel_plate`、`precision_transmission`、`ring_iron_ingot`、`wooden_frame` 和 `pyrion_tank`。其中 `pyrion_tank`、`ring_iron_ingot` 等必须确认端口注册 ID 和资源已经闭合，当前端口不能直接加载该 recipe。
- `AssemblyTable` 依赖 `EquipmentAssembly` 的预览、安装、替换、拆卸、流体消耗和输出锁定逻辑。
- `EquipmentAssembly` 直接使用 1.21.1 `DataComponents` 和 `RecipeHolder<ForgingPlan>` 相关路径。装配台需要先完成自定义配方与装备数据保存适配。
- 24 组普通和 lit workshop 模型依赖动态 cell 状态。没有 `WorkshopFrame` Forge 适配时，复制这些模型只能得到未注册的资源。
- 钢制工具、武器、护甲配方与装备物品类、模型变体、tags 和 `ForgingPlan` 绑定，不能作为当前批次的无依赖配方切片。

### 建议落地边界

先迁移装配台的静态资源和普通 BlockItem 注册设计，暂缓 `assembly_table.json` 及所有钢制装备配方，直到输入注册、机器菜单、Forge capability 和自定义 recipe serializer 全部具备。

## 共同阻塞文件清单

以下主线文件会同时阻塞 Kiln、钢炉、锻造台和装配台的可玩迁移

- `src/main/java/dev/kansamu/pyrion/WorkshopFrame.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopMachine.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopPort.java`
- `src/main/java/dev/kansamu/pyrion/WorkshopItems.java`
- `src/main/java/dev/kansamu/pyrion/FurnacePorts.java`
- `src/main/java/dev/kansamu/pyrion/MachineBlock.java`
- `src/main/java/dev/kansamu/pyrion/MachineTurn.java`
- `src/main/java/dev/kansamu/pyrion/Pyrion.java` 中的流体、能力、菜单和客户端注册段
- `src/main/java/dev/kansamu/pyrion/PyrionClient.java`
- `src/main/java/dev/kansamu/pyrion/ForgingPlan.java`
- `src/main/java/dev/kansamu/pyrion/EquipmentAssembly.java`

端口对应的缺口边界

- `src/main/java/dev/kansamu/pyrion/forge/PyrionForgeRegistries.java` 尚未包含四类机器的方块、BlockItem、方块实体和菜单对象。
- `src/main/java/dev/kansamu/pyrion/forge/PyrionForge.java` 尚未注册机器菜单、客户端事件、流体注册和机器能力 provider。
- `src/main/java/dev/kansamu/pyrion/forge/PyrionForgeCapabilities.java` 仅有 Tank 临时流体处理器，不能提供 `ForgeCapabilities.ITEM_HANDLER` 和 `ForgeCapabilities.FLUID_HANDLER` 的机器端口闭包。
- `src/main/java/dev/kansamu/pyrion/recipes/forge1201/PyrionForgeRecipeRegistries.java` 目前只覆盖 Research serializer，未覆盖 `pyrion:forging` 或机器专用 recipe type。
- `src/main/resources/assets/pyrion/lang/en_us.json` 和 `zh_cn.json` 没有四类机器的完整 block、item、menu 和 screen 语言键。
- `src/gametest/java/dev/kansamu/pyrion/forge/` 没有 Kiln、钢炉、锻造台或装配台的 GameTest。

## 推荐迁移顺序（历史快照）

1. `smithing_hammer` 普通物品、模型、纹理、语言和原版 crafting 配方。
2. Kiln `kiln_core` 的普通注册、BlockItem、静态资源和原版 crafting 配方。此步只承诺方块可注册和 recipe 可加载，不承诺多方块加工。
3. 钢炉 `pyrion_blast_furnace` 的普通注册、BlockItem、静态资源和原版 crafting 配方。基础注册不带 Create 替换。
4. Forge 通用 `WorkshopFrame`、`WorkshopMachine`、`WorkshopPort`、菜单构造和更新包适配。
5. Kiln 原生加工、原版熔炼配方查询、输出流体能力和菜单。
6. 钢炉原生加工、Pyrion 流体入口、物品端口和菜单。
7. 锻造台自定义 `pyrion:forging` recipe type、serializer、匹配和 GameTest。
8. 锻造台菜单、流体输入、物品端口和原生屏幕。
9. 装配台菜单、`EquipmentAssembly` 适配、预览和 ContainerData。
10. Create、Flywheel、JEI 和 Ponder 集成单独处理。

## 明确暂缓（仍有效的边界）

- `CreateSteelLine.java`、`CreateDrive.java`、`CreateFurnaceArms.java` 和所有 Create 机械臂、皮带、动力替换。
- `MachineVisual.java`、`WorkshopRenderer.java` 和所有 Flywheel 动态视觉。
- `data/pyrion/recipe/forging/*.json`，直到自定义 serializer 和 Forge 端 recipe manager 验证完成。
- 所有 `pyrion_steel_*` 装备配方，直到装备物品、tags、模块数据和 `EquipmentAssembly` 存档边界完成。
- 完整 workshop 音效语义、触发逻辑和主线粒子表现仍未完成。当前 413 个音频键和 673 个 OGG 文件已经注册、打包并通过覆盖检查。

## 审计限制与未做事项

- 本轮没有修改源码、资源、Gradle 文件、现有报告或测试。
- 本轮没有执行机器运行时测试，因为四类机器尚未进入 Forge 注册和客户端链路。该句只描述 2026-12-26 的历史审计状态，当前已有机器 GameTest。
- 本轮没有把主线资源复制到端口，因此资源文件的可加载性结论来自路径、JSON 依赖和当前端口注册状态的静态审阅。
- 本报告将主线参考路径固定为本地 Git 快照 `C:/Users/26703/Documents/ChatGPT/Wandering-Woods-Pyrion`，因为交接文档中的 `D:/Minecraft-1.21.1-Mod` 在当前环境不可访问。
