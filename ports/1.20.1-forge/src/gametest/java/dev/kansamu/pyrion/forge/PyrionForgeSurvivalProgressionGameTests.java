package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.reward.BossRewardBridge;
import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** End-to-end persistence checks for the Forge survival route ledger. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeSurvivalProgressionGameTests {
    private PyrionForgeSurvivalProgressionGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_survival_progression")
    public static void emptyStartToWorkshopReturnPersistsTheRoute(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        test.assertTrue(player.getInventory().isEmpty(), "mock player did not start with an empty inventory");

        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        test.assertTrue(SurvivalProgressionRuntime.hasStarted(player), "login did not mark the route as started");
        test.assertTrue(SurvivalProgressionRuntime.hasGuideReceived(player), "starter guide was not recorded");
        test.assertTrue(player.getInventory().countItem(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get()) == 1,
                "login did not provide exactly one workshop guide");

        PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get().use(
                test.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        test.assertTrue(SurvivalProgressionRuntime.hasGuideOpened(player), "using the guide was not persisted");

        SurvivalProgressionRuntime.markResearchStarted(player);
        SurvivalProgressionRuntime.markResearchCompleted(player);
        SurvivalProgressionRuntime.markRegionEntered(player, "woodland");
        BossRewardBridge.grantOnce(player, "crown_stag_clear",
                new ItemStack(Items.IRON_NUGGET));
        SurvivalProgressionRuntime.markWorkshopReturned(player);

        test.assertTrue(SurvivalProgressionRuntime.phase(player) == 6,
                "route phase did not reach the workshop return stage");
        test.assertTrue(SurvivalProgressionRuntime.isClosedLoop(player),
                "complete route was not recognized before persistence round trip");

        CompoundTag saved = player.getPersistentData().copy();
        Player reloaded = test.makeMockPlayer();
        reloaded.getPersistentData().merge(saved);
        test.assertTrue(SurvivalProgressionRuntime.isClosedLoop(reloaded),
                "complete route was lost after persisted player-data round trip");
        test.assertTrue(SurvivalProgressionRuntime.hasRegion(reloaded, "woodland"),
                "region discovery was lost after persisted player-data round trip");
        test.assertTrue(SurvivalProgressionRuntime.hasBoss(reloaded, "crown_stag_clear"),
                "boss completion was lost after persisted player-data round trip");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_survival_progression")
    public static void playerCloneKeepsSurvivalRouteState(GameTestHelper test) {
        Player original = test.makeMockPlayer();
        SurvivalProgressionRuntime.markStarted(original);
        SurvivalProgressionRuntime.markGuideOpened(original);
        SurvivalProgressionRuntime.markResearchCompleted(original);
        SurvivalProgressionRuntime.markRegionEntered(original, "lossa");
        SurvivalProgressionRuntime.markWorkshopReturned(original);

        Player clone = test.makeMockPlayer();
        PlayerEvent.Clone event = new PlayerEvent.Clone(clone, original, true);
        MinecraftForge.EVENT_BUS.post(event);
        test.assertTrue(SurvivalProgressionRuntime.hasStarted(clone),
                "player clone lost the started marker");
        test.assertTrue(SurvivalProgressionRuntime.hasGuideOpened(clone),
                "player clone lost the guide marker");
        test.assertTrue(SurvivalProgressionRuntime.hasResearchCompleted(clone),
                "player clone lost the research marker");
        test.assertTrue(SurvivalProgressionRuntime.hasRegion(clone, "lossa"),
                "player clone lost the region marker");
        test.assertTrue(SurvivalProgressionRuntime.hasReturnedToWorkshop(clone),
                "player clone lost the workshop return marker");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_survival_progression")
    public static void bossBridgeUpdatesTheSharedProgressLedger(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        BossRewardBridge.GrantResult first = BossRewardBridge.grantOnce(
                player, "deep_trench_eel_clear", new ItemStack(Items.COD));
        BossRewardBridge.GrantResult duplicate = BossRewardBridge.grantOnce(
                player, "deep_trench_eel_clear", new ItemStack(Items.SALMON));

        test.assertTrue(first.granted() && !first.alreadyCompleted(),
                "first boss reward was not granted");
        test.assertTrue(duplicate.alreadyCompleted() && !duplicate.granted(),
                "duplicate boss reward was not idempotent");
        test.assertTrue(SurvivalProgressionRuntime.hasBoss(player, "deep_trench_eel_clear"),
                "boss bridge did not update the shared progression ledger");
        test.assertTrue(player.getInventory().countItem(Items.COD) == 1
                        && player.getInventory().countItem(Items.SALMON) == 0,
                "duplicate reward changed the inventory");
        test.succeed();
    }
}
