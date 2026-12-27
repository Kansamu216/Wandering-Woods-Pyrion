package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChallengeEvents {
    private static final String EMPTY = "pyrion:arena_empty_ticks";

    private ChallengeEvents() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseItem() == Event.Result.DENY || event.getUseBlock() == Event.Result.DENY) return;
        var player = event.getEntity();
        if (player.isSpectator() || !player.isAlive() || player.isShiftKeyDown()) return;
        var site = ChallengeSite.at(event.getLevel(), event.getPos());
        if (site == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        boolean totem = event.getItemStack().is(PyrionForgeExtendedRegistries.PYRION_TOTEM.get());
        String result = totem ? site.start(level) : "hint";
        if ("start".equals(result)) return;
        String prefix = site == ChallengeSite.STAG ? "pyrion.stag." : "pyrion.golem.";
        if (site.water()) {
            prefix = "pyrion.lossa_cache.";
            result = !totem ? "sealed" : result.equals("finale") ? "finale" : "blocked";
        }
        String fallback = switch (result) {
            case "hint", "sealed" -> "Use a Pyrion Totem here to begin the challenge.";
            case "finale" -> "Defeat the Lossa Guardian and the Rift Eel first.";
            case "active" -> "This challenge is already active.";
            case "peaceful" -> "The boss sleeps on Peaceful difficulty.";
            default -> "Check the difficulty and clear the spawn area.";
        };
        player.displayClientMessage(Component.translatableWithFallback(prefix + result, fallback), true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void victory(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof PyrionBossEntity boss)
                || !(boss.level() instanceof ServerLevel level) || level.dimension() != ChallengeSite.WOODS) return;
        for (var site : ChallengeSite.SITES) {
            if (site.water() && site.owns(boss) && (site != ChallengeSite.DUET || boss.duoComplete())) {
                TrialProgress.get(level).record(site);
            }
        }
    }

    @SubscribeEvent
    public static void presence(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof PyrionBossEntity boss) || !boss.isAlive()
                || !(boss.level() instanceof ServerLevel level) || level.dimension() != ChallengeSite.WOODS) return;
        for (var site : ChallengeSite.SITES) {
            if (!site.owns(boss)) continue;
            var data = boss.getPersistentData();
            if (level.getDifficulty() == Difficulty.PEACEFUL) boss.discard();
            else if (level.players().stream().anyMatch(boss::isInsideArena)) data.remove(EMPTY);
            else if (data.getInt(EMPTY) >= 399) boss.discard();
            else data.putInt(EMPTY, data.getInt(EMPTY) + 1);
            return;
        }
    }

    // The port currently registers ordinary breakable blocks in place of the mainline seals.
    @SubscribeEvent
    public static void protectSeal(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level && !event.getPlayer().isCreative()
                && ChallengeSite.at(level, event.getPos()) != null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void protectSeal(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension() == ChallengeSite.WOODS)
            event.getAffectedBlocks().removeIf(pos -> ChallengeSite.at(event.getLevel(), pos) != null);
    }
}
