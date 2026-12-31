package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HandCrankGameTest {
    private static FakePlayer operator(GameTestHelper test, BlockPos pos, String name) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
        player.setPos(pos.north(2).getBottomCenter());
        return player;
    }

    private static void click(GameTestHelper test, FakePlayer player, BlockPos pos, boolean reverse) {
        player.setShiftKeyDown(reverse);
        var hit = new BlockHitResult(pos.getCenter().add(0, 0, -7.0 / 16), Direction.NORTH, pos, false);
        var result = player.gameMode.useItemOn(player, test.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        if (result == InteractionResult.PASS && !player.getOffhandItem().isEmpty()) {
            player.gameMode.useItemOn(player, test.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
        }
        test.assertTrue(result.consumesAction(), "Main hand passed the click to the offhand");
    }

    @GameTest(template = "kiln_test")
    public static void crankKeepsOffhandLight(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.CRANK.get().defaultBlockState());
        level.setBlockAndUpdate(pos.north().above(), Blocks.STONE.defaultBlockState());
        var crank = (DriveUnit) level.getBlockEntity(pos);
        var player = operator(test, pos, "CrankLight");
        var fruit = new ItemStack(WorkshopTrees.TASSEL.get(), 2);
        player.setItemInHand(InteractionHand.OFF_HAND, fruit);
        for (var stack : new ItemStack[]{ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COAL),
                new ItemStack(Pyrion.CRYSTAL.get()), new ItemStack(SteelGear.INGOT.get())}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            int count = stack.getCount();
            click(test, player, pos, false);
            test.assertTrue(crank.crankDirection() == 1, "Forward crank failed with " + stack);
            click(test, player, pos, true);
            test.assertTrue(crank.crankDirection() == -1 && level.isEmptyBlock(pos.north())
                    && fruit.getCount() == 2 && stack.getCount() == count, "Reverse used a held item with " + stack);
        }
        // The same hit really can hang a fruit when the player puts it in the main hand.
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, fruit);
        click(test, player, pos, true);
        test.assertTrue(level.getBlockState(pos.north()).is(WorkshopTrees.TASSEL.get()) && fruit.getCount() == 1,
                "Intentional placement on the crank face was blocked");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crankHandoffAndRelease(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.CRANK.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Pyrion.SHAFT.get().defaultBlockState());
        var crank = (DriveUnit) level.getBlockEntity(pos);
        var shaft = (DriveUnit) level.getBlockEntity(pos.east());
        var first = operator(test, pos, "CrankFirst");
        var second = operator(test, pos, "CrankSecond");
        second.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
        click(test, first, pos, false);
        test.runAfterDelay(4, () -> {
            DriveRotor.update(level, pos.east(), shaft);
            var motion = shaft.rotation().motion;
            long now = level.getGameTime();
            click(test, second, pos, true);
            var line = MechanicalDrive.scan(level, pos);
            test.assertTrue(line.supply() == 4 && line.rpm() == -32 && shaft.rotation().motion.targetRpm() == -32
                    && shaft.rotation().motion.degrees() == motion.angle(now, 0), "Reversal after a scan lost direction or phase");
            click(test, first, pos, false);
            test.assertTrue(crank.crankDirection() == 1 && shaft.rotation().motion.targetRpm() == 32,
                    "Same-tick handoff left a stale shaft direction");
        });
        test.runAfterDelay(8, () -> click(test, first, pos, false));
        test.runAfterDelay(17, () -> test.assertTrue(crank.crankDirection() == 1, "Held crank stopped early"));
        test.runAfterDelay(18, () -> {
            test.assertTrue(MechanicalDrive.scan(level, pos).supply() == 0, "Repeated turns banked power");
            test.assertTrue(Math.abs(first.getFoodData().getExhaustionLevel() - .96f) < .0001f
                    && second.getFoodData().getExhaustionLevel() == .32f, "Exhaustion was not charged per operator");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void crankReloadDropsTransientPower(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.CRANK.get().defaultBlockState());
        var crank = (DriveUnit) level.getBlockEntity(pos);
        var player = operator(test, pos, "CrankReload");
        click(test, player, pos, true);
        var registry = level.registryAccess();
        var saved = crank.saveWithoutMetadata(registry);
        var restored = new DriveUnit(pos, crank.getBlockState());
        restored.setLevel(level);
        restored.loadWithComponents(saved, registry);
        crank.loadWithComponents(saved, registry);
        test.assertTrue(restored.crankDirection() == 0 && crank.crankDirection() == 0 && MechanicalDrive.scan(level, pos).supply() == 0,
                "Reload retained an unsaved turn");
        click(test, player, pos, false);
        test.assertTrue(crank.rotation().motion.targetRpm() == 32, "First click after reload did not synchronize");
        test.succeed();
    }
}
