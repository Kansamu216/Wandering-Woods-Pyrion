package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.reward.BossRewardBridge;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Runtime contract tests for the standalone server-side BossRewardBridge. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeBossRewardBridgeGameTests {
    private PyrionForgeBossRewardBridgeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_boss_rewards")
    public static void bossRewardIsGrantedOnceAndCompletionFlagPersists(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        String completionFlag = "trenchjaw_first_clear";
        ItemStack reward = new ItemStack(PyrionForgeRegistries.GOLEM_CORE.get(), 2);

        BossRewardBridge.GrantResult first =
                BossRewardBridge.grantOnce(player, completionFlag, reward);

        test.assertTrue(first.granted(), "first boss reward call did not grant the completion");
        test.assertTrue(!first.alreadyCompleted(), "first boss reward call was treated as a duplicate");
        test.assertTrue(first.rewardWasNonEmpty(), "first boss reward lost its item payload");
        test.assertTrue(reward.getCount() == 2, "bridge mutated the caller-owned reward stack");
        test.assertTrue(
                player.getInventory().countItem(PyrionForgeRegistries.GOLEM_CORE.get()) == 2,
                "first boss reward did not add exactly two golem cores");
        test.assertTrue(
                BossRewardBridge.hasCompleted(player, completionFlag),
                "boss completion flag was not recorded");

        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        test.assertTrue(
                persisted.getCompound(BossRewardBridge.COMPLETION_FLAGS_TAG)
                        .getBoolean(completionFlag),
                "boss completion flag was not stored under the persisted-player data");

        BossRewardBridge.GrantResult second = BossRewardBridge.grantOnce(
                player,
                completionFlag,
                new ItemStack(PyrionForgeRegistries.GOLEM_CORE.get(), 7));

        test.assertTrue(!second.granted(), "duplicate boss reward call granted again");
        test.assertTrue(second.alreadyCompleted(), "duplicate boss reward call was not reported as a no-op");
        test.assertTrue(
                player.getInventory().countItem(PyrionForgeRegistries.GOLEM_CORE.get()) == 2,
                "duplicate boss reward call changed the player's reward count");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_boss_rewards")
    public static void bossRewardBridgeSupportsFlagOnlyCompletion(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        String completionFlag = "crown_stag_story_clear";

        BossRewardBridge.GrantResult result =
                BossRewardBridge.grantOnce(player, completionFlag, ItemStack.EMPTY);

        test.assertTrue(result.granted(), "flag-only boss completion was not recorded");
        test.assertTrue(!result.rewardWasNonEmpty(), "flag-only completion reported an item reward");
        test.assertTrue(
                BossRewardBridge.hasCompleted(player, completionFlag),
                "flag-only boss completion cannot be queried");
        test.succeed();
    }
}
