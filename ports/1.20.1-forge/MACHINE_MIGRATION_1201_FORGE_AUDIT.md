# 1.20.1 Forge 机器系统迁移审计

## 审计结论

> 本节是 2026-12-26 的历史审计记录。后续实现结果见文末的“后续实现记录”。

本报告对照以下两个工程完成源码级只读审计

- 主线工程 `D:\Minecraft-1.21.1-Mod`
- 端口工程 `D:\Minecraft-1.21.1-Mod\ports\1.20.1-forge`

审计日期为 2026-12-26。报告只新增本文件，没有修改主线源码、端口主代码或资源，也没有复制资源和推送 GitHub。

截至 2026-12-26，端口当时仍接近基础兼容骨架。本段只描述 2026-12-26 的历史状态，不能作为当前端口结论。

历史建议是先迁移 Tank 垂直切片。该切片后来已经落地，当前下一阶段应转向完整主线机器语义、自动化闭包、客户端验收和外部模组边界。

## 后续实现记录（截至 2026-12-27）

Forge 1.20.1 端口现在包含 Tank 与五类工作台垂直切片。Brew Pot 记录如下，其他机器的当前边界见本报告新增的当前状态节。

- `BrewPotBlock` 提供放置、朝向、服务端处理、玩家交互和拆除掉落
- `BrewPotBlockEntity` 保存三格物品、原版水、处理进度和完成批次数
- 水桶填充、Pyrion Crystal 与 Glowstone Dust 插入、Pyrion Ink 取出均由服务端处理
- 暴露 Forge `ITEM_HANDLER` 与 `FLUID_HANDLER`，可被自动化设备访问
- `PyrionWorkshopMachineGameTests` 覆盖注册、处理、玩家交互、自动化能力和 NBT 往返

当前最新干净验收记录为 64 个 Forge GameTest 全部通过，静态内容覆盖为 171 个物品标识、172 个方块标识和 1,286 个资源。当前工作树有 64 个 `@GameTest` 声明，分布在 20 个测试文件中。Brew Pot 的运行时注册由 `PyrionForgeMachineRegistries` 维护。数字以 `docs/FORGE_1201_ACCEPTANCE.md` 和当前构建报告为准。

## 当前状态（2026-12-27）

源码核对结果如下。

- `PyrionForgeMachineRegistries` 已注册 Kiln、Kiln Core、Steel Furnace、Pyrion Blast Furnace、Forging Table、Assembly Table 和 Brew Pot 的方块、BlockItem 与方块实体类型，并注册共享 `workshop_machine` 菜单。
- `WorkshopFrame`、`WorkshopMachine` 和 `WorkshopMachineMenu` 已提供当前 Forge 垂直切片的朝向、基础交互、三槽库存、处理进度、NBT 保存、菜单协议和客户端屏幕接线。
- Tank 已有独立方块实体、流体能力、NBT、菜单和屏幕。Brew Pot 已有服务端水处理、玩家交互、掉落、NBT、`ITEM_HANDLER` 和 `FLUID_HANDLER`。
- 当前工作台 GameTest 覆盖注册、放置、NBT 往返、基础处理、输出累积、物品自动化、菜单协议和 Brew Pot 流体数据。当前工作树共有 64 个 `@GameTest` 声明，最新干净验收记录为 64 / 64 全部通过。
- `ForgeForgingRecipe` 和 serializer 已存在并有对应 GameTest。完整主线 `ForgingPlan`、装配预览、所有机器配方家族和主线自动化图仍未完成。

| 当前领域 | 已完成 | 仍缺失 |
| --- | --- | --- |
| 注册与基础机器链路 | 五类工作台和 Tank 的 Forge 注册、方块实体、共享菜单和当前垂直切片行为 | 完整主线机器目录、全部多方块语义、机器专用自动化图 |
| 流体与能力 | Pyrion 流体注册、Tank 流体能力、Brew Pot 流体能力、工作台物品能力 | 全部机器端口、管道图搜索、复杂流体网络和主线容器闭包 |
| 客户端 | 当前实体、机器、粒子、屏幕和方块实体渲染注册 | 主线动画、动态机器视觉、Ponder、完整客户端烟雾验收 |
| 外部模组 | Create、Flywheel、Curios、JEI 编译期探针 | 运行时适配、依赖存在与缺失矩阵、Create 动力和 JEI 分类 |

以下“现状快照”和后续实现计划保留为 2026-12-26 的历史审计证据。它们不能覆盖上面的当前状态。
## 现状快照（2026-12-26 历史快照）

| 项目 | 主线工程 | 当前端口 | 结论 |
| --- | ---: | ---: | --- |
| Java 源文件 | 440 | 36 左右 | 主线机器系统尚未迁入 |
| 方块实体注册 | 多个机器和辅助方块实体 | 0 个机器方块实体 | 需要建立 Forge 注册层 |
| 菜单和屏幕 | 6 个机器菜单和屏幕，另有 Research | 0 个机器菜单和屏幕 | 需要同步迁移服务端菜单和客户端屏幕 |
| 流体和能力 | Pyrion 流体、流体容器、流体管道、物品和方块能力 | 只有可选 API 探针 | 需要 Forge 能力适配 |
| Create/Flywheel | 实际动力、机械臂、Ponder 和动态视觉 | 只有编译探针 | 不能把探针结果当成功能完成 |
| 当前 Forge 工具链 | NeoForge 1.21.1 主线 | Forge 1.20.1-47.4.20，Java 编译目标 17 | 两条 API 线不能直接混编 |

主线工程当前工作区存在未提交的模型、纹理和 `tools/art-refactor/` 改动。它们不属于本次机器审计范围，审计没有改动这些内容。

## 机器主线和实际依赖图

### 注册和启动入口

主线入口集中在 `src/main/java/dev/kansamu/pyrion/Pyrion.java` 和 `PyrionClient.java`。

机器系统依赖以下注册对象

- 方块注册。`BREW_POT`、`MECHANICAL_POT`、`VIAL_RACK`、`CORE`、`STEEL_FURNACE`、`FORGING_TABLE`、`ASSEMBLY_TABLE`、`WHEEL`、`SHAFT`、`GEARBOX`、`HUB`、`PRECISION_HUB`、`STILL`、`CRANK`、`PIPE`、`TANK`
- 方块实体注册。`APOTHECARY`、`STEEL_FURNACE_BE`、`FORGING_BE`、`ASSEMBLY_BE`、`ROTOR`、`DRIVE_BE`、`WORKSHOP_PORT`、`KILN_BE`、`TANK_BE`
- 菜单注册。`STEEL_FURNACE_MENU`、`FORGING_MENU`、`ASSEMBLY_MENU`、`TANK_MENU`、`KILN_MENU`
- 流体注册。`TYPE`、`SOURCE`、`FLOWING`、`LIQUID`、`BUCKET`
- 粒子和客户端扩展。机器粒子、流体纹理、屏幕、方块实体渲染器以及动态物品渲染器
- 能力注册。`Pyrion.capabilities` 中的物品流体、方块流体、方块物品、机器端口和 Tank 流体处理器

1.20.1 Forge 的基础替换已经在端口现有文档中得到验证

- `DeferredRegister<T>` 配合 `ForgeRegistries`
- `RegistryObject<T>` 取代 NeoForge 的 `DeferredBlock` 和 `DeferredItem`
- Forge 事件总线和 `FMLJavaModLoadingContext`
- Java 17 编译目标
- Forge 47.4.20 的 `mods.toml` 版本约束

### 主线机器基类

机器共享层由以下文件组成

- `MachineBlock.java`
- `WorkshopMachine.java`
- `WorkshopFrame.java`
- `WorkshopPort.java`
- `MachineTurn.java`
- `WorkshopShapes.java`
- `WorkshopItems.java`
- `FurnacePorts.java`

`MachineBlock` 负责多方块机器拆除、掉落和把内部流体写入方块物品。`WorkshopMachine` 负责加工进度、批次计数、客户端工作时钟、更新包和客户端音效触发。`WorkshopFrame` 负责最多 3 x 2 x 3 的多方块外壳、cell 状态、锚点、布置、拆除和端口定位。`WorkshopPort` 把外壳上的能力请求转发到控制器的库存或流体存储。

这组类不能只按名称复制。它们同时依赖 1.21.1 的方块交互签名、NBT 持久化签名、NeoForge 能力键、流体类型和多方块机器的 BlockState 语义。

### 具体机器

| 机器链 | 主线核心文件 | 主要运行时依赖 |
| --- | --- | --- |
| Tank | `TankBlock.java`、`Tank.java`、`TankMenu.java`、`TankScreen.java`、`TankRenderer.java` | 独立方块实体、流体能力、Tank 多块布局、菜单数据、原生渲染、掉落时保存流体 |
| Kiln | `KilnBlock.java`、`Kiln.java`、`KilnMenu.java`、`KilnScreen.java` | 多方块外壳、`WorkshopPort`、原版熔炼配方、输出流体、`WorldlyContainer`、工作时钟和屏幕 |
| Steel Furnace | `SteelFurnaceBlock.java`、`SteelFurnace.java`、`SteelFurnaceMenu.java`、`SteelFurnaceScreen.java` | 多方块外壳、物品输入、Pyrion 燃料、配方三元组、能力端口、菜单同步和可选 Create 替换 |
| Forging Table | `ForgingTableBlock.java`、`ForgingTable.java`、`ForgingMenu.java`、`ForgingScreen.java` | 多方块外壳、自定义 `ForgingPlan`、物品端口、流体输入、工作时钟、菜单和原生渲染 |
| Assembly Table | `AssemblyBlock.java`、`AssemblyTable.java`、`AssemblyMenu.java`、`AssemblyScreen.java` | 多方块外壳、`EquipmentAssembly`、ContainerData、动态预览、流体输入、菜单按钮和输出锁定 |
| Apothecary | `Apothecary.java`、`ApothecaryRenderer.java` | 物品和流体能力、药水 Data Component、服务端交互、库存保存和液体渲染 |
| Mechanical pot | `MechanicalBrewPot.java`、`CreateDrive.java`、`CreateFurnaceArms.java` | Create 动力和机械臂能力。应单独迁移 |
| Pipe | `PyrionPipeBlock.java`、`PyrionPipe.java`、`FluidGameTest.java` | 自定义图搜索和路由、Forge 流体能力、方向端口、循环保护和粒子反馈 |
| Drive | `DriveBlock.java`、`DriveUnit.java`、`DriveRotor.java`、`CreateWheel.java`、`DriveRenderer.java` | 原生旋转状态、可选 Create 动力、BlockEntity 更新包、客户端角度和渲染 |
| Collector and still | `SailHub.java`、`SailRotor.java`、`CondenserBlock.java`、`Tank.java` | 多块结构、流体输出、物品处理、工作视觉和能力端口 |

## 方块实体依赖

主线机器方块实体的共同依赖如下

- `BlockEntityType.Builder` 注册到专用方块集合
- `BlockEntityTicker` 只让控制器或核心方块 tick
- `setChanged` 触发保存
- `level.sendBlockUpdated` 触发客户端更新
- `saveAdditional` 和 `loadAdditional` 保存库存、流体、工作批次、预览物品和结构状态
- `getUpdateTag`、`handleUpdateTag`、`getUpdatePacket` 和 `onDataPacket` 传递客户端只读状态
- `Block.UPDATE_CLIENTS` 传播 Lit 状态、工作进度、仪表读数和动态展示物品
- `Container`、`SimpleContainer`、`WorldlyContainer`、`ContainerData` 为机器菜单和自动化提供 vanilla 侧接口

主线使用的 `HolderLookup.Provider` 参数、`ItemStack.parseOptional(registries, tag)`、`DataComponents.BLOCK_ENTITY_DATA`、`SimpleFluidContent` 和 `ItemContainerContents` 都是 1.21.1 线的重要差异点。1.20.1 Forge 应将持久化边界集中到 Forge 适配层，使用 1.20.1 可用的 `CompoundTag`、`RegistryAccess` 或无 Registry 参数的旧版方块实体签名，并避免把 1.21.1 Data Component 类型直接带进端口。

Tank 还维护一组相邻 Tank 方块成员。它会在放置、拆除和布局变化时重新计算 `NORTH`、`SOUTH`、`WEST`、`EAST`、`ABOVE`、`BELOW` 和仪表状态。整个连通组对外呈现一个单槽流体处理器，容量按成员数累计。这个布局状态必须在服务端重算，在客户端通过方块状态和方块实体数据保持一致。

## 菜单和同步

主线菜单如下

| 菜单 | 作用 | 同步内容 |
| --- | --- | --- |
| `TankMenu` | 显示连通 Tank 总量和容量 | 两个 16 位菜单数据槽承载总量，一个数据槽承载成员数 |
| `KilnMenu` | 输入、燃料、输出和进度 | `ContainerData` 和库存引用 |
| `SteelFurnaceMenu` | 铁、煤、产物和 Pyrion 燃料 | 三个输入输出槽和 3 个数据槽 |
| `ForgingMenu` | 锻造输入、砧座、输出和流体 | 5 槽库存和 5 个数据槽 |
| `AssemblyMenu` | 装备、模块、预览、输出、退回和开始按钮 | 预览物品、5 个数据槽、服务端按钮回调 |
| `ResearchNoteMenu` | Research 交互 | 独立于机器链，已有端口 Research 适配 |

菜单迁移的主要问题是客户端构造方式。主线大量使用 `SimpleMenuProvider` 直接绑定服务端方块实体，而 1.20.1 Forge 客户端需要收到能够重建菜单的窗口数据。对于只依赖方块坐标的菜单，应使用 Forge 1.20.1 的 `IForgeMenuType.create` 或等价的 `FriendlyByteBuf` 工厂，将维度和方块坐标写入打开屏幕的数据包。对于只在服务端使用的容器，也必须确认客户端不会走到空对象构造器。

`ContainerData` 适合传递有限范围的整数。Tank 已经通过两个有界整数拆分容量，不能把整个流体量直接塞进一个有符号 16 位数据槽。动态 ItemStack、流体类型和可变长度状态应继续走方块实体更新包或显式网络消息。

## 能力和物品自动化

主线 `Pyrion.capabilities` 的能力注册覆盖以下方向

- `FieldFlask.Reservoir` 作为物品流体处理器
- Condenser still 的流体输出
- `PyrionPipe` 的方块流体能力
- Steel Furnace 的流体入口
- Forging Table 和 Assembly Table 的流体入口
- Forging Table 的 FEED、PRODUCT 和 ANVIL 物品端口
- Kiln 的输出流体端口
- Core 和 Steel Furnace 的物品端口
- Mechanical pot 的物品和流体端口
- Tank 方块实体的流体处理器

1.20.1 Forge 的实际适配面是 Forge 能力 API

- NeoForge `net.neoforged.neoforge.capabilities.Capabilities` 改为 Forge `ForgeCapabilities`
- NeoForge `RegisterCapabilitiesEvent` 改为 Forge `RegisterCapabilitiesEvent`
- `IItemHandler` 保持在 Forge items 包下，但注册和查询入口必须使用 Forge 的 Capability 对象
- `IFluidHandler`、`FluidTank`、`FluidHandlerItemStack` 和 `FluidUtil` 使用 Forge 1.20.1 对应包路径
- `level.getCapability`、方块实体 capability provider 和方向过滤必须在 Forge 47 运行时实测
- 机器端口不能把 `null` 方向和具体方向混为一条规则。主线把空方向用于内部访问，把面方向用于自动化面过滤

建议把所有能力注册集中在一个 Forge 专用类中。机器业务类只暴露 `IItemHandler` 和 `IFluidHandler`，不直接依赖 NeoForge `Capabilities`。这样可以让后续 NeoForge 线复用机器算法。

## 流体系统

主线流体链由以下对象组成

- `FluidType` `pyrion`
- `BaseFlowingFluid.Source` `pyrion`
- `BaseFlowingFluid.Flowing` `flowing_pyrion`
- `LiquidBlock` `pyrion`
- `BucketItem` `pyrion_bucket`
- `FieldFlask` 和 `FluidHandlerItemStack`
- Tank、Pipe、Kiln、Steel Furnace、Forging Table、Assembly Table 和 still 的流体处理器
- 客户端静态和流动纹理扩展

Forge 1.20.1 需要把 FluidType 注册到 `ForgeRegistries.FLUID_TYPES`，把 Fluid 注册到 `ForgeRegistries.FLUIDS`，把液体方块注册到普通方块表，并使用 Forge 的 `RegisterClientExtensionsEvent` 提供 still 和 flowing 纹理。当前端口已经有 Pyrion 流体类型、源流体、液体方块和桶注册，但完整机器流体端口、复杂路由和所有主线容器仍未完成。

流体容量和状态不能只看菜单读数。必须同时验证

- `SIMULATE` 不改变库存
- `EXECUTE` 只转移接受的数量
- 只接受 Pyrion 流体
- Tank 连通组容量会随成员数变化
- 机器掉落的方块物品带有流体 NBT
- 重放置带有流体 NBT 的方块物品后能恢复流体
- 客户端仪表和方块实体流体高度与服务端状态一致

## 客户端屏幕和原生视觉

主线客户端注册在 `PyrionClient.java`

- `RegisterMenuScreensEvent` 注册 Tank、Kiln、Forging、Assembly、Steel Furnace 和 Research 屏幕
- `EntityRenderersEvent.RegisterRenderers` 注册 Tank、Workshop、Assembly 和其它方块实体渲染器
- `RegisterClientExtensionsEvent` 注册流体纹理和动态物品渲染器
- `RegisterParticleProvidersEvent` 注册机器粒子和管道粒子
- `WorkshopScreen` 提供共用面板、槽位、流体仪表和进度条绘制
- `TankRenderer`、`WorkshopRenderer` 和 `AssemblyRenderer` 使用原生 `BlockEntityRenderer`

Tank、Workshop 和 Apothecary 渲染器包含 1.21.1 的新顶点写法，例如 `addVertex(...).setColor(...).setUv(...).setNormal(...)`。这部分需要按 Forge 1.20.1 的 `VertexConsumer` API 重新写，不能只替换 import。菜单的 `GuiGraphics` 代码更接近可复用，但仍需要用 1.20.1 客户端实际编译验证。

原生渲染应先于 Flywheel 视觉完成。`RenderBackend.java` 已经表明主线希望保留原生后备路径，并在 Flywheel 可用时安装加速后端。端口应先实现 TankRenderer、WorkshopRenderer 等原生渲染器，确保没有 Create 和 Flywheel 时机器仍可见、可交互和可保存。

## Create 和 Flywheel 视觉适配

### Create 实际依赖

主线 Create 代码集中在以下文件

- `CreateDrive.java`
- `CreateWheel.java`
- `CreateFurnaceArms.java`
- `CreateSteelLine.java`
- `CreateArmGameTestSupport.java`
- `CreateCoupling.java`
- `WorkshopPonder.java`
- `FieldPonder.java`
- `ProcessingPonder.java`
- `CollectorPonder.java`
- `JournalPonder.java`

直接引用的 Create 类型包括

- `IRotate`
- `KineticBlockEntity`
- `GeneratingKineticBlockEntity`
- `KineticBlockEntityRenderer`
- `ArmBlockEntity`
- `ArmInteractionPoint`
- `ArmInteractionPointType`
- `BeltBlockEntity`
- `BeltConnectorItem`
- `CreativeMotorBlockEntity`
- Create and Ponder registry types

端口的 `CreateApiProbe.java` 只验证 `Create.ID` 和 `Create.asResource`。它没有验证动力方块、机械臂交互、皮带输入输出、Ponder 场景或 Create 方块实体生命周期。

### Flywheel 实际依赖

主线动态视觉集中在

- `MachineVisual.java`
- `BossVisual.java`
- `RenderBackend.java`
- 各种使用 `MachineAnimation` 输出的视觉类

直接引用的 Flywheel 类型包括

- `AbstractBlockEntityVisual`
- `AbstractEntityVisual`
- `SimpleDynamicVisual`
- `SimpleBlockEntityVisualizer`
- `SimpleEntityVisualizer`
- `VisualizationContext`
- `InstanceTypes`
- `TransformedInstance`
- `Models`
- `Materials`
- `RendererReloadCache`

端口的 `FlywheelApiProbe.java` 只验证 `Flywheel.ID`。它没有验证 Create 提供的 Flywheel 运行时版本、视觉注册时机、实例回收、资源重载或与 Forge 1.20.1 渲染线程的兼容性。

当前端口已验证的可选坐标如下

| API | Forge 1.20.1 坐标 | 当前证据 |
| --- | --- | --- |
| Create | `com.simibubi.create:create-1.20.1:6.0.8-291:slim` | `-PwithOptionalApis` 编译探针成功 |
| Flywheel | `dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.6` | `-PwithOptionalApis` 编译探针成功 |
| Curios | `top.theillusivec4.curios:curios-forge:5.14.1+1.20.1` | 可选编译探针成功 |
| JEI | `mezz.jei:jei-1.20.1-common-api:15.75.0.244` 和 `jei-1.20.1-forge-api:15.75.0.244` | 可选编译探针成功 |

Create、Flywheel、Curios 和 JEI 都必须保持可选。没有这些模组时，端口必须能够启动并保留原生机器玩法。Create 的机器替换、机械臂端口和 Ponder 只能在对应模组存在时注册。

## 可先迁移的最小垂直切片

### 已经具备的基础切片

以下部分已经在端口中存在，可以作为机器迁移的基础设施

- Forge 47.4.20 启动入口和 `mods.toml`
- Forge `DeferredRegister`、`RegistryObject` 和创造模式页
- loader-neutral 的普通 Java 逻辑和 Forge ItemStack NBT 适配层
- Research 自定义配方的 JSON、网络序列化和 RecipeManager GameTest
- 基础资源完整性和原版配方 GameTest 框架
- 可选 Create、Flywheel、Curios、JEI 坐标解析探针

### 历史建议的下一步切片（已完成或被当前状态取代）

推荐切片名称为 `Tank standalone fluid container`

该切片只依赖 Minecraft、Forge 和主线自有内容，不依赖 Create、Flywheel、Curios 或 JEI。它覆盖机器系统最重要的基础设施

- 方块注册和 BlockItem
- 方块实体注册、tick 和连通布局
- 流体类型、源流体、流动流体、液体方块和桶
- Forge Fluid Capability
- 方块物品交互和 `FluidUtil`
- 方块实体保存、更新包和掉落 NBT
- 菜单、ContainerData 和客户端屏幕
- 原生方块实体渲染
- Forge GameTest 的能力、同步和掉落验收

### 历史建议切片文件范围

以下是下一步允许修改的建议范围。它是实现范围，不是本次审计已经修改的范围。

#### 历史端口主代码范围

- `src/main/java/dev/kansamu/pyrion/forge/PyrionForge.java`
- `src/main/java/dev/kansamu/pyrion/forge/PyrionForgeRegistries.java`
- 新增 Forge 机器注册类，建议命名为 `PyrionForgeMachineRegistries.java`
- 新增 Forge 能力注册类，建议命名为 `PyrionForgeCapabilities.java`
- 新增 Forge 流体注册类，建议命名为 `PyrionForgeFluids.java`
- 新增 Forge 客户端注册类，建议命名为 `PyrionForgeClient.java`
- 新增或迁移 `TankBlock.java`
- 新增或迁移 `Tank.java`
- 新增或迁移 `TankMenu.java`
- 新增或迁移 `TankScreen.java`
- 新增或迁移 `TankRenderer.java`
- 新增或迁移 `WorkshopScreen.java` 中 Tank 所需的共用绘制方法
- 新增或迁移 `FieldFlask.java` 中 Tank 交互所需的最小流体容器逻辑
- 新增 Forge 端口 GameTest 类，建议命名为 `PyrionTankGameTests.java`

#### 历史资源范围

- Tank blockstate
- Tank 方块和物品模型
- Tank 纹理和流体窗口纹理
- Pyrion still 和 flowing 流体纹理
- `vessel.png` 和 Tank 所需的 GUI 资源
- Tank 和流体相关语言键
- Tank 掉落表

本次审计没有复制这些资源。实现切片时应按注册对象逐项迁移，并用资源完整性任务验证，不要把主线全部资源一次性复制到端口。

#### 历史明确排除

- `PyrionPipe.java` 和管道图搜索
- `Kiln.java`、`SteelFurnace.java`、`ForgingTable.java`、`AssemblyTable.java`
- `CreateDrive.java`、`CreateWheel.java`、`CreateFurnaceArms.java`、`CreateSteelLine.java`
- `MachineVisual.java` 和 `BossVisual.java`
- Curios、JEI 和 Ponder
- 世界生成、实体、装备、完整语言包和完整配方集

### Tank GameTest 验收点

建议把以下验收点作为一个批次的 required GameTest

1. `pyrion_tank`、`pyrion_tank` BlockItem、方块实体类型和菜单类型都在运行时注册。
2. 单块 Tank 的流体能力可以接受 Pyrion 流体，拒绝其它流体。
3. `SIMULATE` 填充不改变容量，`EXECUTE` 只填充可接受数量。
4. 两块相邻 Tank 形成同一连通组，容量和菜单读数按成员数增加。
5. 断开一块 Tank 后，两组的容量和流体量正确分离。
6. `FluidUtil` 通过桶或 Field Flask 与 Tank 交互时只转移实际接受的数量。
7. Tank 屏幕打开成功，两个总量数据槽和成员数数据槽在 216,000 mB 上限内没有溢出或负值。
8. 服务端填充后，`getUpdateTag` 或 Forge 1.20.1 对应的更新包能让客户端读到相同的流体量和布局状态。
9. Tank 拆除时，掉落物带有流体 NBT。重新放置后流体恢复一次且不会重复恢复。
10. 重载区块后 Tank 的成员关系、流体量和方块状态保持一致。
11. 没有 Create、Flywheel、Curios 和 JEI 时，Forge GameTest Server 仍能启动并通过该批次。
12. 客户端烟雾验收确认 Tank 流体窗口、流体高度、仪表读数和 GUI 面板可见。

### Tank 切片风险

| 风险 | 影响 | 处理方式 |
| --- | --- | --- |
| 1.21.1 BlockEntity NBT 签名无法直接用于 1.20.1 | 编译错误或客户端同步丢失 | 集中建立 Forge 1.20.1 持久化适配方法，先通过保存、重载和更新包测试 |
| Tank 连通组在放置和拆除时状态滞后 | 容量或流体会被错误分组 | 服务端统一重算布局，GameTest 覆盖连接、断开、区块重载 |
| MenuType 客户端构造缺少方块坐标 | 客户端屏幕打开后没有真实 Tank | 使用 `IForgeMenuType` 或明确的 FriendlyByteBuf 打开协议 |
| `ContainerData` 有符号 16 位范围不足 | 大 Tank 读数显示负值 | 延续主线的两个低位和高位数据槽方案，并测试最大容量 |
| `FluidUtil` 交互事件与普通方块使用顺序冲突 | 桶把流体倒入世界或 Tank 不响应 | Forge 事件中明确取消条件和 sided success 返回值 |
| 1.21.1 顶点写法在 Forge 1.20.1 不兼容 | 客户端编译或渲染失败 | 先使用 1.20.1 VertexConsumer 链式 API 重写 TankRenderer，再接入其它渲染器 |
| 掉落时机早于方块实体保存 | Tank 方块物品丢失流体 | 在服务端拆除和掉落测试中验证 BlockEntityData 的写入时机 |
| 端口没有客户端资源 | 机器能注册但显示紫黑方块或空 GUI | 只迁移 Tank 所需资源，并接入端口现有资源完整性检查 |

## 需要自定义 API 适配的部分

### Forge 注册和生命周期

- NeoForge `DeferredRegister.Blocks`、`DeferredRegister.Items`、`DeferredBlock`、`DeferredItem` 改为 Forge `DeferredRegister<T>` 和 `RegistryObject<T>`。
- NeoForge `NeoForgeRegistries.Keys.FLUID_TYPES` 改为 Forge 的 FluidType 注册表。
- NeoForge 事件总线包路径、客户端事件和能力事件全部改为 Forge 包路径。
- 1.21.1 的 `ResourceLocation.fromNamespaceAndPath` 改为 1.20.1 可用构造器或解析方法。
- `BlockBehaviour.Properties.ofFullCopy` 改为显式复制强度、声音、碰撞、遮挡、工具要求和光照属性。

### 方块交互

主线使用 `useWithoutItem`、`useItemOn`、`ItemInteractionResult` 和 `PASS_TO_DEFAULT_BLOCK_INTERACTION`。1.20.1 Forge 要改为旧版 `use` 或对应的物品交互签名，并把客户端和服务端返回值合并为 1.20.1 的 `InteractionResult` 语义。

### 持久化和更新包

- `HolderLookup.Provider` 参数需要适配到 1.20.1 的方块实体保存接口。
- `ItemStack` 的 Data Component 序列化需要改为 1.20.1 NBT。
- `getUpdateTag`、`handleUpdateTag` 和 `onDataPacket` 的签名需要以 Forge 47 实际映射为准集中适配。
- `BlockEntityType.Builder.build(null)` 的类型签名和注册对象访问方式需要在 Forge 47 编译确认。

### 菜单和网络

- 机器菜单的 `ContainerData` 可以保留，但菜单类型注册和客户端构造需要 Forge 1.20.1 版本的 `MenuType` 工厂。
- `AssemblyMenu` 的按钮调用依赖服务端 `clickMenuButton`。需要确认 Forge 47 的客户端按钮包和服务端菜单回调路径。
- Research 现有的自定义配方网络适配不能直接代表机器菜单网络已经完成。

### 能力和自动化

- NeoForge `Capabilities.ItemHandler.BLOCK`、`Capabilities.FluidHandler.BLOCK` 和 `Capabilities.FluidHandler.ITEM` 改为 Forge `ForgeCapabilities`。
- 能力注册回调需要使用 Forge 的 provider 形式，保持按方块、方块实体、物品和方向返回处理器。
- `WorkshopPort`、`FurnacePorts` 和 `WorkshopItems` 应保留为 loader-neutral 的能力实现边界，Forge 类型只放在注册适配层。

### 原生客户端渲染

- 机器业务状态和动画输出应继续使用主线 `MachineAnimation` 的 loader-neutral 部分。
- `TankRenderer`、`WorkshopRenderer`、`ApothecaryRenderer` 和 `AssemblyRenderer` 的顶点写法需要按 1.20.1 客户端 API 重写。
- `RegisterMenuScreensEvent`、方块实体渲染器事件、流体客户端扩展和粒子事件需要使用 Forge 对应事件。

## 依赖外部模组的部分

### Create

以下内容必须在 Create 存在时加载

- Create 动力方块替换和旋转轴接口
- Create kinetic block entity
- 水轮生成动力
- 机械臂交互点和机械臂输入输出
- Create 皮带和 Creative Motor GameTest fixture
- Create Ponder 场景、Ponder UI 和 Ponder 键绑定
- Create 专用方块实体渲染器耦合

Create 1.20.1 使用 `6.0.8-291` 的 `slim` 编译坐标。主线对 Create 6.x 的调用不能因版本号相近而视为 source-compatible。应先完成无 Create 的原生机器，再为 Create 建立独立 Forge 源集或反射边界。

### Flywheel

以下内容必须在 Flywheel 可用时加载

- `MachineVisual` 的动态方块实体视觉
- `BossVisual` 的实体视觉
- Flywheel instance、model、material、visualization 和 reload cache
- `RenderBackend` 的加速后端绑定

Flywheel 1.20.1 坐标是 `flywheel-forge-1.20.1:1.0.6`。它只能作为编译期可选 API 和 Create 的运行时组成部分处理。端口必须保留原生渲染后备路径，不应把 Flywheel 类型放入服务端或无依赖的公共机器类。

### Curios

以下内容依赖 Curios

- `WoodlandCurio`
- `WoodlandCurioRenderer`
- `PyrionLantern`
- `GemCurios`
- Curios 槽位 tags 和客户端渲染注册

Curios 不是机器核心依赖，应在机器基础设施完成后单独迁移。它不能阻塞 Tank、Kiln、Steel Furnace 的无外部模组路径。

### JEI

以下内容依赖 JEI

- `WorkshopJei.java`
- `WorkshopJeiScene.java`
- 多种机器配方 Category
- 机器催化剂和显示槽
- GUI 自定义绘制

JEI 15.75.0.244 的两个 Forge API 坐标已经通过探针验证，但主线 JEI 插件没有迁移到端口。JEI 适合在机器配方 serializer 和菜单完成后补充。

## 暂缓部分（仍有效的边界）

以下内容应暂缓，直到机器基础设施和 Forge API 适配稳定

- Create 动力替换、机械臂、皮带生产线和 Ponder
- Flywheel 动态视觉和 Boss 视觉
- 完整 `PyrionPipe` 路由图和复杂流体网络
- Apothecary 的药水 Data Component 兼容层
- Assembly 的装备 Data Component、动态预览和完整装备生产线
- Curios 槽位、装备属性和客户端饰品渲染
- JEI 机器配方显示
- 世界生成、生物群系、结构和噪声
- 实体、Boss、装备完整动画和粒子系统
- 完整 182 个主线配方、掉落表、Advancement、tags 和语言包
- 需要外部模组运行时类的 GameTest

暂缓的理由是这些部分会同时拉入多个未迁移边界。提前复制数据会造成资源看似存在但注册表、serializer、能力、客户端渲染或外部模组运行时缺失。

## 当前建议的后续顺序

1. 完成当前五类工作台的主线配方、自动化端口和多方块语义差异审查。
2. 补齐机器专用的 Forge capability、流体路由和掉落数据。
3. 完成 Forging Table 的主线 `ForgingPlan` 适配与 GameTest。
4. 完成 Assembly Table 的装备数据、预览、输出锁定和菜单边界。
5. 完成完整客户端机器视觉、动画和屏幕烟雾验收。
6. 扩展世界生成、植物、标签、Advancement 和剩余配方家族。
7. 单独接入 Create、Flywheel、Curios 和 JEI 运行时适配。

## 验证边界和未完成事项

本段是 2026-12-26 审计时的验证边界。后续实现已经加入机器、菜单、指南和资源迁移 GameTest，当前最新干净验收记录为 64 / 64。端口已有的构建报告和缺口报告记录了基础构建、配方、音频和简单资源检查结果。它们不能替代完整主线机器语义、客户端屏幕测试和 Create/Flywheel 运行时测试。

Tank 选择已经完成，不再是待确认的下一步。当前下一阶段应以完整主线语义和边界验收为目标。

终检说明

主线 Git 状态在初始检查时已有模型、纹理和 `tools/art-refactor/` 改动。终检时另外出现未跟踪目录 `work/`。本次审计没有创建、读取、修改或删除该目录，因此将其视为审计期间的并发工作区变化，不纳入迁移差异和机器结论。
