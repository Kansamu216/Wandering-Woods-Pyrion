package dev.kansamu.pyrion.forge.alchemy;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BubbleSalvageEvents {
    private BubbleSalvageEvents() {}

    @SubscribeEvent
    public static void openBubble(PlayerInteractEvent.RightClickItem event) {
        var bubble = PyrionForgeContentCoverageRegistries.ESSENCE_BUBBLE.get();
        if (!event.getItemStack().is(bubble)) return;
        var player = event.getEntity();
        if (!player.isUnderWater() || player.isSpectator() || !player.isAlive()
                || player.getCooldowns().isOnCooldown(bubble)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!event.getLevel().isClientSide) SampleVial.open(player, event.getHand(), 300, "brew.stopper");
    }

    @SubscribeEvent
    public static void salvage(TickEvent.PlayerTickEvent event) {
        var player = event.player;
        if (event.phase != TickEvent.Phase.END || !(player.level() instanceof ServerLevel level)
                || player.tickCount % 10 != 0 || !player.isAlive() || player.isSpectator()
                || !player.getCooldowns().isOnCooldown(PyrionForgeContentCoverageRegistries.ESSENCE_BUBBLE.get())
                || !player.isUnderWater()) return;
        var center = player.getBoundingBox().getCenter();
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(5))) {
            if (!drop.isAlive() || !drop.isInWater() || drop.hasPickUpDelay()) continue;
            var offset = center.subtract(drop.position());
            if (offset.lengthSqr() > 25 || !player.hasLineOfSight(drop)) continue;
            // Forge 1.20.1 exposes the thrower via getOwner(), but the pickup target only in NBT.
            var data = new CompoundTag();
            drop.addAdditionalSaveData(data);
            if (data.hasUUID("Owner") && !player.getUUID().equals(data.getUUID("Owner"))) continue;
            drop.setDeltaMovement(offset.scale(.1));
            drop.hurtMarked = true;
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, drop.getX(), drop.getY(), drop.getZ(),
                    3, .14, .2, .14, .02);
        }
    }
}
