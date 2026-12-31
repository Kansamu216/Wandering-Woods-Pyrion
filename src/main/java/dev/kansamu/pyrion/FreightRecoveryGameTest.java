package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FreightRecoveryGameTest {
    private static BlockPos column(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos.below(), Blocks.HOPPER.defaultBlockState());
        level.setBlockAndUpdate(pos.above(2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.BREATH_GARDEN.get().defaultBlockState().setValue(GardenLift.LIFT, true));
        return pos;
    }

    @GameTest(template = "kiln_test")
    public static void intakeAtArenaCeiling(GameTestHelper test) {
        var branch = CrownStone.SITE.above(12);
        test.assertTrue(!ArenaBoundary.contains(branch) && ArenaBoundary.contains(branch.below()),
                "Expected only the hopper inside the arena");
        test.assertTrue(GardenLift.intakeInArena(GroveTravel.WOODS, branch)
                && !GardenLift.intakeInArena(GroveTravel.WOODS, branch.above())
                && !GardenLift.intakeInArena(Level.OVERWORLD, branch), "Wrong lift intake boundary");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guestsShareInstalledLift(GameTestHelper test) {
        var level = test.getLevel();
        var pos = column(test);
        var sender = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FreightSender"));
        var receiver = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FreightReceiver"));
        sender.setPos(pos.east().getBottomCenter());
        receiver.setPos(pos.above().east().getBottomCenter());
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(2));
        sender.getInventory().setItem(9, new ItemStack(Items.COD, 11));
        var input = hopper.createMenu(1, sender.getInventory(), sender);
        input.quickMoveStack(sender, hopper.getContainerSize());
        input.removed(sender);
        level.scheduleTick(pos, Pyrion.BREATH_GARDEN.get(), GardenLift.PERIOD);
        test.runAfterDelay(GardenLift.PERIOD + 2, () -> {
            var output = barrel.createMenu(2, receiver.getInventory(), receiver);
            output.quickMoveStack(receiver, 0);
            output.removed(receiver);
            test.assertTrue(sender.getInventory().countItem(Items.COD) == 0 && hopper.countItem(Items.COD) == 3
                    && barrel.isEmpty() && receiver.getInventory().countItem(Items.COD) == 8, "Shared cargo mismatch");
            test.assertFalse(FiveVictories.complete(sender) || FiveVictories.complete(receiver),
                    "Freight access granted construction rights");
            test.succeed();
        });
    }

    private static void reload(ServerLevel level, BlockPos pos) {
        var saved = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
    }

    @GameTest(template = "kiln_test")
    public static void filteredLiftResumesAfterReload(GameTestHelper test) {
        var level = test.getLevel();
        var pos = column(test);
        var out = pos.above(2);
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        hopper.setItem(0, new ItemStack(Items.COD, 16));
        hopper.setItem(1, new ItemStack(Items.KELP, 16));
        var east = new ItemFrame(level, out.east(), Direction.EAST);
        var south = new ItemFrame(level, out.south(), Direction.SOUTH);
        east.setItem(new ItemStack(Items.COD));
        south.setItem(new ItemStack(Items.KELP));
        test.assertTrue(level.addFreshEntity(east) && level.addFreshEntity(south), "Missing freight samples");
        GardenLift.pulse(level, pos);
        test.assertTrue(hopper.countItem(Items.COD) == 8 && hopper.countItem(Items.KELP) == 16,
                "Unexpected first sample without a saved cursor");
        reload(level, pos.below());
        reload(level, out);
        GardenLift.pulse(level, pos);
        var restored = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(out);
        test.assertTrue(restored.countItem(Items.COD) == 8 && restored.countItem(Items.KELP) == 8
                && barrel.countItem(Items.COD) == 8 && barrel.countItem(Items.KELP) == 8,
                "Reload lost cargo or restarted sample rotation");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void freightLeavesSealedEndsUntouched(GameTestHelper test) {
        var level = test.getLevel();
        var pos = column(test);
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(2));
        var loot = BuiltInLootTables.SIMPLE_DUNGEON;
        hopper.setLootTable(loot, 41L);
        GardenLift.pulse(level, pos);
        test.assertTrue(loot.equals(hopper.getLootTable()) && barrel.isEmpty(), "Opened sealed intake");
        hopper.setLootTable(null);
        hopper.setItem(0, new ItemStack(Items.COD, 12));
        barrel.setLootTable(loot, 42L);
        GardenLift.pulse(level, pos);
        test.assertTrue(loot.equals(barrel.getLootTable()) && hopper.countItem(Items.COD) == 12, "Opened sealed outlet");
        barrel.setLootTable(null);
        GardenLift.pulse(level, pos);
        test.assertTrue(hopper.countItem(Items.COD) == 4 && barrel.countItem(Items.COD) == 8, "Did not resume");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void recoveredBranchNeedsPersonalRefit(GameTestHelper test) {
        var level = test.getLevel();
        var pos = column(test);
        var garden = Pyrion.BREATH_GARDEN.get();
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(2));
        hopper.setItem(0, new ItemStack(Items.COD, 12));
        GardenLift.pulse(level, pos);
        level.scheduleTick(pos, garden, GardenLift.PERIOD);
        test.assertTrue(level.destroyBlock(pos, true), "Lift did not break");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos));
        var branch = ItemStack.EMPTY;
        var plate = ItemStack.EMPTY;
        for (var drop : drops) {
            if (drop.getItem().is(garden.asItem())) branch = drop.getItem().copy();
            if (drop.getItem().is(Infusion.DRIFT.plate.get())) plate = drop.getItem().copy();
            drop.discard();
        }
        test.assertTrue(drops.size() == 2 && branch.getCount() == 1 && plate.getCount() == 1,
                "Expected exactly one branch and one plate");
        var guest = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FreightGuest"));
        guest.setPos(pos.east().getBottomCenter());
        var hand = InteractionHand.MAIN_HAND;
        guest.setItemInHand(hand, branch);
        var place = new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false);
        test.assertTrue(branch.useOn(new BlockPlaceContext(level, guest, hand, branch, place)).consumesAction(),
                "Could not replant recovered branch");
        var state = level.getBlockState(pos);
        test.assertTrue(state.is(garden) && !state.getValue(GardenLift.LIFT), "Replanted branch kept its lift");
        guest.setItemInHand(hand, plate);
        var hit = new BlockHitResult(pos.getCenter(), Direction.EAST, pos, false);
        test.assertTrue(state.useItemOn(plate, level, guest, hand, hit) == ItemInteractionResult.FAIL
                && plate.getCount() == 1 && level.getBlockState(pos) == state, "Guest inherited the installation");
        test.runAfterDelay(GardenLift.PERIOD + 2, () -> {
            test.assertTrue(hopper.countItem(Items.COD) == 4 && barrel.countItem(Items.COD) == 8,
                    "Pending tick moved cargo after dismantling");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void legacyGardenHasNoLift(GameTestHelper test) {
        var garden = Pyrion.BREATH_GARDEN.get();
        var old = NbtUtils.writeBlockState(garden.defaultBlockState());
        old.getCompound("Properties").remove(GardenLift.LIFT.getName());
        var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), old);
        test.assertTrue(state.is(garden) && !state.getValue(GardenLift.LIFT), "Legacy branch gained a lift");
        test.succeed();
    }
}
