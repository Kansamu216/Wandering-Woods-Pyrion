package dev.kansamu.pyrion.forge.equipment;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;

enum InlayCore {
    AMPLIFY, SPREAD, CHAIN, TIDE, FLIGHT, WARMTH, FIRE;

    boolean active(ItemStack gear) {
        if (!ForgeEquipmentState.canUse(gear)) return false;
        if (this != AMPLIFY) {
            boolean fits = switch (this) {
                case SPREAD, CHAIN -> !(gear.getItem() instanceof PyrionArmor);
                case TIDE -> gear.is(dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.DRIVEN_HELMET);
                case FLIGHT -> gear.is(dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.DRIVEN_CHESTPLATE);
                case FIRE -> gear.is(dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.DRIVEN_BOOTS);
                case WARMTH -> gear.is(dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.DRIVEN_LEGGINGS);
                default -> false;
            };
            if (!fits) return false;
        }
        var modules = ForgeEquipmentState.read(gear).modules();
        String name = name().toLowerCase(Locale.ROOT);
        return modules.contains(name) || modules.contains(name + "_core");
    }

    static void strike(ItemStack gear, LivingEntity owner, LivingEntity target) {
        strike(CHAIN.active(gear), SPREAD.active(gear), owner, target);
    }

    static void strike(boolean chain, boolean spread, LivingEntity owner, LivingEntity target) {
        if ((!chain && !spread) || !(owner.level() instanceof ServerLevel level)) return;
        var visited = new HashSet<LivingEntity>();
        visited.add(target);
        double radius = chain ? 5 : 3;
        for (int i = 0; i < (chain ? 3 : 5); i++) {
            LivingEntity origin = target;
            var next = level.getEntitiesOfClass(LivingEntity.class, origin.getBoundingBox().inflate(radius),
                    mob -> mob instanceof Enemy && mob.isAlive() && mob != owner && !visited.contains(mob)
                            && !owner.isAlliedTo(mob) && origin.distanceToSqr(mob) <= radius * radius
                            && origin.hasLineOfSight(mob)).stream()
                    .min(Comparator.comparingDouble(mob -> origin.distanceToSqr(mob))).orElse(null);
            if (next == null) return;
            visited.add(next);
            if (next.hurt(level.damageSources().thrown(owner, owner), chain ? 4 : 3)) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, next.getX(), next.getY(.5), next.getZ(),
                        6, .2, .2, .2, .05);
                if (chain) target = next;
            }
        }
    }
}
