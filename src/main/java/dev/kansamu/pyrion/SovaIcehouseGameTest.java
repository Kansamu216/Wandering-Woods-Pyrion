package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaIcehouseGameTest {
    private static final BlockPos CORE = new BlockPos(2, 2, 2);

    private static BarrelBlockEntity build(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(CORE);
        level.setBlockAndUpdate(core.below(), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(core, Pyrion.RESIN_ICE.get().defaultBlockState());
        level.setBlockAndUpdate(core.above(), Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        return (BarrelBlockEntity) level.getBlockEntity(core.below());
    }

    private static void plant(GameTestHelper test, BlockPos pos, RegionalCraft.Gem gem, boolean mature) {
        var level = test.getLevel();
        var flower = RegionalCraft.ORCHID.get();
        level.setBlockAndUpdate(pos.below(), Blocks.SNOW_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, flower.defaultBlockState());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var vial = new ItemStack(gem.sample.vial.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, vial);
        flower.useItemOn(vial, level.getBlockState(pos), level, pos, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        test.assertTrue(player.getMainHandItem().is(Pyrion.VIAL.get()), "Sample was not consumed");
        if (mature) flower.tick(level.getBlockState(pos), level, pos, level.random);
    }

    @GameTest(template = "kiln_test")
    public static void sovaBatchHarvest(GameTestHelper test) {
        var barrel = build(test);
        var level = test.getLevel();
        var core = test.absolutePos(CORE);
        var ice = RegionalCraft.Gem.ICE;
        var jade = RegionalCraft.Gem.JADE;
        plant(test, core.north(), ice, true);
        plant(test, core.south(), jade, true);
        plant(test, core.east(), ice, false);
        plant(test, core.west(), ice, true);
        var bud = level.getBlockState(core.east());
        var bloom = level.getBlockState(core.west());
        test.assertTrue(barrel.isEmpty() && bloom.getValue(CrystalOrchid.OPEN), "Early harvest");
        test.pressButton(CORE.above());
        var flower = RegionalCraft.ORCHID.get();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        flower.useWithoutItem(bloom, level, core.west(), player,
                new BlockHitResult(core.west().getCenter(), Direction.UP, core.west(), false));
        level.updateNeighborsAt(core, Blocks.STONE_BUTTON);
        test.assertTrue(barrel.countItem(ice.item.get()) == 2 && barrel.countItem(jade.item.get()) == 1
                && player.getInventory().countItem(ice.item.get()) == 0, "Duplicate or missing gem");
        test.assertTrue(level.getBlockState(core.east()) == bud && !bud.getValue(CrystalOrchid.OPEN)
                && level.getBlockState(core.north()) == flower.defaultBlockState()
                && level.getBlockState(core.south()) == flower.defaultBlockState()
                && level.getBlockState(core.west()) == flower.defaultBlockState(), "Wrong flowers reset");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void sovaFullBarrelRetry(GameTestHelper test) {
        var barrel = build(test);
        var level = test.getLevel();
        var pos = test.absolutePos(CORE).west();
        var gem = RegionalCraft.Gem.ICE;
        plant(test, pos, gem, true);
        var bloom = level.getBlockState(pos);
        for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
        test.pressButton(CORE.above());
        test.assertTrue(level.getBlockState(pos) == bloom && barrel.countItem(gem.item.get()) == 0,
                "Full barrel consumed bloom");
        barrel.setItem(0, new ItemStack(gem.item.get(), 63));
        test.runAfterDelay(25, () -> {
            test.assertTrue(level.getBlockState(pos) == bloom, "Button release consumed bloom");
            test.pressButton(CORE.above());
            test.assertTrue(barrel.getItem(0).getCount() == 64 && barrel.countItem(gem.item.get()) == 64
                    && level.getBlockState(pos) == RegionalCraft.ORCHID.get().defaultBlockState(), "Retry failed");
            test.succeed();
        });
    }
}
