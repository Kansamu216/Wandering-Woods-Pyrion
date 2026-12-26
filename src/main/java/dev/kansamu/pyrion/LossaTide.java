package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.entity.PartEntity;

/** One moving shield casts a sheltered wake. Gameplay and rendering share its axis and profile. */
final class LossaTide {
    static final int BRACE = 38, SURGE = 66, OPEN = 82;
    static final int SURGE_INTERVAL = 72, FRACTURE = 40;
    static final int BREAK_PAUSE = 6;
    static final double LENGTH = 9;
    static final int FLOOD_DAMAGE = 19;
    private static final String CORE_BROKEN = "pyrion:lossa_breach_core_broken";
    private static final ResourceKey<DamageType> FLOOD = ResourceKey.create(Registries.DAMAGE_TYPE, Pyrion.id("lossa_flood"));
    private static final AttributeModifier CURRENT = new AttributeModifier(Pyrion.id("lossa_current"), .4, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier SURGE_SPEED = new AttributeModifier(CURRENT.id(), 1, AttributeModifier.Operation.ADD_VALUE);
    private static final Vec3[] INLETS = {
            new Vec3(18, 0, -10).normalize(), new Vec3(17, 0, 11).normalize(), new Vec3(-8, 0, 19).normalize()
    };
    private static final Vec3 BREACH = Vec3.directionFromRotation(-38, -52);
    private final LossaGuardian boss;
    // Bind the current life only. A respawned player can reuse the old entity ID.
    private final Set<Player> divers = Collections.newSetFromMap(new IdentityHashMap<>());
    final Core[] parts;
    private float remaining;
    private int nextTide = 1;
    private int breaker = -1;

    LossaTide(LossaGuardian boss) {
        this.boss = boss;
        parts = new Core[]{new Core(boss)};
    }

    static void current(Player player, LossaGuardian guard) {
        var speed = player.getAttribute(NeoForgeMod.SWIM_SPEED);
        if (speed == null) return;
        if (guard == null || !guard.isAlive() || !guard.participant(player)) {
            if (speed.hasModifier(CURRENT.id())) speed.removeModifier(CURRENT.id());
            return;
        }
        var boost = guard.move() == Move.TIDECALL || guard.move() == Move.BROKEN ? SURGE_SPEED : CURRENT;
        if (!boost.equals(speed.getModifier(CURRENT.id()))) speed.addOrUpdateTransientModifier(boost);
    }

    void enter(Move move) {
        if (move == Move.FLOOD) flood();
        divers.clear();
        if (move == Move.RUPTURE) boss.guardPitch(0);
        if (move != Move.TIDECALL) return;
        if (!boss.breached()) boss.sluice((boss.sluice() + 1) % INLETS.length);
        for (var player : boss.level().players()) {
            if (boss.participant(player) && boss.canAttack(player)) bind(player);
        }
        boss.coreHit(-100);
        remaining = 12;
        breaker = -1;
        // BROKEN or RESET advances the cycle once. Allow one regular combo before the next tide.
        nextTide = boss.cycle + 2;
        positionCore();
    }

    // The fracture is saved separately. Reloading or leaving the arena cannot clear the seal.
    boolean sealed() {
        return boss.breached() && !boss.getPersistentData().getBoolean(CORE_BROKEN);
    }

    boolean due() {
        return sealed() || boss.cycle >= nextTide;
    }

    float opening(DamageSource source, Player attacker) {
        // The break itself is a separate, player-owned impact. The same swing cannot hit the body too.
        if (source.getDirectEntity() == parts[0]) return 1;
        if (attacker.getId() == breaker && boss.coreHit() == boss.level().getGameTime()) return 0;
        return 2; // 3x with the guardian's shared 1.5x opening.
    }

    void bind(Player player) { divers.add(player); }
    boolean bound(Player player) { return divers.contains(player) && boss.vulnerable(player); }

    Vec3 flow() {
        return (boss.breached() ? BREACH : INLETS[boss.sluice()]).reverse();
    }

    Vec3 gate() { return boss.center.getCenter().subtract(flow().scale(19)); }

    Vec3 origin(float partial) { return boss.getPosition(partial).add(0, boss.getBbHeight() * .5, 0); }
    Vec3 shield(float partial) { return origin(partial).subtract(flow().scale(1.35)); }
    Vec3 coreCenter(float partial) { return origin(partial).add(flow().scale(.96)); }

    float flash(float partial) {
        return 1 - Curve.ease(boss.level().getGameTime() - boss.coreHit() + partial, 0, 8);
    }

    static double radius(double downstream) {
        float z = (float) downstream;
        // Stay close to the rim, then give divers room to turn alongside the exposed core.
        return 1.5 + .3 * Curve.ease(z, 0, .85f) + .95 * Curve.ease(z, 0, 3.5f)
                - Curve.ease(z, 4.8f, (float) LENGTH);
    }

    private Vec3 sideAxis() {
        return flow().cross(new Vec3(0, 1, 0)).normalize();
    }

    Vec3 leak(float partial, int side) { return shield(partial).add(sideAxis().scale(side * .76)); }
    Vec3 leakAxis(int side) { return flow().add(sideAxis().scale(.18 * side)).normalize(); }

    static float leakPower(float age) {
        if (age < OPEN) return 0;
        return Curve.hold((age - OPEN) % 40, 4, 14, 21, 30);
    }

    // Positions are relative to the current body center, not the resting point of the altar.
    boolean sheltered(Vec3 offset) {
        double axial = offset.dot(flow());
        double downstream = axial + 1.35;
        if (downstream < 0 || downstream > LENGTH) return false;
        double r = radius(downstream);
        return offset.lengthSqr() - axial * axial <= r * r;
    }

    private boolean hitsLeak(Vec3 offset) {
        var atShield = offset.add(flow().scale(1.35));
        for (int side = -1; side <= 1; side += 2) {
            var delta = atShield.subtract(sideAxis().scale(.76 * side));
            double depth = delta.dot(leakAxis(side));
            if (depth > 0 && depth < 5.6 && delta.lengthSqr() - depth * depth < .36 * .36) return true;
        }
        return false;
    }

    void positionCore() {
        var point = coreCenter(1);
        parts[0].setPos(point.x, point.y - parts[0].getBbHeight() * .5, point.z);
        parts[0].setOldPosAndRot();
    }

    // Move to the gate axis before the water arrives. After the roof gives way the
    // shield slides with the current, carrying its wake and the weak part with it.
    void faceGate(int age, boolean breaking) {
        double slide = boss.breached() && !breaking ? 5.3 * Curve.ease(age, SURGE, 225) : 0;
        var goal = boss.center.getCenter().add(flow().scale(slide));
        var delta = goal.subtract(boss.getBoundingBox().getCenter());
        double speed = Math.min(.95, delta.length() / Math.max(1, BRACE - age));
        boss.setDeltaMovement(delta.normalize().scale(speed));
        boss.heading = flow().reverse();
    }

    void channel(ServerLevel world, int age) {
        faceGate(age, false);
        if (age == BRACE) boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), 1.15f, .78f);
        if (age >= SURGE && (age - SURGE) % SURGE_INTERVAL == 0) {
            boss.audio.at(coreCenter(1), AudioBank.get("boss.guard.shelter"), 1.15f, 1);
        }
        if (age == OPEN) boss.audio.at(coreCenter(1), AudioBank.get("boss.guard.open"), 1.45f, 1);
        if (age >= Move.TIDECALL.ticks - 60 && age % 20 == 0) {
            boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), 1.4f, .78f + (age - 180) / 100f);
        }
        if (age < SURGE) return;
        boolean pulse = age >= OPEN && (age - OPEN) % 40 == 16;
        for (Player player : divers) {
            if (!boss.participant(player) || !boss.canAttack(player)) continue;
            var offset = player.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
            boolean safe = sheltered(offset);
            if (pulse && (!safe || boss.breached() && hitsLeak(offset))) {
                boss.hitPlayer(player, boss.damageSources().mobAttack(boss), 6.75f, BossBalance.Hit.UNBLOCKABLE);
            }
            if (!safe && age % 3 == 0) {
                var motion = player.getKnownMovement();
                var impulse = push(offset, motion);
                if (impulse.lengthSqr() > 0) {
                    player.setDeltaMovement(motion.add(impulse));
                    player.hurtMarked = true;
                }
            }
        }
    }

    Vec3 push(Vec3 offset, Vec3 velocity) {
        if (sheltered(offset)) return Vec3.ZERO;
        // Let swimmers return from downstream and keep full control across the stream.
        var axis = flow();
        double ahead = offset.dot(axis);
        double along = velocity.dot(axis);
        if (along < -.025 || ahead > LENGTH) return Vec3.ZERO;
        double cap = ahead < 0 ? .32 : .12;
        return axis.scale(Math.clamp(cap - along, 0, .085));
    }

    private void flood() {
        var type = boss.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FLOOD);
        var pressure = new DamageSource(type, boss);
        for (var player : divers) {
            if (boss.vulnerable(player)) boss.hitPlayer(player, pressure, FLOOD_DAMAGE, BossBalance.Hit.UNBLOCKABLE);
        }
    }

    // The body box can occlude the core, particularly when diving beneath the pitched shield.
    // Accept a hit on either box from the wake, but never through the front of the shield.
    boolean strikeCore(DamageSource source, float amount, Player player) {
        return strikeCoreAt(source, amount, player, boss.elapsed(0));
    }

    private boolean open(float age) {
        return boss.isAlive() && boss.move() == Move.TIDECALL && age >= OPEN && age < Move.TIDECALL.ticks;
    }

    boolean strikeCoreAt(DamageSource source, float amount, Player player, float age) {
        if (!(boss.level() instanceof ServerLevel) || !open(age) || !(amount > 0)
                || boss.damageLimit() <= 0 || !boss.inside(boss.position()) || boss.isInvulnerableTo(source)) return false;
        var origin = boss.getBoundingBox().getCenter();
        var offset = player.getBoundingBox().getCenter().subtract(origin);
        if (offset.dot(flow()) < .45 || !sheltered(offset)) return false;
        if (source.getDirectEntity() != player && (source.getDirectEntity() == null
                || source.getDirectEntity().getDeltaMovement().dot(flow()) > 0)) return false;
        long now = boss.level().getGameTime();
        if (now - boss.coreHit() < 6) return true;
        boss.coreHit(now);
        remaining -= amount;
        boss.credit(player);
        if (remaining <= 0) {
            if (boss.breached()) boss.getPersistentData().putBoolean(CORE_BROKEN, true);
            breaker = player.getId();
            boss.begin(Move.BROKEN);
            // Close the part first. A normal attributed hit respects the half-health gate, death and loot.
            // 18% x 1.5, less the guard's armour, costs about a quarter. No melee resonance on this hit.
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().thrown(parts[0], player), boss.getMaxHealth() * .18f);
            boss.invulnerableTime = 0;
        } else boss.audio.contact(coreCenter(1), AudioBank.get("boss.guard.hit"));
        return true;
    }

    final class Core extends PartEntity<LossaGuardian> {
        private static final EntityDimensions SIZE = EntityDimensions.scalable(1.32f, 1.32f);

        Core(LossaGuardian parent) {
            super(parent);
            refreshDimensions();
        }

        @Override public EntityDimensions getDimensions(Pose pose) { return SIZE; }

        @Override public boolean isPickable() {
            return open(boss.elapsed(0));
        }

        @Override public boolean hurt(DamageSource source, float amount) {
            return source.getEntity() instanceof Player player && boss.participant(player)
                    && strikeCore(source, amount, player);
        }

        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    }
}
