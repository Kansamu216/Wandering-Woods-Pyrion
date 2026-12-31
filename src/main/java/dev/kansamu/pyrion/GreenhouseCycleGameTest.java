package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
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
public final class GreenhouseCycleGameTest {
    @GameTest(template = "tree_test", timeoutTicks = 440)
    public static void icehouseCollectsHeatedOrchidBeforeControl(GameTestHelper test) {
        var level = test.getLevel();
        var center = new BlockPos(5, 3, 5);
        var core = test.absolutePos(center);
        var heated = core.east();
        var control = core.west();
        var mouth = heated.east();
        level.setBlockAndUpdate(core.below(), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(core, Pyrion.RESIN_ICE.get().defaultBlockState());
        level.setBlockAndUpdate(core.above(), Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        var barrel = (BarrelBlockEntity) level.getBlockEntity(core.below());
        level.setBlockAndUpdate(mouth.below(), HorizonMaterials.STEAM_VENT.get().defaultBlockState());
        level.setBlockAndUpdate(mouth, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(mouth.above(), Alchemy.GLASS.get().defaultBlockState());
        level.setBlockAndUpdate(heated.above(), Alchemy.GLASS.get().defaultBlockState());
        level.setBlockAndUpdate(control.above(), Blocks.AIR.defaultBlockState());

        var flower = RegionalCraft.ORCHID.get();
        var gem = RegionalCraft.Gem.ICE;
        var bud = flower.defaultBlockState().setValue(CrystalOrchid.SAMPLE, gem.ordinal() + 1);
        var bloom = bud.setValue(CrystalOrchid.OPEN, true);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (var pos : new BlockPos[]{heated, control}) {
            level.setBlockAndUpdate(pos.below(), Blocks.SNOW_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos, flower.defaultBlockState());
            var vial = new ItemStack(gem.sample.vial.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, vial);
            flower.useItemOn(vial, level.getBlockState(pos), level, pos, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
            test.assertTrue(player.getMainHandItem().is(Pyrion.VIAL.get()) && level.getBlockState(pos) == bud,
                    "Orchid did not accept the sample and return the vial at " + pos);
        }

        test.runAfterDelay(199, () -> test.assertTrue(level.getBlockState(heated) == bud
                && level.getBlockState(control) == bud && barrel.isEmpty(), "Bloom or harvest before tick 200"));
        test.runAfterDelay(200, () -> {
            test.assertTrue(level.getBlockState(heated) == bloom && level.getBlockState(control) == bud
                    && barrel.isEmpty(), "Only the heated orchid should be open at tick 200");
            test.pressButton(center.above());
            test.assertTrue(barrel.countItem(gem.item.get()) == 1 && level.getBlockState(heated) == flower.defaultBlockState()
                    && level.getBlockState(control) == bud, "First press did not collect just the heated orchid");
        });
        test.runAfterDelay(399, () -> test.assertTrue(level.getBlockState(control) == bud
                && barrel.countItem(gem.item.get()) == 1, "Control bloomed early or first harvest duplicated"));
        test.runAfterDelay(400, () -> {
            test.assertTrue(level.getBlockState(control) == bloom && level.getBlockState(heated) == flower.defaultBlockState()
                    && barrel.countItem(gem.item.get()) == 1, "Control did not reach normal bloom at tick 400");
            test.pressButton(center.above());
            test.assertTrue(level.getBlockState(control) == flower.defaultBlockState()
                    && barrel.countItem(gem.item.get()) == 2, "Expected exactly two gems from two samples");
            test.succeed();
        });
    }
}
