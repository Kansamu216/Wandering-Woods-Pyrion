package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID)
public final class BossTrialHooks {
    private BossTrialHooks() {}

    static boolean fruit(DamageSource source) {
        return source.getDirectEntity() instanceof Snowball ball
                && ball.getItem().is(PyrionForgeExtendedRegistries.RESONANT_FRUIT.get());
    }

    // The port registers the fruit as a plain item. Supply its throw inside the stag trial.
    @SubscribeEvent
    public static void throwFruit(PlayerInteractEvent.RightClickItem event) {
        var stack = event.getItemStack();
        if (!stack.is(PyrionForgeExtendedRegistries.RESONANT_FRUIT.get())) return;
        var player = event.getEntity();
        var level = player.level();
        if (level.getEntitiesOfClass(PyrionBossEntity.class, player.getBoundingBox().inflate(52),
                b -> b.isAlive() && b.combatController().kind() == BossCombatController.Kind.STAG
                        && (level.isClientSide || b.combatController().trial() && b.isInsideArena(player))).isEmpty()) return;
        if (!level.isClientSide) {
            Snowball ball = new Snowball(level, player);
            ball.setItem(stack);
            ball.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.5F, 1);
            if (level.addFreshEntity(ball) && !player.getAbilities().instabuild) stack.shrink(1);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    // Apply phase caps after armor. A pre-armor cap leaves a sliver above the threshold.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void capDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof PyrionBossEntity boss) || !boss.combatController().trial()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float floor = boss.combatController().trialFloor();
        float damage = Math.min(event.getAmount(), Math.max(0, boss.getHealth() - floor));
        event.setAmount(LossaDuoEncounter.absorbWard(boss, damage));
    }
}
