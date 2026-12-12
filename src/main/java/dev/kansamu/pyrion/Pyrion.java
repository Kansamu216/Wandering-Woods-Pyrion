package dev.kansamu.pyrion;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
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
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ID);
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final Supplier<FluidType> TYPE = TYPES.register("pyrion", () -> new FluidType(FluidType.Properties.create().lightLevel(7)));
    static final Supplier<BaseFlowingFluid.Source> SOURCE = FLUIDS.register("pyrion", () -> new BaseFlowingFluid.Source(fluidProperties()));
    static final Supplier<BaseFlowingFluid.Flowing> FLOWING = FLUIDS.register("flowing_pyrion", () -> new BaseFlowingFluid.Flowing(fluidProperties()));
    static final Supplier<LiquidBlock> LIQUID = BLOCKS.register("pyrion", () -> new LiquidBlock(SOURCE.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).lightLevel(s -> 7)));
    static final Supplier<Item> BUCKET = ITEMS.register("pyrion_bucket", () -> new BucketItem(SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    static final Supplier<Item> RAW = ITEMS.registerSimpleItem("raw_pyrion");
    static final Supplier<Item> CRYSTAL = ITEMS.registerSimpleItem("pyrion_crystal");
    static final Supplier<Item> GUIDE = ITEMS.register("workshop_guide", WorkshopGuide::new);
    static final Supplier<Item> TOTEM = ITEMS.register("pyrion_totem", Totem::new);
    static final DeferredBlock<SapKnot> SAP_KNOT = BLOCKS.register("sap_knot", SapKnot::new);
    static final DeferredBlock<FigCicada> FIG_CICADA = BLOCKS.register("fig_cicada", FigCicada::new);
    static final Supplier<SoundEvent> CICADA_CALL = SOUNDS.register("fig_cicada.call",
            () -> SoundEvent.createVariableRangeEvent(id("fig_cicada.call")));
    static final Supplier<SoundEvent> ECHO_WINDUP = SOUNDS.register("ferry_crab.windup",
            () -> SoundEvent.createVariableRangeEvent(id("ferry_crab.windup")));
    static final Supplier<SoundEvent> ECHO_STRIKE = SOUNDS.register("ferry_crab.echo",
            () -> SoundEvent.createVariableRangeEvent(id("ferry_crab.echo")));
    static final DeferredBlock<ApricotBracket> APRICOT_BRACKET = BLOCKS.register("apricot_bracket", ApricotBracket::new);
    static final Supplier<SimpleParticleType> GROVE_FIREFLY = PARTICLES.register("grove_firefly", () -> new SimpleParticleType(false));
    static final DeferredBlock<Block> RING_ORE = BLOCKS.registerSimpleBlock("ring_iron_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE));
    static final Supplier<Item> RAW_RING = ITEMS.registerSimpleItem("raw_ring_iron");
    static final Supplier<Item> RING_INGOT = ITEMS.registerSimpleItem("ring_iron_ingot");
    static final Supplier<Item> RING_RESIN = ITEMS.registerSimpleItem("ring_resin");
    static final DeferredBlock<Block> TRAIL_POST = BLOCKS.registerSimpleBlock("trail_post", BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA));
    static final DeferredBlock<Block> SPUR_POST = BLOCKS.registerSimpleBlock("spur_post", BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA));
    static final DeferredBlock<Block> GROVE_SILL = BLOCKS.registerSimpleBlock("grove_sill",
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).lightLevel(state -> 5));
    static final DeferredBlock<Block> ORE = BLOCKS.registerSimpleBlock("pyrion_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE));
    static final DeferredBlock<Block> RICH = BLOCKS.registerSimpleBlock("rich_pyrion_ore", BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE));
    static final DeferredBlock<Block> BASE = BLOCKS.registerSimpleBlock("kiln_base", BlockBehaviour.Properties.ofFullCopy(Blocks.BRICKS).noOcclusion());
    static final DeferredBlock<Block> CHIMNEY = BLOCKS.registerSimpleBlock("kiln_chimney", BlockBehaviour.Properties.ofFullCopy(Blocks.BRICKS).noOcclusion());
    static final DeferredBlock<KilnBlock> CORE = BLOCKS.register("kiln_core", KilnBlock::new);
    static final DeferredBlock<SteelFurnaceBlock> STEEL_FURNACE = BLOCKS.register("pyrion_blast_furnace",
            () -> new SteelFurnaceBlock(SteelFurnaceBlock.settings()));
    static final Supplier<BlockEntityType<SteelFurnace>> STEEL_FURNACE_BE = ENTITIES.register("steel_furnace",
            () -> BlockEntityType.Builder.of(SteelFurnace::new, STEEL_FURNACE.get()).build(null));
    static final DeferredBlock<PyrionPipeBlock> PIPE = BLOCKS.register("pyrion_pipe", PyrionPipeBlock::new);
    static final DeferredBlock<TankBlock> TANK = BLOCKS.register("pyrion_tank", TankBlock::new);
    static final DeferredBlock<OutletBlock> OUTLET = BLOCKS.register("kiln_outlet", OutletBlock::new);
    static final DeferredBlock<OutletBlock> HOOD = BLOCKS.register("kiln_hood", OutletBlock::new);
    static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final Supplier<net.minecraft.world.inventory.MenuType<SteelFurnaceMenu>> STEEL_FURNACE_MENU = MENUS.register("steel_furnace",
            () -> new net.minecraft.world.inventory.MenuType<>(SteelFurnaceMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<TankMenu>> TANK_MENU = MENUS.register("tank",
            () -> new net.minecraft.world.inventory.MenuType<>(TankMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<KilnMenu>> KILN_MENU = MENUS.register("kiln", () -> new net.minecraft.world.inventory.MenuType<>(KilnMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<BlockEntityType<Kiln>> KILN_BE = ENTITIES.register("kiln", () -> BlockEntityType.Builder.of(Kiln::new, CORE.get()).build(null));
    static final Supplier<BlockEntityType<Tank>> TANK_BE = ENTITIES.register("tank", () -> BlockEntityType.Builder.of(Tank::new, TANK.get()).build(null));

    static final Supplier<CreativeModeTab> WORKSHOP = TABS.register("workshop", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.pyrion.workshop"))
            .icon(() -> new ItemStack(TOTEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(TOTEM.get());
                output.accept(GROVE_SILL.get());
                output.accept(TRAIL_POST.get());
                output.accept(RING_RESIN.get());
                output.accept(RING_ORE.get());
                output.accept(RAW_RING.get());
                output.accept(RING_INGOT.get());
                output.accept(SPUR_POST.get());
                WoodlandFauna.eggs(output);
                output.accept(GUIDE.get());
                WorkshopTrees.REDHEART.display(output);
                WorkshopTrees.JADEVEIN.display(output);
                WorkshopTrees.BANNERFIG.display(output);
                WorkshopTrees.COPPERPINE.display(output);
                WorkshopTrees.HONEYPLUM.display(output);
                output.accept(WorkshopTrees.GRIP.get());
                output.accept(ORE.get());
                output.accept(RICH.get());
                output.accept(RAW.get());
                output.accept(CRYSTAL.get());

                output.accept(CORE.get());
                output.accept(STEEL_FURNACE.get());
                SteelGear.addToTab(output);


                output.accept(TANK.get());
                output.accept(PIPE.get());
                output.accept(BUCKET.get());
            }).build());

    static {
        WorkshopTrees.REDHEART.registerItems();
        WorkshopTrees.JADEVEIN.registerItems();
        WorkshopTrees.BANNERFIG.registerItems();
        WorkshopTrees.COPPERPINE.registerItems();
        WorkshopTrees.HONEYPLUM.registerItems();
        ITEMS.register("grove_sill", () -> new BlockItem(GROVE_SILL.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
                super.appendHoverText(stack, context, lines, flag);
                lines.add(Component.translatable("tooltip.pyrion.grove_sill"));
                lines.add(Component.translatable("pyrion.gate.frame"));
            }
        });
        ITEMS.registerSimpleBlockItem(TRAIL_POST);
        ITEMS.registerSimpleBlockItem(SPUR_POST);
        ITEMS.registerSimpleBlockItem(RING_ORE);
        ITEMS.registerSimpleBlockItem(ORE);
        ITEMS.registerSimpleBlockItem(RICH);
        ITEMS.registerSimpleBlockItem(CORE);
        ITEMS.registerSimpleBlockItem(STEEL_FURNACE);
        ITEMS.registerSimpleBlockItem(TANK);
        ITEMS.registerSimpleBlockItem(PIPE);
    }

    public Pyrion(IEventBus bus) {
        WoodlandFauna.register(bus);
        WoodlandBiomes.register(bus);
        GroveFeature.TYPES.register(bus);
        RootPit.register(bus);
        Boatyard.register(bus);
        RainCache.register(bus);
        BLOCKS.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        SteelGear.register(bus);
        ITEMS.register(bus);
        FLUIDS.register(bus);
        TYPES.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::capabilities);
        TABS.register(bus);
        MENUS.register(bus);
        NeoForge.EVENT_BUS.addListener(this::giveStarterItems);
        NeoForge.EVENT_BUS.addListener(GroveArrival::tick);
        NeoForge.EVENT_BUS.addListener(GroveArrival::stop);
        NeoForge.EVENT_BUS.addListener(TankBlock::useContainerOnTank);
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    private static BaseFlowingFluid.Properties fluidProperties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).block(LIQUID).bucket(BUCKET);
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, entity, side) -> new PyrionPipe(level, pos, side), PIPE.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            int cell = state.getValue(SteelFurnaceBlock.CELL);
            var front = state.getValue(SteelFurnaceBlock.FACING);
            if (cell == SteelFurnaceBlock.LEGACY) return side != front && entity instanceof SteelFurnace furnace ? furnace.inlet() : null;
            if (cell != SteelFurnaceBlock.PORT || side != null && side != front.getClockWise()) return null;
            var root = SteelFurnaceBlock.controller(pos, state);
            return level.isLoaded(root) && level.getBlockEntity(root) instanceof SteelFurnace furnace ? furnace.inlet() : null;
        }, STEEL_FURNACE.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK_BE.get(), (tank, side) -> tank.port());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, KILN_BE.get(),
                (kiln, side) -> kiln.hasOutputFace(kiln.getBlockPos(), side) ? kiln.output : null);
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, entity, side) -> {
            if (level.getBlockEntity(pos.relative(KilnBlock.partnerDirection(state).getOpposite())) instanceof Kiln kiln && kiln.hasOutputFace(pos, side)) return kiln.output;
            return null;
        }, OUTLET.get(), HOOD.get());
    }

    private void giveStarterItems(PlayerEvent.PlayerLoggedInEvent event) {
        var player = event.getEntity();
        var persistent = player.getPersistentData();
        var data = persistent.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (!data.getBoolean("pyrion_received_totem")) {
            var totem = new ItemStack(TOTEM.get());
            if (!player.addItem(totem)) player.drop(totem, false);
            data.putBoolean("pyrion_received_totem", true);
        }
        if (!data.getBoolean("pyrion_received_guide")) {
            var guide = new ItemStack(GUIDE.get());
            if (!player.addItem(guide)) player.drop(guide, false);
            data.putBoolean("pyrion_received_guide", true);
        }
        persistent.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, data);
    }
}
