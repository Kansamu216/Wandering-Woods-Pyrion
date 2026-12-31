package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.SoundActions;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;

@Mod(Pyrion.ID)
public final class Pyrion {
    public static final String ID = "pyrion";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    static final Supplier<DataComponentType<SimpleFluidContent>> FLASK_CONTENT = COMPONENTS.registerComponentType("flask_content", builder ->
            builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));
    static final Supplier<DataComponentType<ItemContainerContents>> MODULE =
            COMPONENTS.registerComponentType("gear_module", builder -> builder
                    .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ID);
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ID);
    static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final Supplier<FluidType> TYPE = TYPES.register("pyrion", () -> new FluidType(FluidType.Properties.create().lightLevel(7)
            .sound(SoundActions.BUCKET_FILL, PyrionSounds.FLUID_FILL.get())
            .sound(SoundActions.BUCKET_EMPTY, PyrionSounds.FLUID_EMPTY.get())));
    static final Supplier<BaseFlowingFluid.Source> SOURCE = FLUIDS.register("pyrion", () -> new BaseFlowingFluid.Source(fluidProperties()));
    static final Supplier<BaseFlowingFluid.Flowing> FLOWING = FLUIDS.register("flowing_pyrion", () -> new BaseFlowingFluid.Flowing(fluidProperties()));
    static final Supplier<LiquidBlock> LIQUID = BLOCKS.register("pyrion", () -> new LiquidBlock(SOURCE.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).lightLevel(s -> 7)));
    static final Supplier<Item> BUCKET = ITEMS.register("pyrion_bucket", () -> new BucketItem(SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    static final Supplier<Item> RAW = ITEMS.registerSimpleItem("raw_pyrion");
    static final Supplier<Item> CRUSHED = ITEMS.registerSimpleItem("crushed_raw_pyrion");
    static final Supplier<Item> STEEL_PLATE = ITEMS.registerSimpleItem("pyrion_steel_plate");
    static final Supplier<Item> FOCUS = ITEMS.registerSimpleItem("pyrion_focus");
    static final Supplier<Item> GOLEM_CORE = ITEMS.registerSimpleItem("golem_core");
    static final Supplier<Item> PRECISION_TRANSMISSION = ITEMS.registerSimpleItem("precision_transmission");
    static final Supplier<Item> DRIVE_CORE = ITEMS.registerSimpleItem("pyrion_drive_core");
    static final Supplier<Item> CRYSTAL = ITEMS.registerSimpleItem("pyrion_crystal");
    static final Supplier<Item> GROVE_PAGE = ITEMS.register("grove_page", () -> new SpellPage(SpellPage::grow));
    static final Supplier<Item> MOTH_PAGE = ITEMS.register("moth_page", () -> new SpellPage(SpellPage::seek));
    static final Supplier<Item> CRUCIBLE = ITEMS.registerSimpleItem("crucible");
    static final Supplier<Item> VIAL = ITEMS.registerSimpleItem("sealed_vial");
    static final Supplier<SampleVial> GLOW_VIAL = ITEMS.register("glow_vial", SampleVial::glow);
    static final DeferredBlock<Apothecary> BREW_POT = BLOCKS.register("brew_pot", () -> new Apothecary(false));
    static final DeferredBlock<MechanicalBrewPot> MECHANICAL_POT = BLOCKS.register("mechanical_brew_pot",
            () -> withCreate() ? CreateDrive.pot() : new MechanicalBrewPot());
    static final DeferredBlock<Apothecary> VIAL_RACK = BLOCKS.register("vial_rack", () -> new Apothecary(true));
    static final Supplier<BlockEntityType<Apothecary.Contents>> APOTHECARY = ENTITIES.register("apothecary",
            () -> BlockEntityType.Builder.of(Apothecary.Contents::new, BREW_POT.get(), MECHANICAL_POT.get(), VIAL_RACK.get()).build(null));
    static final Supplier<Item> FRAME = ITEMS.registerSimpleItem("wooden_frame");
    static final Supplier<Item> WHEEL_HUB = ITEMS.registerSimpleItem("wheel_hub");
    static final Supplier<Item> COPPER_BAND = ITEMS.registerSimpleItem("copper_band");
    static final Supplier<Item> COPPER_PLATE = ITEMS.registerSimpleItem("copper_plate");
    static final Supplier<Item> IRON_PLATE = ITEMS.registerSimpleItem("iron_plate");
    static final Supplier<Item> FIREBRICK = ITEMS.registerSimpleItem("firebrick");
    static final Supplier<Item> GREEN_BRICK = ITEMS.registerSimpleItem("unfired_brick");
    static final Supplier<Item> HAMMER = ITEMS.register("smithing_hammer", SmithingHammer::new);
    static final DeferredBlock<BenchAnvil> ANVIL = BLOCKS.register("simple_anvil", BenchAnvil::new);
    static final Supplier<BlockEntityType<BenchAnvil.Work>> ANVIL_WORK = ENTITIES.register("anvil_work",
            () -> BlockEntityType.Builder.of(BenchAnvil.Work::new, ANVIL.get()).build(null));
    static final DeferredBlock<ResearchTable> RESEARCH_TABLE = BLOCKS.register("research_table", ResearchTable::new);
    static final Supplier<BlockEntityType<ResearchTable.Top>> RESEARCH_TOP = ENTITIES.register("research_top",
            () -> BlockEntityType.Builder.of(ResearchTable.Top::new, RESEARCH_TABLE.get()).build(null));
    static final DeferredBlock<PyrionLantern> LANTERN = BLOCKS.register("pyrion_lantern", PyrionLantern::new);
    static final Supplier<BlockEntityType<PyrionLantern.Light>> LANTERN_LIGHT = ENTITIES.register("lantern_light",
            () -> BlockEntityType.Builder.of(PyrionLantern.Light::new, LANTERN.get()).build(null));
    static final Supplier<Item> WRENCH = ITEMS.register("wrench", WorkshopWrench::new);
    static final Supplier<Item> TOTEM = ITEMS.register("pyrion_totem", Totem::new);
    static final Supplier<Item> JOURNAL = ITEMS.register("workshop_guide", WorkshopGuide::new);
    static final Supplier<Item> RESEARCH_NOTE = ITEMS.register("research_note", ResearchNote::new);
    static final Supplier<Item> COMPASS = ITEMS.register("pyrion_compass", PyrionCompass::new);
    static final Supplier<Item> WIND_PENDANT = ITEMS.register("wind_pendant", WoodlandCurio::new);
    static final Supplier<Item> ANTLER_PENDANT = ITEMS.register("antler_pendant", WoodlandCurio::new);
    static final Supplier<Item> AMBER_BRACELET = ITEMS.register("amber_bracelet", WoodlandCurio::new);
    static final Supplier<Item> RING_IRON_CUFF = ITEMS.register("ring_iron_cuff", WoodlandCurio::new);
    static final DeferredBlock<SapKnot> SAP_KNOT = BLOCKS.register("sap_knot", SapKnot::new);
    static final DeferredBlock<ClayShell> CLAY_SHELL = BLOCKS.register("clay_shell", ClayShell::new);
    static final DeferredBlock<FigCicada> CICADA_SHELL = BLOCKS.register("cicada_shell", () -> new FigCicada(true));
    static final DeferredBlock<FigCicada> FIG_CICADA = BLOCKS.register("fig_cicada", () -> new FigCicada(false));
    static final DeferredBlock<ApricotBracket> APRICOT_BRACKET = BLOCKS.register("apricot_bracket", ApricotBracket::new);
    static final DeferredBlock<GroveCutting> LANTERN_BED = BLOCKS.register("lantern_bed", () -> new GroveCutting(false));
    static final DeferredBlock<GroveCutting> HANGING_SHOOT = BLOCKS.register("hanging_shoot", () -> new GroveCutting(true));
    static final Supplier<SimpleParticleType> CONDENSATE = PARTICLES.register("condensate", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> PIPE_GLINT = PARTICLES.register("pipe_glint", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> FORGE_SPARK = PARTICLES.register("forge_spark", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> WAVE = PARTICLES.register("blade_wave", () -> new SimpleParticleType(false));
    static final DeferredBlock<CaveLamp> CAVE_LAMP = BLOCKS.register("cave_lamp", CaveLamp::new);
    static final Supplier<Item> LOOM_SILK = ITEMS.registerSimpleItem("loom_silk");
    static final Supplier<Item> REED_SPRING = ITEMS.registerSimpleItem("ring_spring");
    static final Supplier<Item> FIELD_FLASK = ITEMS.register("field_flask", FieldFlask::new);
    static final Supplier<SimpleParticleType> MOTH = PARTICLES.register("veil_moth", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> ASCENT = PARTICLES.register("fruit_ascent", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> RISING_FRUIT = PARTICLES.register("rising_fruit", () -> new SimpleParticleType(false));
    static final DeferredBlock<Driftfruit> DRIFTFRUIT = BLOCKS.register("driftfruit", Driftfruit::new);
    static final DeferredBlock<FruitRack> FRUIT_RACK = BLOCKS.register("fruit_rack", FruitRack::new);
    static final Supplier<BlockEntityType<FruitRack.Batch>> RACK_BATCH = ENTITIES.register("fruit_rack",
            () -> BlockEntityType.Builder.of(FruitRack.Batch::new, FRUIT_RACK.get()).build(null));
    static final Supplier<Item> DRIED_DRIFTFRUIT = ITEMS.registerSimpleItem("dried_driftfruit",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(3).saturationModifier(.5f).fast().build()));
    static final DeferredBlock<ShoreFruit> STRANDED_FRUIT = BLOCKS.register("stranded_fruit", ShoreFruit::new);
    static final DeferredBlock<ShoreFruit> FRUIT_HUSK = BLOCKS.register("fruit_husk", ShoreFruit::new);
    static final DeferredBlock<HuskLamp> HUSK_LAMP = BLOCKS.register("husk_lamp", HuskLamp::new);
    static final DeferredBlock<BentReed> BENT_REED = BLOCKS.register("bent_reed", BentReed::new);
    static final DeferredBlock<FanFern> CUPLEAF = BLOCKS.register("cupleaf", () -> new FanFern(BlockBehaviour.Properties.ofFullCopy(Blocks.FERN).lightLevel(state -> 5)));
    static final Supplier<SimpleParticleType> DRIFT_SEED = PARTICLES.register("drift_seed", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> GROVE_FIREFLY = PARTICLES.register("grove_firefly", () -> new SimpleParticleType(false));
    static final Supplier<SimpleParticleType> CAP_SPORE = PARTICLES.register("cap_spore", () -> new SimpleParticleType(false));
    static final DeferredBlock<Block> RING_ORE = BLOCKS.registerSimpleBlock("ring_iron_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).sound(PyrionSounds.ORE));
    static final DeferredBlock<Block> CREEKSTONE = BLOCKS.registerSimpleBlock("creekstone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.COLOR_CYAN));
    static final DeferredBlock<Block> WORN_PAVERS = BLOCKS.registerSimpleBlock("worn_pavers",
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS).mapColor(MapColor.TERRACOTTA_LIGHT_GRAY));
    static final DeferredBlock<Block> DUSK_SLATE = BLOCKS.registerSimpleBlock("dusk_slate",
            BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE).mapColor(MapColor.TERRACOTTA_PURPLE));
    static final DeferredBlock<Block> LEAF_MOULD = BLOCKS.registerSimpleBlock("leaf_mould",
            BlockBehaviour.Properties.ofFullCopy(Blocks.ROOTED_DIRT).mapColor(MapColor.DIRT));
    static final DeferredBlock<Block> SHELL_LIMESTONE = BLOCKS.registerSimpleBlock("shell_limestone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.CALCITE).mapColor(MapColor.SAND));
    static final DeferredBlock<Block> LICHEN_TUFF = BLOCKS.registerSimpleBlock("lichen_tuff",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.TERRACOTTA_YELLOW));
    static final DeferredBlock<Block> FROST_SCREE = BLOCKS.registerSimpleBlock("frost_scree",
            BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).mapColor(MapColor.TERRACOTTA_LIGHT_BLUE));
    static final DeferredBlock<Block> CINDER_BRECCIA = BLOCKS.registerSimpleBlock("cinder_breccia",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.TERRACOTTA_RED));
    static final DeferredBlock<Block> WIND_TUFF = BLOCKS.registerSimpleBlock("wind_tuff",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.SAND));
    static final DeferredBlock<Block> GOLDEN_SOD = BLOCKS.registerSimpleBlock("golden_sod",
            BlockBehaviour.Properties.ofFullCopy(Blocks.ROOTED_DIRT).mapColor(MapColor.COLOR_YELLOW).sound(SoundType.GRASS));
    static final DeferredBlock<FanFern> WIND_FLAX = BLOCKS.register("wind_flax",
            () -> new FanFern(BlockBehaviour.Properties.ofFullCopy(Blocks.FERN)));
    static final Supplier<Item> WIND_FLOSS = ITEMS.registerSimpleItem("wind_floss");
    static final DeferredBlock<Block> FROST_GNEISS = BLOCKS.registerSimpleBlock("frost_gneiss",
            BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).mapColor(MapColor.TERRACOTTA_LIGHT_BLUE));
    static final DeferredBlock<Block> BANDED_ICE = BLOCKS.registerSimpleBlock("banded_ice",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE));
    static final DeferredBlock<Block> SCALE_ICE = BLOCKS.registerSimpleBlock("scale_ice",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE).strength(1.3F));
    static final DeferredBlock<Block> VEIN_ICE = BLOCKS.registerSimpleBlock("vein_ice",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE));
    static final DeferredBlock<Block> RESIN_ICE = BLOCKS.registerSimpleBlock("resin_ice",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE).strength(.9F));
    static final Supplier<Item> FROST_RESIN = ITEMS.registerSimpleItem("frost_resin");
    static final DeferredBlock<Block> SHELLSTONE = BLOCKS.registerSimpleBlock("shellstone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.CALCITE));
    static final DeferredBlock<Block> TIDE_STONE = BLOCKS.registerSimpleBlock("tide_stone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.PRISMARINE));
    static final DeferredBlock<Block> PEARL_REEF = BLOCKS.registerBlock("pearl_reef", PearlReefBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.PRISMARINE).lightLevel(state -> 6));
    static final Supplier<Item> TIDE_PEARL = ITEMS.registerSimpleItem("tide_pearl");
    static final Supplier<Item> TWIN_CREST = ITEMS.registerSimpleItem("twin_crest");
    static final Supplier<Item> SLUICE_PIN = ITEMS.registerSimpleItem("sluice_pin");
    static final Supplier<Item> STORM_BARB = ITEMS.registerSimpleItem("storm_barb");
    static final Supplier<TideConch> TIDE_CONCH = ITEMS.register("tide_conch", TideConch::new);
    static final DeferredBlock<ChimeStone> CHIME_STONE = BLOCKS.register("chime_stone", ChimeStone::new);
    static final DeferredBlock<Block> GLOW_AMBER = BLOCKS.registerSimpleBlock("glow_amber",
            BlockBehaviour.Properties.ofFullCopy(Blocks.SHROOMLIGHT).strength(.65f).lightLevel(state -> 15));
    static final DeferredBlock<CrownStone> FORGE_SEAL = BLOCKS.register("forge_seal", CrownStone::new);
    static final DeferredBlock<CrownStone> CROWN_STONE = BLOCKS.register("crown_stone", CrownStone::new);
    static final DeferredBlock<TrophyBlock> STAG_TROPHY = BLOCKS.register("stag_trophy", TrophyBlock::new);
    static final DeferredBlock<TrophyBlock> GOLEM_TROPHY = BLOCKS.register("golem_trophy", TrophyBlock::new);
    static final Supplier<BlockEntityType<TrophyBlock.Display>> TROPHY_DISPLAY = ENTITIES.register("trophy_display",
            () -> BlockEntityType.Builder.of(TrophyBlock.Display::new, STAG_TROPHY.get(), GOLEM_TROPHY.get()).build(null));
    static final Supplier<DataComponentType<HuntTrophies.Mark>> HUNT_MARK = COMPONENTS.registerComponentType("hunt_mark",
            builder -> builder.persistent(HuntTrophies.Mark.CODEC));
    static final DeferredBlock<Block> SHED_CROWN = BLOCKS.registerSimpleBlock("shed_crown",
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD).noOcclusion().noCollission().lightLevel(state -> 14));
    static final Supplier<Item> RESONANT_FRUIT = ITEMS.register("resonant_fruit", () -> new SnowballItem(new Item.Properties().stacksTo(16)) {
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.pyrion.resonant_fruit.hint").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    });
    static final Supplier<Item> GLOWFRUIT = ITEMS.register("glowfruit", () -> new Item(new Item.Properties().food(
            new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(.4f).alwaysEdible()
                    .effect(() -> new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.NIGHT_VISION, 2400), 1f).build())));
    static final DeferredBlock<RootBloom> ROOT_BLOOM = BLOCKS.register("root_bloom", RootBloom::new);
    static final DeferredBlock<AmethystClusterBlock> RING_BLOOM = BLOCKS.register("ring_bloom", () ->
            new AmethystClusterBlock(8, 2, BlockBehaviour.Properties.ofFullCopy(Blocks.SMALL_AMETHYST_BUD)
                    .noCollission().lightLevel(state -> 11)));
    static final Supplier<Item> RAW_RING = ITEMS.registerSimpleItem("raw_ring_iron");
    static final Supplier<Item> RING_INGOT = ITEMS.registerSimpleItem("ring_iron_ingot");
    static final Supplier<Item> RING_RESIN = ITEMS.registerSimpleItem("ring_resin");
    static final DeferredBlock<TrailMarker> TRAIL_POST = BLOCKS.register("trail_post", TrailMarker::new);
    static final DeferredBlock<TrailMarker> SPUR_POST = BLOCKS.register("spur_post", TrailMarker::new);
    static final DeferredBlock<GroveThreshold> GROVE_SILL = BLOCKS.register("grove_sill", GroveThreshold::new);
    static final Supplier<BlockEntityType<GroveThreshold.Gate>> GROVE_GATE = ENTITIES.register("grove_gate",
            () -> BlockEntityType.Builder.of(GroveThreshold.Gate::new, GROVE_SILL.get()).build(null));
    static final DeferredBlock<Block> ORE = BLOCKS.registerSimpleBlock("pyrion_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).sound(PyrionSounds.ORE));
    static final DeferredBlock<Block> RICH = BLOCKS.registerSimpleBlock("rich_pyrion_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE).sound(PyrionSounds.ORE));
    static final DeferredBlock<KilnBlock> CORE = BLOCKS.register("kiln_core", KilnBlock::new);
    static final DeferredBlock<SteelFurnaceBlock> STEEL_FURNACE = BLOCKS.register("pyrion_blast_furnace",
            () -> withCreate() ? CreateDrive.furnace() : new SteelFurnaceBlock(SteelFurnaceBlock.settings()));
    static final Supplier<BlockEntityType<SteelFurnace>> STEEL_FURNACE_BE = ENTITIES.register("steel_furnace",
            () -> BlockEntityType.Builder.of(SteelFurnace::new, STEEL_FURNACE.get()).build(null));
    static final DeferredBlock<ForgingTableBlock> FORGING_TABLE = BLOCKS.register("forging_table", () -> withCreate() ? CreateDrive.press() : new ForgingTableBlock());
    static final Supplier<BlockEntityType<ForgingTable>> FORGING_BE = ENTITIES.register("forging_table",
            () -> BlockEntityType.Builder.of(ForgingTable::new, FORGING_TABLE.get()).build(null));
    static final DeferredBlock<AssemblyBlock> ASSEMBLY_TABLE = BLOCKS.register("assembly_table",
            () -> withCreate() ? CreateDrive.assembler() : new AssemblyBlock());
    static final Supplier<BlockEntityType<AssemblyTable>> ASSEMBLY_BE = ENTITIES.register("assembly_table",
            () -> BlockEntityType.Builder.of(AssemblyTable::new, ASSEMBLY_TABLE.get()).build(null));
    static final DeferredBlock<DriveBlock> WHEEL = BLOCKS.register("water_wheel", () -> withCreate() ? CreateDrive.wheel() : new DriveBlock(DriveBlock.Kind.WHEEL));
    static final DeferredBlock<DriveBlock> SHAFT = BLOCKS.register("drive_shaft", () -> DriveBlock.of(DriveBlock.Kind.SHAFT));
    static final DeferredBlock<DriveBlock> GEARBOX = BLOCKS.register("gearbox", () -> new DriveBlock(DriveBlock.Kind.GEARBOX));
    static final DeferredBlock<SailHub> HUB = BLOCKS.register("sail_hub", SailHub::new);
    static final DeferredBlock<SailHub> PRECISION_HUB = BLOCKS.register("precision_sail_hub", SailHub::new);
    static final DeferredBlock<SailLink> MIST = BLOCKS.register("mist_duct", () -> new SailLink(BlockBehaviour.Properties.of().strength(1).sound(PyrionSounds.CLAY)));
    static final DeferredBlock<SailHub> STILL = BLOCKS.register("mist_still", CondenserBlock::new);
    static final Supplier<BlockEntityType<SailRotor>> ROTOR = ENTITIES.register("sail_rotor",
            () -> BlockEntityType.Builder.of(SailRotor::new, HUB.get(), PRECISION_HUB.get(), STILL.get()).build(null));
    static final DeferredBlock<SailLink> SPAR = BLOCKS.register("sail_spar", () -> new SailLink(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).sound(PyrionSounds.WOOD)));
    static final DeferredBlock<SailCloth> CANVAS = BLOCKS.register("sail_canvas", SailCloth::new);
    static final DeferredBlock<DriveBlock> CRANK = BLOCKS.register("hand_crank", () -> new DriveBlock(DriveBlock.Kind.CRANK));
    static final Supplier<BlockEntityType<DriveUnit>> DRIVE_BE = ENTITIES.register("drive_unit",
            () -> BlockEntityType.Builder.of(DriveUnit::new, WHEEL.get(), SHAFT.get(), GEARBOX.get(), CRANK.get()).build(null));
    static final DeferredBlock<PyrionPipeBlock> PIPE = BLOCKS.register("pyrion_pipe", PyrionPipeBlock::new);
    static final DeferredBlock<TankBlock> TANK = BLOCKS.register("pyrion_tank", TankBlock::new);
    static final DeferredBlock<StockBoard> STOCK_BOARD = BLOCKS.register("stock_board", StockBoard::new);
    static final DeferredBlock<BreathGarden> BREATH_GARDEN = BLOCKS.register("breath_garden", BreathGarden::new);
    static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final Supplier<net.minecraft.world.inventory.MenuType<ResearchNoteMenu>> RESEARCH_NOTE_MENU =
            MENUS.register("research_note", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(ResearchNoteMenu::new));
    static final Supplier<net.minecraft.world.inventory.MenuType<SteelFurnaceMenu>> STEEL_FURNACE_MENU = MENUS.register("steel_furnace",
            () -> new net.minecraft.world.inventory.MenuType<>(SteelFurnaceMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<ForgingMenu>> FORGING_MENU = MENUS.register("forging_table",
            () -> new net.minecraft.world.inventory.MenuType<>(ForgingMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<AssemblyMenu>> ASSEMBLY_MENU = MENUS.register("assembly_table",
            () -> new net.minecraft.world.inventory.MenuType<>(AssemblyMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<TankMenu>> TANK_MENU = MENUS.register("tank",
            () -> new net.minecraft.world.inventory.MenuType<>(TankMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<KilnMenu>> KILN_MENU = MENUS.register("kiln", () -> new net.minecraft.world.inventory.MenuType<>(KilnMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<BlockEntityType<WorkshopPort>> WORKSHOP_PORT = ENTITIES.register("workshop_port",
            () -> BlockEntityType.Builder.of(WorkshopPort::new, CORE.get(), STEEL_FURNACE.get(),
                    FORGING_TABLE.get(), ASSEMBLY_TABLE.get(), MECHANICAL_POT.get()).build(null));
    static final Supplier<BlockEntityType<Kiln>> KILN_BE = ENTITIES.register("kiln", () -> BlockEntityType.Builder.of(Kiln::new, CORE.get()).build(null));
    static final Supplier<BlockEntityType<Tank>> TANK_BE = ENTITIES.register("tank", () -> BlockEntityType.Builder.of(Tank::new, TANK.get()).build(null));

    static final Supplier<CreativeModeTab> WORKSHOP = TABS.register("workshop", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.pyrion.workshop"))
            .icon(() -> new ItemStack(TOTEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(TOTEM.get());
                output.accept(JOURNAL.get());
                output.accept(RESEARCH_NOTE.get());
                output.accept(GROVE_SILL.get());
                output.accept(CICADA_SHELL.get());
                output.accept(CLAY_SHELL.get());
                output.accept(TRAIL_POST.get());
                output.accept(RING_RESIN.get());
                output.accept(RING_ORE.get());
                output.accept(CREEKSTONE.get());
                output.accept(WORN_PAVERS.get());
                output.accept(DUSK_SLATE.get());
                output.accept(CHIME_STONE.get());
                output.accept(ROOT_BLOOM.get());
                output.accept(RING_BLOOM.get());
                output.accept(GLOW_AMBER.get());
                output.accept(GLOWFRUIT.get());
                output.accept(RESONANT_FRUIT.get());
                output.accept(SHED_CROWN.get());
                output.accept(STAG_TROPHY.get());
                output.accept(GOLEM_TROPHY.get());
                output.accept(RAW_RING.get());
                output.accept(RING_INGOT.get());
                output.accept(SPUR_POST.get());
                WoodlandFauna.eggs(output);
                output.accept(WRENCH.get());
                WorkshopTrees.REDHEART.display(output);
                WorkshopTrees.JADEVEIN.display(output);
                output.accept(WorkshopTrees.TASSEL.get());
                WorkshopTrees.BANNERFIG.display(output);
                WorkshopTrees.CLOUDCROWN.display(output);
                output.accept(WorkshopTrees.CLOUDCROWN_WOOD.get());
                output.accept(WorkshopTrees.LEAFDROP.get());
                output.accept(WorkshopTrees.FAN_FERN.get());
                for (var plant : ForestFlora.values()) output.accept(plant.block.get());
                for (var block : FungalBlocks.ALL) output.accept(block.get());
                output.accept(DRIFTFRUIT.get());
                output.accept(FRUIT_RACK.get());
                output.accept(DRIED_DRIFTFRUIT.get());
                RegionalTea.display(output);
                output.accept(STRANDED_FRUIT.get());
                output.accept(FRUIT_HUSK.get());
                output.accept(HUSK_LAMP.get());
                output.accept(REED_SPRING.get());
                output.accept(LOOM_SILK.get());
                output.accept(CAVE_LAMP.get());
                output.accept(FIELD_FLASK.get());
                output.accept(BENT_REED.get());
                output.accept(APRICOT_BRACKET.get());
                output.accept(LANTERN_BED.get());
                output.accept(HANGING_SHOOT.get());
                output.accept(CUPLEAF.get());
                WorkshopTrees.COPPERPINE.display(output);
                WorkshopTrees.HONEYPLUM.display(output);
                WorkshopTrees.SILVERWILLOW.display(output);
                WorkshopTrees.INKPLUME.display(output);
                output.accept(WorkshopTrees.GRIP.get());
                output.accept(ORE.get());
                output.accept(RICH.get());
                output.accept(RAW.get());
                output.accept(CRUSHED.get());
                output.accept(CRYSTAL.get());
                output.accept(LANTERN.get());
                output.accept(WIND_PENDANT.get());
                output.accept(ANTLER_PENDANT.get());
                output.accept(AMBER_BRACELET.get());
                output.accept(RING_IRON_CUFF.get());
                output.accept(COMPASS.get());
                output.accept(ANVIL.get());
                output.accept(RESEARCH_TABLE.get());
                output.accept(GROVE_PAGE.get());
                output.accept(MOTH_PAGE.get());
                output.accept(CRUCIBLE.get());
                output.accept(BREW_POT.get());
                output.accept(MECHANICAL_POT.get());
                output.accept(VIAL_RACK.get());
                output.accept(VIAL.get());
                output.accept(GLOW_VIAL.get());
                Alchemy.display(output);
                AlchemyMaterials.display(output);
                RegionalCraft.display(output);
                GemCurios.display(output);
                output.accept(WorkshopMaterials.GLUE.get());
                output.accept(WorkshopMaterials.THREAD.get());
                output.accept(WorkshopMaterials.SAND.get());
                Infusion.display(output);
                output.accept(HAMMER.get());
                output.accept(COPPER_PLATE.get());
                output.accept(IRON_PLATE.get());
                output.accept(COPPER_BAND.get());
                output.accept(GREEN_BRICK.get());
                output.accept(FIREBRICK.get());
                output.accept(FRAME.get());
                output.accept(WHEEL_HUB.get());

                output.accept(CORE.get());
                output.accept(STEEL_FURNACE.get());
                SteelGear.addToTab(output);


                output.accept(TANK.get());
                output.accept(PIPE.get());
                output.accept(CRANK.get());
                output.accept(SPAR.get());
                output.accept(HUB.get());
                output.accept(PRECISION_HUB.get());
                output.accept(MIST.get());
                output.accept(STILL.get());
                output.accept(CANVAS.get());
                output.accept(SHAFT.get());
                output.accept(GEARBOX.get());
                output.accept(WHEEL.get());
                output.accept(STEEL_PLATE.get());
                output.accept(FOCUS.get());
                output.accept(DRIVE_CORE.get());
                output.accept(GOLEM_CORE.get());
                output.accept(PRECISION_TRANSMISSION.get());
                InlayCore.addToTab(output);
                output.accept(FORGING_TABLE.get());
                output.accept(STOCK_BOARD.get());
                output.accept(BREATH_GARDEN.get());
                output.accept(ASSEMBLY_TABLE.get());
                output.accept(BUCKET.get());
                output.accept(LEAF_MOULD.get());
                output.accept(SHELL_LIMESTONE.get());
                output.accept(LICHEN_TUFF.get());
                output.accept(FROST_SCREE.get());
                output.accept(CINDER_BRECCIA.get());
                output.accept(WIND_TUFF.get());
                output.accept(GOLDEN_SOD.get());
                output.accept(WIND_FLAX.get());
                output.accept(WIND_FLOSS.get());
                output.accept(FROST_GNEISS.get());
                output.accept(BANDED_ICE.get());
                output.accept(SCALE_ICE.get());
                output.accept(VEIN_ICE.get());
                output.accept(RESIN_ICE.get());
                output.accept(FROST_RESIN.get());
                output.accept(SHELLSTONE.get());
                output.accept(TIDE_STONE.get());
                output.accept(PEARL_REEF.get());
                output.accept(TIDE_PEARL.get());
                output.accept(TWIN_CREST.get());
                output.accept(SLUICE_PIN.get());
                output.accept(STORM_BARB.get());
                output.accept(TIDE_CONCH.get());
                HorizonTrees.display(output);
                HorizonMaterials.display(output);
            }).build());

    static {
        HorizonTrees.register();
        HorizonMaterials.register();
        InlayCore.register();
        Infusion.values();
        Alchemy.register();
        WorkshopMaterials.register();
        AlchemyMaterials.register();
        RegionalCraft.register();
        GemCurios.register();
        AdvancedBrewing.register();
        ITEMS.registerSimpleBlockItem(WorkshopTrees.TASSEL);
        WorkshopTrees.REDHEART.registerItems();
        WorkshopTrees.JADEVEIN.registerItems();
        WorkshopTrees.BANNERFIG.registerItems();
        WorkshopTrees.CLOUDCROWN.registerItems();
        ITEMS.registerSimpleBlockItem(WorkshopTrees.CLOUDCROWN_WOOD);
        ITEMS.registerSimpleBlockItem(WorkshopTrees.LEAFDROP);
        ITEMS.registerSimpleBlockItem(WorkshopTrees.FAN_FERN);
        for (var block : FungalBlocks.ALL) ITEMS.registerSimpleBlockItem(block);
        ITEMS.registerSimpleBlockItem(DRIFTFRUIT);
        ITEMS.registerSimpleBlockItem(FRUIT_RACK);
        ITEMS.register("stranded_fruit", () -> new PlaceOnWaterBlockItem(STRANDED_FRUIT.get(), new Item.Properties()));
        ITEMS.register("fruit_husk", () -> new PlaceOnWaterBlockItem(FRUIT_HUSK.get(), new Item.Properties()));
        ITEMS.registerSimpleBlockItem(HUSK_LAMP);
        ITEMS.registerSimpleBlockItem(ANVIL);
        ITEMS.registerSimpleBlockItem(RESEARCH_TABLE);
        ITEMS.registerSimpleBlockItem(BREW_POT);
        ITEMS.registerSimpleBlockItem(MECHANICAL_POT);
        ITEMS.registerSimpleBlockItem(VIAL_RACK);
        ITEMS.registerSimpleBlockItem(LANTERN);
        ITEMS.registerSimpleBlockItem(CAVE_LAMP);
        ITEMS.registerSimpleBlockItem(BENT_REED);
        ITEMS.registerSimpleBlockItem(APRICOT_BRACKET);
        ITEMS.registerSimpleBlockItem(LANTERN_BED);
        ITEMS.registerSimpleBlockItem(HANGING_SHOOT);
        ITEMS.registerSimpleBlockItem(CUPLEAF);
        WorkshopTrees.COPPERPINE.registerItems();
        WorkshopTrees.HONEYPLUM.registerItems();
        WorkshopTrees.SILVERWILLOW.registerItems();
        WorkshopTrees.INKPLUME.registerItems();
        ITEMS.register("grove_sill", () -> new BlockItem(GROVE_SILL.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
                super.appendHoverText(stack, context, lines, flag);
                lines.add(Component.translatable("tooltip.pyrion.grove_sill"));
                lines.add(Component.translatable("pyrion.gate.frame"));
            }
        });
        ITEMS.registerSimpleBlockItem(CICADA_SHELL);
        ITEMS.registerSimpleBlockItem(CLAY_SHELL);
        ITEMS.registerSimpleBlockItem(TRAIL_POST);
        ITEMS.registerSimpleBlockItem(SPUR_POST);
        ITEMS.registerSimpleBlockItem(RING_ORE);
        ITEMS.registerSimpleBlockItem(CREEKSTONE);
        ITEMS.registerSimpleBlockItem(WORN_PAVERS);
        ITEMS.registerSimpleBlockItem(DUSK_SLATE);
        ITEMS.registerSimpleBlockItem(LEAF_MOULD);
        ITEMS.registerSimpleBlockItem(SHELL_LIMESTONE);
        ITEMS.registerSimpleBlockItem(LICHEN_TUFF);
        ITEMS.registerSimpleBlockItem(FROST_SCREE);
        ITEMS.registerSimpleBlockItem(CINDER_BRECCIA);
        ITEMS.registerSimpleBlockItem(WIND_TUFF);
        ITEMS.registerSimpleBlockItem(GOLDEN_SOD);
        ITEMS.registerSimpleBlockItem(WIND_FLAX);
        ITEMS.registerSimpleBlockItem(FROST_GNEISS);
        ITEMS.registerSimpleBlockItem(BANDED_ICE);
        ITEMS.registerSimpleBlockItem(SCALE_ICE);
        ITEMS.registerSimpleBlockItem(VEIN_ICE);
        ITEMS.registerSimpleBlockItem(RESIN_ICE);
        ITEMS.registerSimpleBlockItem(SHELLSTONE);
        ITEMS.registerSimpleBlockItem(TIDE_STONE);
        ITEMS.registerSimpleBlockItem(PEARL_REEF);
        ITEMS.registerSimpleBlockItem(CHIME_STONE);
        ITEMS.registerSimpleBlockItem(ROOT_BLOOM);
        ITEMS.registerSimpleBlockItem(RING_BLOOM);
        ITEMS.registerSimpleBlockItem(GLOW_AMBER);
        ITEMS.registerSimpleBlockItem(SHED_CROWN);
        ITEMS.registerSimpleBlockItem(STAG_TROPHY);
        ITEMS.registerSimpleBlockItem(GOLEM_TROPHY);
        ITEMS.registerSimpleBlockItem(ORE);
        ITEMS.registerSimpleBlockItem(RICH);
        ITEMS.registerSimpleBlockItem(CORE);
        ITEMS.registerSimpleBlockItem(STEEL_FURNACE);
        ITEMS.registerSimpleBlockItem(TANK);
        ITEMS.registerSimpleBlockItem(PIPE);
        ITEMS.registerSimpleBlockItem(CRANK);
        ITEMS.registerSimpleBlockItem(SPAR);
        ITEMS.registerSimpleBlockItem(HUB);
        ITEMS.registerSimpleBlockItem(PRECISION_HUB);
        ITEMS.registerSimpleBlockItem(MIST);
        ITEMS.registerSimpleBlockItem(STILL);
        ITEMS.registerSimpleBlockItem(CANVAS);
        ITEMS.registerSimpleBlockItem(SHAFT);
        ITEMS.registerSimpleBlockItem(GEARBOX);
        ITEMS.registerSimpleBlockItem(WHEEL);
        ITEMS.registerSimpleBlockItem(FORGING_TABLE);
        ITEMS.registerSimpleBlockItem(STOCK_BOARD);
        ITEMS.registerSimpleBlockItem(BREATH_GARDEN);
        ITEMS.registerSimpleBlockItem(ASSEMBLY_TABLE);
    }

    static boolean withCreate() { return net.neoforged.fml.ModList.get().isLoaded("create"); }

    public Pyrion(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, RenderConfig.SPEC);
        COMPONENTS.register(bus);
        if (withCreate()) {
            CreateFurnaceArms.register(bus);
            CreateDrive.register();
        }
        ForestFlora.values();
        WoodlandFauna.register(bus);
        WoodlandBiomes.register(bus);
        GroveFeature.TYPES.register(bus);
        RootPit.register(bus);
        WoodlandStructures.register(bus);
        ForgingPlan.register(bus);
        CulinarySeasoning.SERIALIZERS.register(bus);
        RegionalTea.register();
        ResearchPlan.register(bus);
        RainCache.register(bus);
        LossaTrials.register(bus);
        BLOCKS.register(bus);
        PyrionSounds.register(bus);
        PARTICLES.register(bus);
        SteelGear.register(bus);
        DrivenTools.register();
        NeoForge.EVENT_BUS.addListener(GearCharge::drivenDefense);
        PyrionShield.register();
        NeoForge.EVENT_BUS.addListener(PyrionArmor::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SampleVial::salvage);
        NeoForge.EVENT_BUS.addListener(PyrionCompass::tick);
        NeoForge.EVENT_BUS.addListener(PyrionArmor::onFall);
        ITEMS.register(bus);
        FLUIDS.register(bus);
        TYPES.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::capabilities);
        bus.addListener(OreWash::setup);
        bus.addListener(WorkshopGuide::register);
        FieldJournal.register();
        TABS.register(bus);
        MENUS.register(bus);
        NeoForge.EVENT_BUS.addListener(this::giveStarterItems);
        NeoForge.EVENT_BUS.addListener(GroveArrival::tick);
        NeoForge.EVENT_BUS.addListener(GroveArrival::stop);
        NeoForge.EVENT_BUS.addListener(TankBlock::useContainerOnTank);
        NeoForge.EVENT_BUS.addListener(ForgingTableBlock::fillBucket);
        NeoForge.EVENT_BUS.addListener(AssemblyBlock::fillBucket);
        NeoForge.EVENT_BUS.addListener(ResearchTable::takeSample);
        NeoForge.EVENT_BUS.addListener(RootBloom::footstep);
        NeoForge.EVENT_BUS.addListener(VeilMoths::mined);
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    private static BaseFlowingFluid.Properties fluidProperties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).block(LIQUID).bucket(BUCKET);
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FieldFlask.Reservoir(stack), FIELD_FLASK.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            if (state.getValue(SailHub.TOP) || state.getValue(CondenserBlock.CELL) > 4 || side == net.minecraft.core.Direction.UP) return null;
            var root = CondenserBlock.root(pos, state);
            return level.isLoaded(root) && level.getBlockEntity(root) instanceof SailRotor unit ? unit.output : null;
        }, STILL.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, entity, side) -> new PyrionPipe(level, pos, side), PIPE.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            int cell = state.getValue(SteelFurnaceBlock.CELL);
            var front = state.getValue(SteelFurnaceBlock.FACING);
            if (cell != SteelFurnaceBlock.PORT || side != null && WorkshopFace.at(state, side) != WorkshopFace.FLUID_IN) return null;
            var root = SteelFurnaceBlock.controller(pos, state);
            if (!level.isLoaded(root)) return null;
            var core = level.getBlockState(root);
            if (!core.is(state.getBlock()) || core.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE
                    || core.getValue(SteelFurnaceBlock.FACING) != front) return null;
            return level.getBlockEntity(root) instanceof SteelFurnace furnace ? WorkshopPort.bind(entity, furnace, furnace.inlet()) : null;
        }, STEEL_FURNACE.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            WorkshopFrame frame = (WorkshopFrame) state.getBlock();
            int cell = state.getValue(frame.cellProperty());
            if (side == null) {
                if (cell != frame.backPort()) return null;
            } else {
                var face = WorkshopFace.at(state, side);
                if (face != WorkshopFace.FLUID_IN && face != WorkshopFace.FLUID_OUT) return null;
            }
            var machine = WorkshopFrame.machine(level, pos);
            if (machine instanceof ForgingTable table) return WorkshopPort.bind(entity, table, table.inlet);
            if (machine instanceof AssemblyTable table) return WorkshopPort.bind(entity, table, table.inlet);
            return null;
        }, FORGING_TABLE.get(), ASSEMBLY_TABLE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> {
            var face = side == null ? WorkshopFace.ANVIL : WorkshopFace.at(state, side);
            if (face != WorkshopFace.FEED && face != WorkshopFace.PRODUCT && face != WorkshopFace.ANVIL) return null;
            var machine = WorkshopFrame.machine(level, pos);
            return machine instanceof ForgingTable table ? WorkshopItems.forgePort(table, pos,
                    state.getValue(WorkshopFrame.FACING), state.getValue(WorkshopFrame.CELL), face) : null;
        }, FORGING_TABLE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) ->
                FurnacePorts.items(level, pos, state, side), CORE.get(), STEEL_FURNACE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, MechanicalBrewPot::items, MECHANICAL_POT.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, RACK_BATCH.get(), (rack, side) -> rack);
        event.registerBlock(Capabilities.FluidHandler.BLOCK, MechanicalBrewPot::fluids, MECHANICAL_POT.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK_BE.get(), (tank, side) -> tank.port());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            var kiln = KilnBlock.machine(level, pos, state);
            return kiln != null && kiln.hasOutputFace(pos, side) ? WorkshopPort.bind(entity, kiln, kiln.output) : null;
        }, CORE.get());
    }

    private void giveStarterItems(PlayerEvent.PlayerLoggedInEvent event) {
        var player = event.getEntity();
        var persistent = player.getPersistentData();
        var data = persistent.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (!data.getBoolean("pyrion_received_journal")) {
            var book = new ItemStack(JOURNAL.get());
            if (!player.getInventory().contains(book) && !player.addItem(book)) player.drop(book, false);
            data.putBoolean("pyrion_received_journal", true);
        }
        persistent.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, data);
    }
}
