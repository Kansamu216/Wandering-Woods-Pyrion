package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FiveVictoriesGameTest {
    // NeoForge's default fake player returns a fresh empty progress on every read.
    private static final class Hunter extends FakePlayer {
        private final PlayerAdvancements records;

        Hunter(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "FiveTest"));
            var server = level.getServer();
            records = new FakePlayerAdvancements(server.getFixerUpper(), server.getPlayerList(),
                    server.getAdvancements(), Path.of("_fake.json"), this) {
                private final HashMap<AdvancementHolder, AdvancementProgress> entries = new HashMap<>();

                @Override public AdvancementProgress getOrStartProgress(AdvancementHolder holder) {
                    return entries.computeIfAbsent(holder, key -> {
                        var progress = new AdvancementProgress();
                        progress.update(key.value().requirements());
                        return progress;
                    });
                }
            };
        }

        @Override public PlayerAdvancements getAdvancements() {
            return records == null ? super.getAdvancements() : records;
        }

        void win(GameTestHelper test, String boss) {
            var holder = serverLevel().getServer().getAdvancements().get(Pyrion.id("highwood/" + boss));
            test.assertTrue(holder != null && records.getOrStartProgress(holder).grantProgress("killed_" + boss),
                    "Missing forest criterion for " + boss);
        }
    }

    @GameTest(template = "kiln_test")
    public static void commissionAndShareLift(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var hunter = new Hunter(level);
        var plates = new ItemStack(Infusion.DRIFT.plate.get(), 2);
        level.setBlockAndUpdate(pos.below(), Blocks.HOPPER.defaultBlockState());
        level.setBlockAndUpdate(pos.above(2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.BREATH_GARDEN.get().defaultBlockState());
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(2));
        test.assertTrue(GardenLift.fit(hunter, pos, plates) == ItemInteractionResult.FAIL, "Unearned lift");
        hunter.win(test, "stag");
        hunter.win(test, "golem");
        for (var site : LossaTrials.SITES) FieldJournal.remember(hunter, LossaSeals.mark(site));
        test.assertTrue(GardenLift.fit(hunter, pos, plates) == ItemInteractionResult.SUCCESS
                        && GardenLift.fit(hunter, pos, plates) == ItemInteractionResult.FAIL && plates.getCount() == 1,
                "Lift must charge once");
        hopper.setItem(0, new ItemStack(Items.APPLE, 12));
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) barrel.setItem(slot, new ItemStack(Items.STONE, 64));
        GardenLift.pulse(level, pos);
        test.assertTrue(hopper.countItem(Items.APPLE) == 12, "Full barrel lost input");
        barrel.setItem(0, new ItemStack(Items.APPLE, 63));
        GardenLift.pulse(level, pos);
        test.assertTrue(hopper.countItem(Items.APPLE) == 11 && barrel.countItem(Items.APPLE) == 64, "Partial transfer");
        barrel.clearContent();
        level.setBlockAndUpdate(pos.above(), Blocks.GLASS.defaultBlockState());
        GardenLift.pulse(level, pos);
        test.assertTrue(barrel.isEmpty(), "Crossed a solid obstruction");
        level.setBlockAndUpdate(pos.above(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(pos.below().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        GardenLift.pulse(level, pos);
        test.assertTrue(barrel.isEmpty(), "Pulled from a locked hopper");
        level.removeBlock(pos.below().east(), false);
        test.runAfterDelay(30, () -> {
            test.assertTrue(barrel.countItem(Items.APPLE) == 8 && hopper.countItem(Items.APPLE) == 3,
                    "Unattended scheduled transfer after unlock");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void personalVictoriesStaySeparate(GameTestHelper test) {
        var first = new Hunter(test.getLevel());
        var second = new Hunter(test.getLevel());
        var empty = first.getPersistentData().copy();
        test.assertFalse(FiveVictories.complete(first), "Fresh player qualified");
        test.assertTrue(empty.equals(first.getPersistentData()), "Query created a journal");
        for (var site : LossaTrials.SITES) {
            FieldJournal.remember(first, LossaSeals.mark(site));
            FieldJournal.remember(second, LossaSeals.mark(site));
        }
        first.win(test, "stag");
        second.win(test, "golem");
        test.assertFalse(FiveVictories.complete(first) || FiveVictories.complete(second), "Shared forest wins");
        first.win(test, "golem");
        var before = first.getPersistentData().copy();
        test.assertTrue(FiveVictories.complete(first) && FiveVictories.complete(first), "Missing repeat eligibility");
        test.assertTrue(before.equals(first.getPersistentData()), "Query rewrote personal marks");
        test.assertFalse(FiveVictories.complete(second), "Another player inherited eligibility");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void legacySealsRequireIndividualCredit(GameTestHelper test) {
        var hunter = new Hunter(test.getLevel());
        hunter.win(test, "golem");
        hunter.win(test, "stag");
        FieldJournal.remember(hunter, "lossa");
        for (var site : LossaTrials.SITES) {
            FieldJournal.receive(hunter, LossaSeals.relic(site).getDefaultInstance());
        }
        test.assertFalse(FiveVictories.complete(hunter), "Transferred relics counted as victories");
        var marks = hunter.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound("pyrion:field_journal").getCompound("milestones");
        var keys = java.util.List.of("seal_duet", "seal_guard", "seal_eel");
        for (var key : keys) marks.putBoolean(key, true);
        for (var key : keys) {
            marks.remove(key);
            test.assertFalse(FiveVictories.complete(hunter), "Accepted absent " + key);
            marks.putBoolean(key, false);
            test.assertFalse(FiveVictories.complete(hunter), "Accepted false " + key);
            marks.putBoolean(key, true);
        }
        test.assertTrue(FiveVictories.complete(hunter), "Existing personal seals were ignored");
        test.succeed();
    }
}
