package dev.kansamu.pyrion.forge.research;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionResearchProductionGameTests {
    private static final String BATCH = "pyrion_research_production";

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalDropsReachResearchTable(GameTestHelper test) {
        var table = placeTable(test);
        record Source(String study, Block block, Item sample) {}
        for (var source : List.of(
                new Source("rime", RESIN_ICE.get(), FROST_RESIN.get()),
                new Source("tide", PEARL_REEF.get(), TIDE_PEARL.get()),
                new Source("cinder", SULFUR_CRUST.get(), SULFUR_CRYSTAL.get()))) {
            var player = test.makeMockPlayer();
            var drops = Block.getDrops(source.block().defaultBlockState(), test.getLevel(), table, null,
                    player, new ItemStack(Items.IRON_PICKAXE));
            test.assertTrue(drops.size() == 1 && drops.get(0).is(source.sample()), "Wrong drop for " + source.study());
            player.getInventory().setItem(0, new ItemStack(CRUCIBLE.get()));
            player.getInventory().setItem(1, drops.get(0));
            test.assertTrue(ResearchTableRuntime.beginResearch(player, table), "Rejected " + source.study());
            finish(test, player);
            test.assertTrue(ResearchTableRuntime.isCompleted(player, new ResourceLocation(PyrionIds.MOD_ID,
                    "research/study_" + source.study())), "Missing study for " + source.study());
            test.assertTrue(!ResearchTableRuntime.beginResearch(player, table), "Repeated completed observation");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void transferAllFivePlatesTwiceAndReturnBottles(GameTestHelper test) {
        var table = placeTable(test);
        record Transfer(String key, Item vial, Item plate) {}
        for (var route : List.of(
                new Transfer("tide", PyrionForgeEquipmentRegistries.TIDE_VIAL,
                        PyrionForgeContentCoverageRegistries.TIDE_PLATE.get()),
                new Transfer("cinder", PyrionForgeContentCoverageRegistries.CINDER_VIAL.get(),
                        PyrionForgeContentCoverageRegistries.CINDER_PLATE.get()),
                new Transfer("drift", PyrionForgeContentCoverageRegistries.DRIFT_VIAL.get(),
                        PyrionForgeContentCoverageRegistries.DRIFT_PLATE.get()),
                new Transfer("echo", PyrionForgeContentCoverageRegistries.ECHO_VIAL.get(),
                        PyrionForgeContentCoverageRegistries.ECHO_PLATE.get()),
                new Transfer("rime", PyrionForgeContentCoverageRegistries.RIME_VIAL.get(),
                        PyrionForgeContentCoverageRegistries.RIME_PLATE.get()))) {
            var player = test.makeMockPlayer();
            var inv = player.getInventory();
            inv.setItem(0, new ItemStack(PYRION_STEEL_PLATE.get()));
            inv.selected = 3;
            inv.setItem(3, new ItemStack(PYRION_STEEL_PLATE.get(), 2));
            inv.setItem(4, new ItemStack(CRUCIBLE.get()));
            inv.setItem(5, new ItemStack(route.vial(), 2));
            for (int run = 1; run <= 2; run++) {
                test.assertTrue(ResearchTableRuntime.beginResearch(player, table), route.key() + " blocked " + run);
                test.assertTrue(inv.getItem(3).getCount() == 3 - run && inv.countItem(route.vial()) == 3 - run,
                        "Debited before completion");
                finish(test, player);
                test.assertTrue(ResearchTableRuntime.isCompleted(player, new ResourceLocation(PyrionIds.MOD_ID,
                        "research/transfer_" + route.key())), "Lost discovery for " + route.key());
                test.assertTrue(inv.getItem(0).is(PYRION_STEEL_PLATE.get())
                        && inv.countItem(PYRION_STEEL_PLATE.get()) == 3 - run && inv.countItem(route.plate()) == run
                        && inv.countItem(CRUCIBLE.get()) == 1 && inv.countItem(route.vial()) == 2 - run
                        && inv.countItem(SEALED_VIAL.get()) == run, "Wrong settlement for " + route.key() + " #" + run);
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void missingSampleOrRecipeDoesNotLockOrPay(GameTestHelper test) {
        var table = placeTable(test);
        var player = test.makeMockPlayer();
        var inv = player.getInventory();
        inv.setItem(0, new ItemStack(PYRION_STEEL_PLATE.get()));
        inv.setItem(1, new ItemStack(CRUCIBLE.get()));
        inv.setItem(2, new ItemStack(PyrionForgeEquipmentRegistries.TIDE_VIAL));
        test.assertTrue(ResearchTableRuntime.beginResearch(player, table), "Transfer failed to start");
        var sample = inv.removeItem(2, 1);
        int duration = ResearchTableRuntime.activeDuration(player);
        for (int tick = 0; tick < duration; tick++) ResearchTableRuntime.tickResearch(player);
        test.assertTrue(!ResearchTableRuntime.hasActiveResearch(player) && !sample.isEmpty()
                && inv.countItem(PYRION_STEEL_PLATE.get()) == 1 && inv.countItem(SEALED_VIAL.get()) == 0
                && inv.countItem(PyrionForgeContentCoverageRegistries.TIDE_PLATE.get()) == 0, "Paid without sample");
        inv.setItem(2, sample);
        test.assertTrue(ResearchTableRuntime.beginResearch(player, table), "Could not retry");
        player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(ResearchTableRuntime.ROOT_TAG)
                .putString(ResearchTableRuntime.RECIPE_TAG, "pyrion:research/removed");
        test.assertTrue(!ResearchTableRuntime.tickResearch(player) && !ResearchTableRuntime.hasActiveResearch(player)
                && inv.countItem(PyrionForgeEquipmentRegistries.TIDE_VIAL) == 1, "Stale session or lost sample");
        test.assertTrue(ResearchTableRuntime.beginResearch(player, table), "Stale recipe blocked next transfer");
        finish(test, player);
        test.assertTrue(inv.countItem(PyrionForgeContentCoverageRegistries.TIDE_PLATE.get()) == 1,
                "Transfer did not recover");
        test.succeed();
    }

    private static BlockPos placeTable(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(0, 1, 0));
        test.getLevel().setBlockAndUpdate(pos, PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get().defaultBlockState());
        return pos;
    }

    private static void finish(GameTestHelper test, Player player) {
        int duration = ResearchTableRuntime.activeDuration(player);
        for (int i = 0; i < duration; i++) test.assertTrue(ResearchTableRuntime.tickResearch(player), "Stopped early");
        test.assertTrue(!ResearchTableRuntime.hasActiveResearch(player), "Still active after final beat");
    }
}
