package dev.kansamu.pyrion.forge.encounter;

import com.mojang.authlib.GameProfile;
import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.UUID;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeSurvivalChallengeTriggerGameTests {
    private static final String BATCH = "pyrion_survival_challenge_trigger";

    private static boolean click(Player player, BlockPos pos) {
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return MinecraftForge.EVENT_BUS.post(event) && event.getCancellationResult().consumesAction();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalChallengeLeavesOrdinaryTotemClicksAlone(GameTestHelper test) {
        var player = test.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PyrionForgeExtendedRegistries.PYRION_TOTEM.get()));
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        test.getLevel().setBlockAndUpdate(pos, ChallengeSite.STAG.block().defaultBlockState());
        test.assertTrue(!click(player, pos), "A portable seal intercepted a normal totem click");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalChallengeCrownUsesForgeBusAndRejectsDuplicates(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ChallengeSite.WOODS);
        test.assertTrue(level != null, "Missing wandering woods");
        var site = ChallengeSite.STAG;
        var spawn = site.center.north(7);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SealTest"));
        player.setPos(Vec3.atBottomCenterOf(site.seal.south()));
        var stack = new ItemStack(PyrionForgeExtendedRegistries.PYRION_TOTEM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var old = new HashMap<BlockPos, BlockState>();
        old.put(site.seal, level.getBlockState(site.seal));
        for (var pos : BlockPos.betweenClosed(spawn.offset(-1, -1, -1), spawn.offset(1, 2, 1)))
            old.put(pos.immutable(), level.getBlockState(pos));
        test.assertTrue(level.getEntity(site.first) == null, "Crown fixture already occupied");
        try {
            level.setBlock(site.seal, site.block().defaultBlockState(), 2);
            player.setShiftKeyDown(true);
            test.assertTrue(!click(player, site.seal), "Sneak use must pass");
            player.setShiftKeyDown(false);
            level.setBlock(spawn, Blocks.STONE.defaultBlockState(), 2);
            test.assertTrue(click(player, site.seal) && level.getEntity(site.first) == null,
                    "Blocked spawn should be handled without creating a boss");
            for (var pos : old.keySet()) {
                if (!pos.equals(site.seal)) level.setBlock(pos,
                        (pos.getY() < spawn.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
            }
            test.assertTrue(click(player, site.seal), "Forge did not claim the crown challenge");
            if (level.getDifficulty() == Difficulty.PEACEFUL) {
                test.assertTrue(level.getEntity(site.first) == null, "Spawned on Peaceful");
            } else {
                test.assertTrue(level.getEntity(site.first) instanceof PyrionBossEntity boss
                        && site.owns(boss) && boss.blockPosition().equals(spawn) && boss.isPersistenceRequired(),
                        "Totem did not bind the stag to its mainline arena");
                test.assertTrue("active".equals(site.start(level)), "Second trigger was not rejected");
            }
            test.assertTrue(stack.getCount() == 1, "The challenge consumed the totem");
        } finally {
            if (level.getEntity(site.first) instanceof PyrionBossEntity boss && site.owns(boss)) boss.discard();
            old.forEach((pos, state) -> level.setBlock(pos, state, 2));
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalChallengeLossaPrerequisitesPersist(GameTestHelper test) {
        var route = new TrialProgress();
        route.record(ChallengeSite.GUARD);
        test.assertTrue(!route.ready(), "Guardian alone unlocked the duet");
        route = TrialProgress.load(route.save(new CompoundTag()));
        route.record(ChallengeSite.EEL);
        test.assertTrue(TrialProgress.load(route.save(new CompoundTag())).ready(), "Lost Lossa prerequisites");
        test.assertTrue(ChallengeSite.DUET.seal.equals(new BlockPos(-81, 38, 891))
                && ChallengeSite.EEL.seal.equals(new BlockPos(-38, -33, 990))
                && ChallengeSite.GUARD.seal.equals(new BlockPos(23, 18, 902))
                && ChallengeSite.GOLEM.seal.equals(new BlockPos(-104, -38, 246)), "Mainline seals moved");
        test.succeed();
    }
}
