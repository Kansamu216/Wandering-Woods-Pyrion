package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Forge 1.20.1 registration for the Pyrion workshop fluid. */
public final class PyrionForgeFluidRegistries {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, PyrionIds.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, PyrionIds.MOD_ID);

    public static final RegistryObject<FluidType> PYRION_TYPE = FLUID_TYPES.register(
            "pyrion",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("block.pyrion.pyrion")
                    .density(1100)
                    .viscosity(1200)
                    .temperature(330)
                    .canSwim(true)
                    .supportsBoating(false)));

    public static final RegistryObject<net.minecraft.world.level.material.Fluid> PYRION =
            FLUIDS.register("pyrion", () -> new ForgeFlowingFluid.Source(properties()));
    public static final RegistryObject<net.minecraft.world.level.material.Fluid> FLOWING_PYRION =
            FLUIDS.register("flowing_pyrion", () -> new ForgeFlowingFluid.Flowing(properties()));

    public static final RegistryObject<Block> PYRION_BLOCK = PyrionForgeRegistries.BLOCKS.register(
            "pyrion_fluid",
            () -> new LiquidBlock(
                    () -> (FlowingFluid) PYRION.get(),
                    BlockBehaviour.Properties.copy(Blocks.WATER)
                            .mapColor(MapColor.COLOR_CYAN)
                            .noLootTable()));

    public static final RegistryObject<Item> PYRION_BUCKET = PyrionForgeRegistries.ITEMS.register(
            "pyrion_bucket",
            () -> new BucketItem(PYRION, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(PYRION_TYPE, PYRION, FLOWING_PYRION)
                    .bucket(PYRION_BUCKET)
                    .block(() -> (LiquidBlock) PYRION_BLOCK.get())
                    .slopeFindDistance(3)
                    .levelDecreasePerBlock(2)
                    .tickRate(5);
    }

    private PyrionForgeFluidRegistries() {
    }
}
