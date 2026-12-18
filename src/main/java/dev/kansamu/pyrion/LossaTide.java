package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** The three lamp recesses in LossaArena face the east spiral, broken gate and south colonnade. */
final class LossaTide {
    static final int RISE = 20;
    static final int PERIOD = 60;
    static final int RELEASE = 20;
    static final int QUIET = 20;
    private static final double SPEED = 1.2;
    private static final Vec3[] STONES = {new Vec3(4, -3, -6), new Vec3(4, 1, 6), new Vec3(-7, 4, 1)};
    private static final Vec3[] PORTS = {new Vec3(18, -2, -10), new Vec3(17, 1, 11), new Vec3(-8, 0, 19)};
    private final LossaGuardian boss;
    final Core[] cores = new Core[STONES.length];

    LossaTide(LossaGuardian boss) {
        this.boss = boss;
        for (int i = 0; i < cores.length; i++) cores[i] = new Core(boss, i);
    }

    void enter(Move move) {
        if (move == Move.TIDECALL) {
            boss.pillars((1 << cores.length) - 1);
            for (Core core : cores) core.health = 6;
            positionCores();
        } else if (move != Move.FLOOD && boss.pillars() != 0) {
            boss.pillars(0);
        }
        boss.boltDirection(Vec3.ZERO);
    }

    void positionCores() {
        for (int i = 0; i < cores.length; i++) {
            var point = stone(i);
            cores[i].setPos(point.x, point.y - cores[i].getBbHeight() * .5, point.z);
            cores[i].setOldPosAndRot();
        }
    }

    Vec3 stone(int i) { return boss.center.getCenter().add(STONES[i]); }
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
        int i = (age - RISE) / PERIOD % cores.length;
        return intact(i) ? i : -1;
    }

    static float shotAge(float age) { return (age - RISE) % PERIOD - RELEASE; }

    Vec3 bolt(int i, float flight) {
        return port(i).add(boss.boltDirection().scale(SPEED * flight));
    }

    void channel(ServerLevel world, Player target, int age) {
        if (age >= Move.TIDECALL.ticks - 60 && age % 20 == 0) {
            boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), 1.7f, .7f + age / 400f);
        }
        int i = firingPort(age);
        if (i < 0) return;
        int flight = (int)shotAge(age);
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
        if (victim != null) {
            boss.hitPlayer(victim, new PearlStrike(boss, mouth), 6, BossBalance.Hit.NORMAL);
        }
        if (victim != null || hit.getType() != HitResult.Type.MISS || !boss.inside(to) || flight + 1 == PERIOD - RELEASE) {
            boss.boltDirection(Vec3.ZERO);
        }
    }

    void flood(Iterable<? extends Player> divers) {
        int count = Integer.bitCount(boss.pillars());
        if (count == 0) return;
        boss.pillars(0);
        boss.heal(count * 8);
        for (var player : divers) {
            if (boss.participant(player) && boss.canAttack(player)) {
                boss.hitPlayer(player, boss.damageSources().mobAttack(boss), count * 6, BossBalance.Hit.UNBLOCKABLE);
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
        private static final EntityDimensions SIZE = EntityDimensions.scalable(1.9f, 2.1f);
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
            if (firingPort((int)boss.elapsed(0)) == index) boss.boltDirection(Vec3.ZERO);
            boss.pillars(boss.pillars() & ~(1 << index));
            playSound(PyrionSounds.MATERIAL_ORE_BREAK.get(), 1.3f, .85f);
            var shards = new BlockParticleOption(ParticleTypes.BLOCK, HorizonMaterials.PEARL_LAMP.get().defaultBlockState());
            var point = stone(index);
            world.sendParticles(shards, point.x, point.y, point.z, 24, .45, .55, .45, .12);
            if (boss.pillars() == 0) boss.begin(Move.BROKEN);
            return true;
        }

        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    }
}
