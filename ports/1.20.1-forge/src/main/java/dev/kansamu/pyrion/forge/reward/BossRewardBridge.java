package dev.kansamu.pyrion.forge.reward;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.combat.BossCombatController;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side, idempotent reward entry point for Forge boss encounters.
 *
 * <p>The bridge deliberately owns no boss state. An encounter supplies a
 * player, a stable named completion flag, and the reward stack. The flag is
 * stored in the vanilla persisted-player compound so it survives world saves
 * and does not require changes to a boss entity or combat controller.</p>
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BossRewardBridge {
    /** Compound under {@link Player#PERSISTED_NBT_TAG} containing completion flags. */
    public static final String COMPLETION_FLAGS_TAG = "pyrion_boss_completion_flags";

    private BossRewardBridge() {
    }

    /**
     * Grants a reward exactly once for the supplied player and completion flag.
     *
     * <p>The call must run on the server. The supplied stack is copied before
     * insertion, so the caller retains ownership of its stack and NBT data.
     * When the inventory has no room, the remaining stack is dropped at the
     * player, then the completion flag is recorded. A later call with the same
     * flag performs no item operation.</p>
     *
     * @param player the server-side player who completed the boss encounter
     * @param completionFlag a stable, non-blank name such as {@code trenchjaw_clear}
     * @param reward the item stack to grant, or {@link ItemStack#EMPTY} for a flag-only completion
     * @return the result of this call
     * @throws IllegalArgumentException when the player, flag, or stack is invalid
     * @throws IllegalStateException when called on the client side
     */
    public static GrantResult grantOnce(Player player, String completionFlag, ItemStack reward) {
        if (player == null) {
            throw new IllegalArgumentException("Boss reward player cannot be null");
        }
        if (player.level().isClientSide) {
            throw new IllegalStateException("Boss rewards must be granted on the server side");
        }
        String normalizedFlag = normalizeFlag(completionFlag);
        if (reward == null) {
            throw new IllegalArgumentException("Boss reward stack cannot be null");
        }

        CompoundTag playerData = player.getPersistentData();
        CompoundTag persistent = playerData.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag completionFlags = persistent.getCompound(COMPLETION_FLAGS_TAG);
        if (completionFlags.getBoolean(normalizedFlag)) {
            return GrantResult.duplicate();
        }

        ItemStack remaining = reward.copy();
        if (!remaining.isEmpty()) {
            player.getInventory().add(remaining);
            if (!remaining.isEmpty()) {
                player.drop(remaining, false);
            }
        }

        completionFlags.putBoolean(normalizedFlag, true);
        persistent.put(COMPLETION_FLAGS_TAG, completionFlags);
        playerData.put(Player.PERSISTED_NBT_TAG, persistent);
        SurvivalProgressionRuntime.markBossCompletion(player, normalizedFlag);
        return GrantResult.success(!reward.isEmpty());
    }

    /** Converts a player-killed Forge boss death into the same idempotent reward path. */
    @SubscribeEvent
    public static void onBossDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof PyrionBossEntity boss) || boss.level().isClientSide) {
            return;
        }
        Player player = playerFrom(event.getSource().getDirectEntity(), event.getSource().getEntity());
        if (player == null) {
            return;
        }

        BossReward reward = rewardFor(boss);
        if (reward == null) {
            return;
        }
        grantOnce(player, reward.flag(), reward.stack());
    }

    /** Returns whether the named boss completion is already recorded. */
    public static boolean hasCompleted(Player player, String completionFlag) {
        if (player == null) {
            throw new IllegalArgumentException("Boss reward player cannot be null");
        }
        String normalizedFlag = normalizeFlag(completionFlag);
        return player.getPersistentData()
                .getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(COMPLETION_FLAGS_TAG)
                .getBoolean(normalizedFlag);
    }

    private static String normalizeFlag(String completionFlag) {
        if (completionFlag == null) {
            throw new IllegalArgumentException("Boss completion flag cannot be null");
        }
        String normalized = completionFlag.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Boss completion flag cannot be blank");
        }
        return normalized;
    }

    private static Player playerFrom(Entity direct, Entity owner) {
        if (direct instanceof Player player) {
            return player;
        }
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof Player player) {
            return player;
        }
        return owner instanceof Player player ? player : null;
    }

    private static BossReward rewardFor(PyrionBossEntity boss) {
        BossCombatController.Kind kind = boss.combatController().kind();
        return switch (kind) {
            case STAG -> new BossReward("crown_stag_clear",
                    new ItemStack(PyrionForgeExtendedRegistries.STAG_TROPHY.get()));
            case GOLEM -> new BossReward("forge_golem_clear",
                    new ItemStack(PyrionForgeRegistries.GOLEM_CORE.get()));
            case EEL -> new BossReward("deep_trench_eel_clear",
                    new ItemStack(PyrionForgeRegistries.STORM_BARB.get()));
            case MARLIN, GUARDIAN -> {
                if (!boss.duoComplete()) {
                    yield null;
                }
                yield new BossReward("lossa_duo_clear",
                        new ItemStack(PyrionForgeRegistries.TWIN_CREST.get()));
            }
        };
    }

    private record BossReward(String flag, ItemStack stack) {
    }

    /** Result object that lets callers distinguish a grant from an idempotent no-op. */
    public record GrantResult(boolean granted, boolean alreadyCompleted, boolean rewardWasNonEmpty) {
        private static GrantResult success(boolean rewardWasNonEmpty) {
            return new GrantResult(true, false, rewardWasNonEmpty);
        }

        private static GrantResult duplicate() {
            return new GrantResult(false, true, false);
        }
    }
}
