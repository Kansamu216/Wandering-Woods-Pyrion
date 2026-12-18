package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.entity.PartEntity;

/** The three lamp recesses in LossaArena face the east spiral, broken gate and south colonnade. */
final class LossaTide {
    static final int RISE = 20;
    static final int PERIOD = 50;
    static final int RELEASE = 16;
    static final int QUIET = 20;
    private static final double SPEED = 1.45;
    private static final ResourceKey<DamageType> FLOOD = ResourceKey.create(Registries.DAMAGE_TYPE, Pyrion.id("lossa_flood"));
    private static final int DAMAGE_PER_PILLAR = 9;
    private static final AttributeModifier CURRENT = new AttributeModifier(Pyrion.id("lossa_current"), .4, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier SURGE = new AttributeModifier(CURRENT.id(), 1, AttributeModifier.Operation.ADD_VALUE);
    private static final Vec3[] STONES = {new Vec3(4, -3, -6), new Vec3(4, 1, 6), new Vec3(-7, 4, 1)};
    private static final Vec3[] PORTS = {new Vec3(18, -2, -10), new Vec3(17, 1, 11), new Vec3(-8, 0, 19)};
    private final LossaGuardian boss;
    // Bind this life for one cast. A respawned player may reuse the previous entity ID.
    private final Set<Player> divers = Collections.newSetFromMap(new IdentityHashMap<>());
    final Core[] cores = new Core[STONES.length];

    LossaTide(LossaGuardian boss) {
        this.boss = boss;
        for (int i = 0; i < cores.length; i++) cores[i] = new Core(boss, i);
    }

    static void current(Player player, LossaGuardian guard) {
        var speed = player.getAttribute(NeoForgeMod.SWIM_SPEED);
        if (speed == null) return;
        if (guard == null || !guard.isAlive() || !guard.participant(player)) {
            if (speed.hasModifier(CURRENT.id())) speed.removeModifier(CURRENT.id());
            return;
        }
        var boost = guard.move() == Move.TIDECALL || guard.move() == Move.BROKEN ? SURGE : CURRENT;
        if (!boost.equals(speed.getModifier(CURRENT.id()))) speed.addOrUpdateTransientModifier(boost);
    }

    void enter(Move move) {
        if (move == Move.FLOOD) flood();
        divers.clear();
        if (move == Move.TIDECALL) {
            for (var player : boss.level().players()) {
                if (boss.participant(player) && boss.canAttack(player)) bind(player);
            }
            boss.pillars((1 << cores.length) - 1);
            for (Core core : cores) core.health = 6;
            positionCores();
        } else if (boss.pillars() != 0) {
            boss.pillars(0);
        }
        boss.firingPort(-1);
        boss.boltDirection(Vec3.ZERO);
    }

    void bind(Player player) { divers.add(player); }

    boolean bound(Player player) { return divers.contains(player) && boss.vulnerable(player); }

    void positionCores() {
        for (int i = 0; i < cores.length; i++) {
            var point = stone(i);
            cores[i].setPos(point.x, point.y - cores[i].getBbHeight() * .5, point.z);
            cores[i].setOldPosAndRot();
        }
    }

    Vec3 stone(int i) { return boss.center.getCenter().add(STONES[i]); }
    Vec3 risingStone(int i, float rise) {
        var top = stone(i);
        return top.add(0, (boss.bottom() - 2.5 - top.y) * (1 - rise), 0);
    }

    Vec3 port(int i) { return boss.center.getCenter().add(PORTS[i]); }
    boolean intact(int i) { return (boss.pillars() & (1 << i)) != 0; }

    void countdown(ServerBossEvent bar) {
        int left = Move.TIDECALL.ticks - (int)boss.elapsed(0);
        bar.setName(Component.translatable("pyrion.lossa_guard.tide", Integer.bitCount(boss.pillars()), (left + 19) / 20));
        bar.setProgress((float)left / Move.TIDECALL.ticks);
        bar.setColor(left <= 80 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
    }

    int firingPort(int age) {
        if (age < RISE || age >= Move.TIDECALL.ticks - QUIET) return -1;
        int i = boss.firingPort();
        return i >= 0 && intact(i) ? i : -1;
    }

    static float shotAge(float age) { return (age - RISE) % PERIOD - RELEASE; }

    Vec3 bolt(int i, float flight) {
        return port(i).add(boss.boltDirection().scale(SPEED * flight));
    }

    void channel(ServerLevel world, Player target, int age) {
        if (age >= Move.TIDECALL.ticks - 60 && age % 20 == 0) {
            boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), 1.7f, .7f + age / 400f);
        }
        if (age < RISE || age >= Move.TIDECALL.ticks - QUIET) return;
        int flight = (int)shotAge(age);
        // Choose only at the start of a volley. Breaking a link cancels its shot in flight.
        if (flight == -RELEASE) {
            int first = boss.firingPort() < 0 ? (age - RISE) / PERIOD : boss.firingPort() + 1;
            for (int n = 0; n < cores.length; n++) {
                int index = (first + n) % cores.length;
                if (intact(index)) {
                    boss.firingPort(index);
                    break;
                }
            }
        }
        int i = firingPort(age);
        if (i < 0) return;
        var mouth = port(i);
        if (flight == -RELEASE) {
            // The aim freezes as the pearl lights up. A swimmer can change depth to evade it.
            boss.boltDirection(target.getBoundingBox().getCenter().subtract(mouth).normalize());
            world.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.CONDUIT_AMBIENT_SHORT,
                    SoundSource.HOSTILE, 2, 1.45f);
        }
        if (flight >= 0) advanceBolt(world, world.players(), i, flight);
    }

    void advanceBolt(ServerLevel world, Iterable<? extends Player> divers, int i, int flight) {
        var direction = boss.boltDirection();
        if (direction.lengthSqr() < .5) return;
        var mouth = port(i);
        if (flight == 0) {
            world.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.TRIDENT_THROW.value(),
                    SoundSource.HOSTILE, 2, .8f);
        }
        Vec3 from = bolt(i, flight);
        Vec3 to = from.add(direction.scale(SPEED));
        var hit = world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        Player victim = null;
        double nearest = Double.MAX_VALUE;
        for (var player : divers) {
            if (!boss.participant(player) || !boss.canAttack(player)) continue;
            var box = player.getBoundingBox().inflate(.4);
            var at = box.contains(from) ? from : box.clip(from, hit.getLocation()).orElse(null);
            if (at != null && at.distanceToSqr(from) < nearest) {
                nearest = at.distanceToSqr(from);
                victim = player;
            }
        }
        Core struck = null;
        for (Core core : cores) {
            if (!core.isPickable()) continue;
            var box = core.getBoundingBox().inflate(.35);
            var at = box.contains(from) ? from : box.clip(from, hit.getLocation()).orElse(null);
            if (at != null && at.distanceToSqr(from) < nearest) {
                nearest = at.distanceToSqr(from);
                struck = core;
            }
        }
        if (struck != null) {
            boss.boltDirection(Vec3.ZERO);
            struck.shatter(world);
            return;
        }
        if (victim != null) {
            boss.hitPlayer(victim, new PearlStrike(boss, mouth), 11, BossBalance.Hit.NORMAL);
        }
        if (victim != null || hit.getType() != HitResult.Type.MISS || !boss.inside(to) || flight + 1 == PERIOD - RELEASE) {
            boss.boltDirection(Vec3.ZERO);
        }
    }

    private void flood() {
        int count = Integer.bitCount(boss.pillars());
        if (count == 0) return;
        boss.pillars(0);
        boss.heal(count * 8);
        var type = boss.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FLOOD);
        var pressure = new DamageSource(type, boss);
        for (var player : divers) {
            if (boss.vulnerable(player)) {
                boss.hitPlayer(player, pressure, count * DAMAGE_PER_PILLAR, BossBalance.Hit.UNBLOCKABLE);
            }
        }
    }

    private static final class PearlStrike extends DamageSource {
        PearlStrike(LossaGuardian boss, Vec3 origin) {
            super(boss.damageSources().mobProjectile(boss, boss).typeHolder(), boss, boss, origin);
        }
    }

    // Only the bright crown accepts attacks. Terrain protection stays enabled throughout the trial.
    final class Core extends PartEntity<LossaGuardian> {
        private static final EntityDimensions SIZE = EntityDimensions.scalable(2.25f, 2.25f);
        private final int index;
        private float health;

        Core(LossaGuardian parent, int index) {
            super(parent);
            this.index = index;
            refreshDimensions();
        }

        @Override public EntityDimensions getDimensions(Pose pose) { return SIZE; }

        @Override public boolean isPickable() {
            return boss.isAlive() && boss.move() == Move.TIDECALL && intact(index)
                    && boss.elapsed(0) >= RISE && boss.elapsed(0) < Move.TIDECALL.ticks;
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            if (!(level() instanceof ServerLevel world) || !isPickable() || !(amount > 0)
                    || !(source.getEntity() instanceof Player player) || !boss.participant(player)) return false;
            health -= amount;
            if (health > 0) {
                playSound(PyrionSounds.MATERIAL_ORE_HIT.get(), 1, 1.35f);
                return true;
            }
            shatter(world);
            return true;
        }

        private void shatter(ServerLevel world) {
            if (boss.firingPort() == index) boss.boltDirection(Vec3.ZERO);
            boss.pillars(boss.pillars() & ~(1 << index));
            playSound(PyrionSounds.MATERIAL_ORE_BREAK.get(), 1.3f, .85f);
            var shards = new BlockParticleOption(ParticleTypes.BLOCK, HorizonMaterials.PEARL_LAMP.get().defaultBlockState());
            var point = stone(index);
            world.sendParticles(shards, point.x, point.y, point.z, 24, .45, .55, .45, .12);
            if (boss.pillars() == 0) boss.begin(Move.BROKEN);
        }

        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    }
}
