package dev.kansamu.pyrion;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;

/** Each equipment stack has one socket, shared by universal and regional cores. */
enum InlayCore implements Supplier<GearModule> {
    AMPLIFY, SPREAD, CHAIN,
    TIDE(() -> SteelGear.DRIVEN_HELMET.get()),
    FLIGHT(() -> SteelGear.DRIVEN_CHEST.get()),
    WARMTH(() -> SteelGear.DRIVEN_LEGS.get()),
    FIRE(() -> SteelGear.DRIVEN_BOOTS.get());

    final Supplier<Item> host;
    private final DeferredItem<GearModule> item;

    InlayCore() { this(null); }

    InlayCore(Supplier<Item> host) {
        this.host = host;
        String path = name().toLowerCase(Locale.ROOT) + "_core";
        item = Pyrion.ITEMS.registerItem(path, properties -> new GearModule(this, properties));
    }

    @Override public GearModule get() { return item.get(); }

    static void register() {
        NeoForge.EVENT_BUS.addListener(PyrionArmor::onHeat);
    }

    static void addToTab(CreativeModeTab.Output output) {
        for (var core : values()) output.accept(core.get());
    }

    static Item byName(String path) {
        for (var core : values()) if (core.item.getId().getPath().equals(path)) return core.get();
        return null;
    }

    boolean fits(ItemStack gear) {
        if (host != null) return gear.is(host.get());
        return GearCharge.accepts(gear) && (this == AMPLIFY || !(gear.getItem() instanceof PyrionArmor));
    }

    boolean active(ItemStack gear) {
        return GearModule.installed(gear).is(get()) && fits(gear);
    }

    static void strike(ItemStack gear, LivingEntity owner, LivingEntity target) {
        boolean chain = CHAIN.active(gear);
        if ((!chain && !SPREAD.active(gear)) || !(owner.level() instanceof ServerLevel level)) return;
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
