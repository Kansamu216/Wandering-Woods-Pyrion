package dev.kansamu.pyrion.forge.combat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Loader-local implementation of the mainline boss combat contract.
 *
 * Each registered Forge boss owns one controller. The controller keeps the
 * encounter clock, selects a response from the target's distance and movement,
 * owns telegraph and impact windows, and resolves the damage shape on the
 * server. It intentionally uses vanilla entities and damage sources so it can
 * run without Create, Flywheel, Curios, or a client renderer.
 */
public final class BossCombatController {
    public enum Kind {
        STAG,
        GOLEM,
        EEL,
        MARLIN,
        GUARDIAN
    }

    public enum Move {
        IDLE(0),
        STAG_EVOLVE(54),
        STAG_SWEEP(30),
        STAG_STOMP(54),
        STAG_CHARGE(44),
        STAG_FORK(64),
        STAG_TIDE(104),
        STAG_ECHO(74),
        STAG_REND(84),
        STAG_RENEW(100),
        STAG_RECOVER(28),
        GOLEM_UNSEAL(80),
        GOLEM_PRESS(34),
        GOLEM_GUARD(50),
        GOLEM_INFUSE(80),
        GOLEM_OVERDRIVE(95),
        GOLEM_BACKDRAFT(43),
        GOLEM_SKIM(39),
        GOLEM_CROSS(59),
        GOLEM_VALVE_BREAK(72),
        GOLEM_VOLLEY(44),
        GOLEM_RECOVER(26),
        EEL_COIL(42),
        EEL_DASH(28),
        EEL_CHARGE(60),
        EEL_SHOCK(18),
        EEL_REBOUND(38),
        EEL_ABYSS(82),
        EEL_BITE(18),
        EEL_TIDECALL(80),
        EEL_BROKEN(80),
        EEL_RECOVER(24),
        MARLIN_CRUISE(34),
        MARLIN_AIM(18),
        MARLIN_DASH(24),
        MARLIN_BREACH(52),
        MARLIN_WAVE(46),
        MARLIN_WATER_BLADES(80),
        MARLIN_SPIRAL(64),
        MARLIN_SHORT_VOLLEY(80),
        MARLIN_REPRISE(64),
        MARLIN_RECOVER(24),
        GUARD_SHELL(46),
        GUARD_SWEEP(32),
        GUARD_THROW(44),
        GUARD_TIDE(240),
        GUARD_RUPTURE(86),
        GUARD_TAIL_SWEEP(80),
        GUARD_REPRISE(64),
        GUARD_FLOOD(24),
        GUARD_RECOVER(26),
        EXPOSED(42);

        private final int duration;

        Move(int duration) {
            this.duration = duration;
        }

        public int duration() {
            return duration;
        }
    }

    private static final String MOVE = "PyrionCombatMove";
    private static final String AGE = "PyrionCombatAge";
    private static final String CYCLE = "PyrionCombatCycle";
    private static final String PHASE = "PyrionCombatPhase";
    private static final String MECHANISM = "PyrionCombatMechanism";
    private static final String SHIELD = "PyrionCombatShield";
    private static final String ENRAGED = "PyrionCombatEnraged";
    private static final String RENEWAL_USED = "PyrionCombatRenewalUsed";
    private static final String INFUSION_USED = "PyrionCombatInfusionUsed";
    private static final String TIDE_USED = "PyrionCombatTideUsed";

    private final PyrionBossEntity boss;
    private final Kind kind;
    private final Map<UUID, Long> contactTicks = new HashMap<>();
    private final Map<UUID, Long> mechanismTicks = new HashMap<>();
    private Move move = Move.IDLE;
    private int age;
    private int cycle;
    private int phase;
    private int mechanism;
    private float shield;
    private boolean enraged;
    private boolean vented, grounded, carapaceBroken, coreBroken;

    // ChallengeSite binds and persists trial bosses. Keep free spawns and legacy duels playable.
    boolean trial() {
        return boss.hasArena() && boss.isPersistenceRequired();
    }

    private boolean renewalUsed;
    private boolean infusionUsed;
    private boolean tideUsed;
    private boolean stagEvolved;
    private boolean golemAwakened;
    private boolean golemOverdriveUsed;
    private int noTargetTicks;
    private double previousDistance = -1;
    private int closeTicks;
    private int farTicks;
    private int stationaryTicks;
    private UUID markedTarget;

    public BossCombatController(PyrionBossEntity boss, Kind kind) {
        this.boss = boss;
        this.kind = kind;
        this.shield = initialShield(kind);
    }

    public Kind kind() {
        return kind;
    }

    public Move move() {
        return move;
    }

    public int moveAge() {
        return age;
    }

    public int cycle() {
        return cycle;
    }

    public int phase() {
        return phase;
    }

    public int mechanismProgress() {
        return mechanism;
    }

    public float shield() {
        return shield;
    }

    public boolean enraged() {
        return enraged;
    }

    public void enterDuoEnrage() {
        enraged = true;
    }

    public void clearDuoEnrage() {
        enraged = phase >= 2;
    }

    public boolean isExposed() {
        return move == Move.EXPOSED || move == Move.GOLEM_VALVE_BREAK || move == Move.EEL_BROKEN;
    }

    public boolean shielded() {
        return move == Move.STAG_EVOLVE || move == Move.STAG_RENEW
                || move == Move.GOLEM_UNSEAL || move == Move.GOLEM_INFUSE
                || move == Move.GOLEM_OVERDRIVE || move == Move.EEL_CHARGE
                || move == Move.EEL_TIDECALL || move == Move.GUARD_SHELL
                || move == Move.GUARD_TIDE || move == Move.GUARD_RUPTURE;
    }

    /** Stable hook for the Forge GameTests and scripted encounter spawners. */
    public void forceMoveForTest(Move next) {
        start(next);
    }

    /** Server tick entry used by {@code PyrionBossEntity}. */
    public void tick() {
        if (boss.level().isClientSide || !boss.isAlive()) {
            return;
        }
        updatePhase();
        Player target = selectTarget();
        if (target == null) {
            noTargetTicks++;
            if (move != Move.IDLE && noTargetTicks > 20) {
                finishMove();
            }
            boss.setDeltaMovement(Vec3.ZERO);
            return;
        }
        noTargetTicks = 0;
        if (trial() && !isExposed()) {
            if (kind == Kind.STAG && phase == 1 && !stagEvolved) {
                stagEvolved = true;
                start(Move.STAG_EVOLVE);
            } else if (kind == Kind.STAG && phase == 2 && !renewalUsed) {
                renewalUsed = true;
                start(Move.STAG_RENEW);
            }
        }
        observeTarget(target);
        if (move == Move.IDLE) {
            chooseNext(target);
            return;
        }
        if (isExposed()) {
            boss.setDeltaMovement(Vec3.ZERO);
            emitTelegraph(target, 0x74f4ff, age % 6 == 0);
            age++;
            if (age >= move.duration()) {
                finishMove();
            }
            return;
        }
        runMove(target);
        age++;
        if (age >= move.duration()) {
            finishMove();
        }
    }

    /**
     * Returns the damage that should reach the vanilla entity. A non-positive
     * value means the attack was consumed by a real boss mechanism.
     */
    public float incomingDamage(DamageSource source, float amount) {
        Player attackingPlayer = sourcePlayer(source);
        if (attackingPlayer != null && !boss.isInsideArena(attackingPlayer)) {
            return 0;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        if (boss.level().isClientSide || !boss.isAlive()) return 0;
        if (trial()) return trialDamage(source, attackingPlayer, amount);
        if (amount <= 0) return 0;
        if (move == Move.EXPOSED || move == Move.GOLEM_VALVE_BREAK || move == Move.EEL_BROKEN) {
            return amount * (phase >= 2 ? 2.15F : 1.75F);
        }
        boolean directPlayer = directPlayerAttack(source);
        if (directPlayer && mechanismWindowOpen()) {
            registerMechanismHit((Player) source.getEntity());
            return 0;
        }
        if (kind == Kind.GOLEM && move == Move.GOLEM_GUARD && directPlayer) {
            Player player = (Player) source.getEntity();
            if (!isBehind(player)) {
                return 0;
            }
            registerMechanismHit(player);
            return 0;
        }
        if (kind == Kind.GUARDIAN && move == Move.GUARD_SHELL) {
            if (directPlayer) {
                shield = Math.max(0, shield - Math.max(1, amount * .85F));
                if (shield <= 0) {
                    openExposure();
                }
            }
            return 0;
        }
        if (kind == Kind.STAG && move == Move.STAG_EVOLVE) {
            return 0;
        }
        if (kind == Kind.GOLEM && (move == Move.GOLEM_UNSEAL
                || move == Move.GOLEM_INFUSE || move == Move.GOLEM_OVERDRIVE)) {
            return 0;
        }
        if (kind == Kind.GUARDIAN && move == Move.GUARD_TIDE && age < 48) {
            return 0;
        }
        if (kind == Kind.MARLIN && move == Move.MARLIN_BREACH) {
            return amount * .75F;
        }
        if (kind == Kind.EEL && move == Move.EEL_CHARGE) {
            return 0;
        }
        if (kind == Kind.EEL && move == Move.EEL_TIDECALL && age < 58) {
            return 0;
        }
        if (kind == Kind.STAG && move == Move.STAG_RENEW) {
            return 0;
        }
        // Hold the next threshold until its transition has played. This keeps
        // a high-damage weapon from skipping the authored mechanism window.
        float floor = healthFloor();
        if (floor > 0) {
            float allowed = boss.getHealth() - boss.getMaxHealth() * floor;
            if (allowed <= 0) return 0;
            amount = Math.min(amount, allowed);
        }
        float phaseResistance = phase == 0 ? 1F : phase == 1 ? .82F : .68F;
        return amount * phaseResistance;
    }

    private float trialDamage(DamageSource source, Player player, float amount) {
        if (player == null || !validTarget(player) || player.level() != boss.level()) return 0;
        boolean melee = source.getDirectEntity() == player && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK);
        float max = boss.getMaxHealth();
        if (kind == Kind.STAG && BossTrialHooks.fruit(source)) {
            if (move != Move.STAG_RENEW) return 0;
            openExposure();
            boss.invulnerableTime = 0;
            return max * .30F;
        }
        if (amount <= 0) return 0;
        switch (move) {
            case STAG_EVOLVE, STAG_RENEW, GOLEM_UNSEAL, GOLEM_OVERDRIVE, GUARD_RUPTURE -> { return 0; }
            case GOLEM_INFUSE, GOLEM_GUARD -> {
                boolean infuse = move == Move.GOLEM_INFUSE;
                if (age < (infuse ? 64 : 43) && melee) {
                    if (infuse && amount < 4 || (!infuse || mechanism == 2) && !isBehind(player)) return 0;
                    if (infuse && !counterReady(9)) return 0;
                    if (infuse && ++mechanism < 3) return 0;
                    vented = true;
                    start(Move.EXPOSED);
                    boss.invulnerableTime = 0;
                    return max * .16F + amount * 2.25F;
                }
            }
            case EEL_CHARGE -> {
                // Forge's single hitbox represents the active electrode during charge.
                if (melee && amount >= 2) {
                    boolean second = grounded && !carapaceBroken && boss.getHealth() <= max * .55F;
                    if (second || !grounded) {
                        float floor = second ? 1 : max * .22F;
                        boss.setHealth(Math.min(boss.getHealth(), Math.max(floor,
                                boss.getHealth() - max * (second ? .18F : .22F))));
                    }
                    grounded = true;
                    carapaceBroken |= second;
                    openExposure();
                    boss.invulnerableTime = 0;
                    return 0;
                }
            }
            case GUARD_TIDE -> {
                if (age >= 82 && melee && !isBehind(player)) {
                    if (!counterReady(6)) return 0;
                    shield = Math.max(0, shield - amount);
                    if (shield > 0) return 0;
                    coreBroken |= phase >= 1;
                    openExposure();
                    boss.invulnerableTime = 0;
                    return max * .18F * 1.5F;
                }
            }
            default -> {}
        }
        if (kind == Kind.GUARDIAN && phase >= 1 && !coreBroken) return 0;
        if (move == Move.GUARD_SHELL && age >= 10 && !isBehind(player)) return amount * (phase > 0 ? .32F : .16F);
        if (isExposed()) return amount * switch (kind) {
            case STAG -> phase == 2 ? 2.25F : 1.5F;
            case GOLEM -> move == Move.GOLEM_VALVE_BREAK ? 2.75F : 2.25F;
            case EEL -> 2.5F;
            default -> 1.5F;
        };
        return amount;
    }

    private boolean counterReady(int interval) {
        long now = boss.level().getGameTime();
        Long last = mechanismTicks.get(boss.getUUID());
        if (last != null && now - last < interval) return false;
        mechanismTicks.put(boss.getUUID(), now);
        return true;
    }

    float trialFloor() {
        return boss.getMaxHealth() * switch (kind) {
            case EEL -> !grounded ? .55F : carapaceBroken ? 0 : .22F;
            case GOLEM -> Math.max(healthFloor(), vented ? 0 : .20F);
            case MARLIN -> 0;
            default -> healthFloor();
        };
    }

    public void afterDamage(DamageSource source, float amount, boolean landed) {
        if (!landed || !(source.getEntity() instanceof Player player) || amount <= 0) {
            return;
        }
        if (trial() && (BossTrialHooks.fruit(source) || kind == Kind.GUARDIAN && isExposed() && age == 0))
            boss.invulnerableTime = 0;
        markedTarget = player.getUUID();
        if (isExposed()) {
            boss.setTarget(player);
        }
    }

    public void save(CompoundTag tag) {
        tag.putString(MOVE, move.name());
        tag.putInt(AGE, age);
        tag.putInt(CYCLE, cycle);
        tag.putBoolean("PyrionVented", vented);
        tag.putBoolean("PyrionGrounded", grounded);
        tag.putBoolean("PyrionCarapaceBroken", carapaceBroken);
        tag.putBoolean("PyrionCoreBroken", coreBroken);
        tag.putInt(PHASE, phase);
        tag.putInt(MECHANISM, mechanism);
        tag.putFloat(SHIELD, shield);
        tag.putBoolean(ENRAGED, enraged);
        tag.putBoolean("PyrionCombatStagEvolved", stagEvolved);
        tag.putBoolean("PyrionCombatGolemAwakened", golemAwakened);
        tag.putBoolean("PyrionCombatGolemOverdrive", golemOverdriveUsed);
        tag.putBoolean(RENEWAL_USED, renewalUsed);
        tag.putBoolean(INFUSION_USED, infusionUsed);
        tag.putBoolean(TIDE_USED, tideUsed);
    }

    public void load(CompoundTag tag) {
        cycle = Math.max(0, tag.getInt(CYCLE));
        vented = tag.getBoolean("PyrionVented");
        grounded = tag.getBoolean("PyrionGrounded");
        carapaceBroken = tag.getBoolean("PyrionCarapaceBroken");
        coreBroken = tag.getBoolean("PyrionCoreBroken");
        phase = Mth.clamp(tag.getInt(PHASE), 0, 2);
        mechanism = Math.max(0, tag.getInt(MECHANISM));
        shield = Math.max(0, tag.contains(SHIELD) ? tag.getFloat(SHIELD) : initialShield(kind));
        enraged = tag.getBoolean(ENRAGED);
        stagEvolved = tag.getBoolean("PyrionCombatStagEvolved");
        golemAwakened = tag.getBoolean("PyrionCombatGolemAwakened");
        golemOverdriveUsed = tag.getBoolean("PyrionCombatGolemOverdrive");
        renewalUsed = tag.getBoolean(RENEWAL_USED);
        infusionUsed = tag.getBoolean(INFUSION_USED);
        tideUsed = tag.getBoolean(TIDE_USED);
        try {
            move = Move.valueOf(tag.getString(MOVE));
        } catch (IllegalArgumentException ignored) {
            move = Move.IDLE;
        }
        age = Mth.clamp(tag.getInt(AGE), 0, Math.max(0, move.duration() - 1));
    }

    private void updatePhase() {
        float ratio = boss.getHealth() / boss.getMaxHealth();
        int next = switch (kind) {
            case STAG -> ratio <= .40F ? 2 : ratio <= .60F ? 1 : 0;
            case EEL -> ratio <= .22F ? 2 : ratio <= .55F ? 1 : 0;
            case GOLEM -> ratio <= .33F ? 2 : ratio <= .66F ? 1 : 0;
            default -> ratio <= .50F ? 1 : 0;
        };
        if (next > phase) {
            phase = next;
            if (phase >= 2) {
                enraged = true;
            }
            if (kind == Kind.GUARDIAN && phase >= 1 && !trial()) {
                shield = Math.max(shield, 36F);
            }
        }
    }

    private float healthFloor() {
        return switch (kind) {
            case STAG -> phase == 0 ? .60F : phase == 1 ? .40F : 0F;
            case EEL -> phase == 0 ? .55F : phase == 1 ? .22F : 0F;
            case GOLEM -> phase == 0 ? .66F : phase == 1 ? .33F : 0F;
            case MARLIN, GUARDIAN -> phase == 0 ? .50F : 0F;
        };
    }

    private Player selectTarget() {
        Player current = boss.getTarget() instanceof Player player && validTarget(player) ? player : null;
        if (current != null) {
            return current;
        }
        Player nearest = null;
        double distance = Double.MAX_VALUE;
        for (Player player : boss.level().players()) {
            if (!validTarget(player)) {
                continue;
            }
            double candidate = boss.distanceToSqr(player);
            if (candidate < distance) {
                distance = candidate;
                nearest = player;
            }
        }
        if (nearest != null) {
            boss.setTarget(nearest);
        }
        return nearest;
    }

    private boolean validTarget(Player player) {
        return player.isAlive() && !player.isSpectator() && boss.isInsideArena(player);
    }

    private void observeTarget(Player target) {
        double distance = boss.distanceTo(target);
        if (previousDistance < 0) {
            previousDistance = distance;
        }
        double delta = distance - previousDistance;
        if (distance < 5.5) {
            closeTicks++;
        } else {
            closeTicks = 0;
        }
        if (distance > 9.0) {
            farTicks++;
        } else {
            farTicks = 0;
        }
        if (Math.abs(delta) < .045 && target.getDeltaMovement().horizontalDistanceSqr() < .012) {
            stationaryTicks++;
        } else {
            stationaryTicks = 0;
        }
        previousDistance = distance;
    }

    private void chooseNext(Player target) {
        cycle++;
        mechanism = 0;
        mechanismTicks.clear();
        if (kind == Kind.STAG) {
            if (phase >= 1 && !stagEvolved) {
                stagEvolved = true;
                start(Move.STAG_EVOLVE);
            } else if (phase >= 2 && !renewalUsed) {
                renewalUsed = true;
                start(Move.STAG_RENEW);
            } else if (phase >= 1) {
                switch (cycle % 6) {
                    case 0 -> start(Move.STAG_FORK);
                    case 1 -> start(boss.distanceTo(target) <= 11 ? Move.STAG_TIDE : Move.STAG_CHARGE);
                    case 2 -> start(Move.STAG_ECHO);
                    case 3 -> start(Move.STAG_FORK);
                    case 4 -> start(Move.STAG_CHARGE);
                    default -> start(Move.STAG_STOMP);
                }
            } else if (closeTicks >= 8 || boss.distanceTo(target) < 5.2) {
                start(Move.STAG_SWEEP);
            } else if (farTicks >= 5) {
                start(Move.STAG_CHARGE);
            } else {
                start(Move.STAG_STOMP);
            }
            return;
        }
        if (kind == Kind.GOLEM) {
            if (!golemAwakened && cycle == 1) {
                golemAwakened = true;
                start(Move.GOLEM_UNSEAL);
            } else if ((!infusionUsed && phase >= 1) || (trial() && !vented && boss.getHealth() <= trialFloor() && phase == 2)) {
                infusionUsed = true;
                start(Move.GOLEM_INFUSE);
            } else if (phase >= 2 && !golemOverdriveUsed) {
                golemOverdriveUsed = true;
                start(Move.GOLEM_OVERDRIVE);
            } else if (phase > 0 && cycle % 3 == 0) {
                start(Move.GOLEM_GUARD);
            } else if (phase > 0 && cycle % 4 == 1) {
                start(Move.GOLEM_CROSS);
            } else if (farTicks >= 6 || boss.distanceTo(target) > 8) {
                start(cycle % 2 == 0 ? Move.GOLEM_VOLLEY : Move.GOLEM_SKIM);
            } else {
                start(cycle % 3 == 0 ? Move.GOLEM_BACKDRAFT : Move.GOLEM_PRESS);
            }
            return;
        }
        if (kind == Kind.EEL) {
            if (cycle % 4 == 0 || stationaryTicks >= 10 || trial() && boss.getHealth() <= trialFloor()) {
                start(Move.EEL_CHARGE);
            } else if (phase >= 1 && cycle % 5 == 1) {
                start(Move.EEL_TIDECALL);
            } else if (phase >= 1 && farTicks >= 5) {
                start(Move.EEL_ABYSS);
            } else if (farTicks >= 6) {
                start(Move.EEL_COIL);
            } else if (closeTicks >= 6) {
                start(cycle % 2 == 0 ? Move.EEL_BITE : Move.EEL_DASH);
            } else {
                start(Move.EEL_REBOUND);
            }
            return;
        }
        if (kind == Kind.MARLIN) {
            if (enraged && cycle % 2 == 0) {
                start(Move.MARLIN_WATER_BLADES);
            } else if (phase >= 1 && cycle % 4 == 0) {
                start(Move.MARLIN_WATER_BLADES);
            } else if (phase >= 1 && cycle % 3 == 0) {
                start(Move.MARLIN_WAVE);
            } else if (phase >= 1 && cycle % 3 == 1) {
                start(Move.MARLIN_SPIRAL);
            } else if (target.getY() > boss.getY() + 2 && cycle % 2 == 0) {
                start(Move.MARLIN_BREACH);
            } else if (farTicks >= 5) {
                start(cycle % 2 == 0 ? Move.MARLIN_SHORT_VOLLEY : Move.MARLIN_AIM);
            } else {
                start(cycle % 3 == 0 ? Move.MARLIN_REPRISE : Move.MARLIN_DASH);
            }
            return;
        }
        if (trial() && phase >= 1 && !coreBroken) {
            start(Move.GUARD_TIDE);
        } else if (enraged && cycle % 2 == 0) {
            start(Move.GUARD_RUPTURE);
        } else if (!tideUsed && (phase >= 1 || cycle % 4 == 0)) {
            tideUsed = true;
            start(Move.GUARD_TIDE);
        } else if (phase >= 1 && cycle % 4 == 1) {
            start(Move.GUARD_RUPTURE);
        } else if (phase >= 1 && cycle % 4 == 2) {
            start(Move.GUARD_TAIL_SWEEP);
        } else if (shield <= 1 || cycle % 3 == 0) {
            shield = Math.max(shield, 72F);
            start(Move.GUARD_SHELL);
        } else if (farTicks >= 5) {
            start(Move.GUARD_THROW);
        } else {
            start(cycle % 2 == 0 ? Move.GUARD_REPRISE : Move.GUARD_SWEEP);
        }
    }

    private void start(Move next) {
        move = next;
        if (next == Move.GUARD_TIDE && trial()) shield = 12;
        age = 0;
        mechanism = 0;
        mechanismTicks.clear();
        boss.getNavigation().stop();
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(null, telegraphColor(next), true);
    }

    private void runMove(Player target) {
        switch (move) {
            case STAG_EVOLVE -> runStagEvolve(target);
            case STAG_SWEEP -> runStagSweep(target);
            case STAG_STOMP -> runStagStomp(target);
            case STAG_CHARGE -> runStagCharge(target);
            case STAG_FORK -> runStagFork(target);
            case STAG_TIDE -> runStagTide(target);
            case STAG_ECHO -> runStagEcho(target);
            case STAG_REND -> runStagRend(target);
            case STAG_RENEW -> runStagRenew(target);
            case STAG_RECOVER -> steerLand(target, 0.12D);
            case GOLEM_UNSEAL -> runGolemUnseal(target);
            case GOLEM_PRESS -> runGolemPress(target);
            case GOLEM_GUARD -> runGolemGuard(target);
            case GOLEM_INFUSE -> runGolemInfuse(target);
            case GOLEM_OVERDRIVE -> runGolemOverdrive(target);
            case GOLEM_BACKDRAFT -> runGolemBackdraft(target);
            case GOLEM_SKIM -> runGolemSkim(target);
            case GOLEM_CROSS -> runGolemCross(target);
            case GOLEM_VALVE_BREAK -> runGolemValveBreak(target);
            case GOLEM_VOLLEY -> runGolemVolley(target);
            case GOLEM_RECOVER -> steerLand(target, .1D);
            case EEL_COIL -> runEelCoil(target);
            case EEL_DASH -> runEelDash(target);
            case EEL_CHARGE -> runEelCharge(target);
            case EEL_SHOCK -> runEelShock(target);
            case EEL_REBOUND -> runEelRebound(target);
            case EEL_ABYSS -> runEelAbyss(target);
            case EEL_BITE -> runEelBite(target);
            case EEL_TIDECALL -> runEelTidecall(target);
            case EEL_BROKEN -> runEelBroken(target);
            case EEL_RECOVER -> runEelRecover(target);
            case MARLIN_CRUISE -> runMarlinCruise(target);
            case MARLIN_AIM -> runMarlinAim(target);
            case MARLIN_DASH -> runMarlinDash(target);
            case MARLIN_BREACH -> runMarlinBreach(target);
            case MARLIN_WAVE -> runMarlinWave(target);
            case MARLIN_WATER_BLADES -> runMarlinWaterBlades(target);
            case MARLIN_SPIRAL -> runMarlinSpiral(target);
            case MARLIN_SHORT_VOLLEY -> runMarlinShortVolley(target);
            case MARLIN_REPRISE -> runMarlinReprise(target);
            case MARLIN_RECOVER -> runMarlinRecover(target);
            case GUARD_SHELL -> runGuardShell(target);
            case GUARD_SWEEP -> runGuardSweep(target);
            case GUARD_THROW -> runGuardThrow(target);
            case GUARD_TIDE -> runGuardTide(target);
            case GUARD_RUPTURE -> runGuardRupture(target);
            case GUARD_TAIL_SWEEP -> runGuardTailSweep(target);
            case GUARD_REPRISE -> runGuardReprise(target);
            case GUARD_FLOOD -> runGuardFlood(target);
            case GUARD_RECOVER -> runGuardRecover(target);
            default -> boss.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void runStagEvolve(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0x91db74, age % 6 == 0);
        if (age == 35) {
            damageRadius(target, 5.0, 15 + phase * 2, .45, 8, 1.2);
            ringParticles(5.0, 0x91db74);
        }
    }

    private void runStagSweep(Player target) {
        steerLand(target, .18D);
        if (age == 12 || age == 20) {
            damageArc(target, 4.8, .75, 11 + phase * 2, .45, 7, 1.2);
        }
        if (age == 24) {
            damageRadius(target, 2.4, 7 + phase, .35, 8, 1.0);
        }
        emitTelegraph(target, 0xd8784e, age == 8 || age == 17);
    }

    private void runStagStomp(Player target) {
        steerLand(target, .08D);
        if (age == 20 || age == 37) {
            damageRadius(target, 4.2 + phase * .8, 12 + phase * 2, .7, 9, 1.35);
            ringParticles(4.2 + phase * .8, 0xd9a34f);
        }
        if (age == 28) {
            damageLine(target, facingTo(target), 9.0, 1.0, 8 + phase, .25, 8, 1.1);
        }
        emitTelegraph(target, 0xd9a34f, age == 10 || age == 28);
    }

    private void runStagCharge(Player target) {
        Vec3 heading = facingTo(target);
        moveInDirection(heading, age < 8 ? .12 : .52, false);
        if (age == 23) {
            damageLine(target, heading, 8.0, 1.35, 15 + phase * 2, .9, 8, 1.45);
        }
        emitTelegraph(target, 0xc88945, age == 6 || age == 19);
    }

    private void runStagFork(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 28 || age == 42 || age == 56) {
            damageLine(target, facingTo(target), 10.0, 1.0, 13 + phase * 2, .6, 8, 1.2);
            ringParticles(3.0 + (age - 28) * .08, 0x8dbd6a);
        }
        emitTelegraph(target, 0x8dbd6a, age % 8 == 0);
    }

    private void runStagTide(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        double radius = Math.max(3.5, 16.0 - Math.max(0, age - 42) * .5);
        if (age >= 42 && age <= 68) {
            damageRadius(target, radius, 16 + phase * 3, .7, 8, 1.35);
            if (age % 6 == 0) ringParticles(radius, 0x6fbf8b);
        }
        emitTelegraph(target, 0x6fbf8b, age % 8 == 0);
    }

    private void runStagEcho(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 22 || age == 50) {
            damageRadius(target, 4.5 + phase * .6, 14 + phase * 2, .7, 8, 1.3);
            ringParticles(4.5 + phase * .6, 0x91db74);
        }
        emitTelegraph(target, 0x91db74, age == 12 || age == 40);
    }

    private void runStagRend(Player target) {
        Vec3 heading = facingTo(target);
        if (age < 20) {
            moveInDirection(heading, .36, false);
        } else if (age == 48) {
            damageRadius(target, 6.25, 17 + phase * 3, 1.0, 8, 1.6);
            ringParticles(6.25, 0x9b6d45);
        }
        emitTelegraph(target, 0x9b6d45, age == 14 || age == 42);
    }

    private void runStagRenew(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0x91db74, age % 8 == 0);
        if (age == 20 || age == 40) {
            damageRadius(target, 3.2 + phase, 8 + phase * 2, .25, 10, 1.0);
        }
        if (age == (trial() ? 99 : 68)) {
            if (mechanism < 3) {
                boss.heal(boss.getMaxHealth() * .24F);
                openRecoveryStomp();
            } else {
                openExposure();
            }
        }
    }

    private void runGolemPress(Player target) {
        steerLand(target, .2D);
        if (age == 12 || age == 24) {
            damageLine(target, facingTo(target), 5.5, 1.4, 14 + phase * 2, .65, 7, 1.25);
            ringParticles(2.0, 0xe98d43);
        }
        emitTelegraph(target, 0xf1a15b, age == 7 || age == 19);
    }

    private void runGolemUnseal(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 18 || age == 36 || age == 54) {
            damageRadius(target, 4.5, 12 + phase * 3, .65, 8, 1.25);
            ringParticles(4.5, 0xff7548);
        }
        if (age == 64 && mechanism < 3) {
            boss.heal(28F);
        }
        emitTelegraph(target, 0xff7548, age % 6 == 0);
    }

    private void runGolemGuard(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0xf4c16d, age % 7 == 0);
        if (age == 22 || age == 36) {
            damageArc(target, 4.5, .95, 15 + phase * 2, .7, 8, 1.4);
        }
        if (age == move.duration() - 1 && mechanism < 3) {
            damageRadius(target, 3.2, 12 + phase * 2, .4, 9, 1.2);
        }
    }

    private void runGolemInfuse(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0xff5d39, age % 6 == 0);
        if (age == 14 || age == 28 || age == 42) {
            damageRadius(target, 4.0, 10 + phase * 3, .55, 8, 1.25);
            ringParticles(4.0, 0xf15b38);
        }
        if (age == 64 && mechanism < 3) {
            boss.heal(36F);
        }
    }

    private void runGolemOverdrive(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 18 || age == 35 || age == 52) {
            damageArc(target, 5.8, .85, 16 + phase * 3, .8, 8, 1.45);
        }
        if (age == 70) {
            damageRadius(target, 6.5, 20 + phase * 3, 1.0, 8, 1.6);
            ringParticles(6.5, 0xff5a39);
        }
        emitTelegraph(target, 0xff5a39, age % 6 == 0);
    }

    private void runGolemBackdraft(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 19) {
            damageRadius(target, 5.25, 15 + phase * 2, .8, 8, 1.35);
        }
        if (age == 31) {
            damageLine(target, facingTo(target).scale(-1), 5.5, 1.5, 13 + phase * 2, .7, 8, 1.25);
        }
        emitTelegraph(target, 0xf0a34b, age == 10 || age == 27);
    }

    private void runGolemSkim(Player target) {
        orbit(target, 5.0, .3, boss.getId() % 2 == 0 ? 1 : -1, false);
        if (age == 16 || age == 28) {
            damageArc(target, 5.4, .75, 12 + phase * 2, .55, 8, 1.25);
        }
        emitTelegraph(target, 0xf2c061, age == 9 || age == 23);
    }

    private void runGolemCross(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 18 || age == 34) {
            damageArc(target, 5.6, .72, 15 + phase * 2, .7, 8, 1.35);
        }
        if (age == 43) {
            damageLine(target, facingTo(target), 8.5, 1.1, 12 + phase * 2, .5, 8, 1.25);
        }
        emitTelegraph(target, 0xf2b34f, age == 8 || age == 26 || age == 40);
    }

    private void runGolemValveBreak(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 16 || age == 34 || age == 52) {
            damageRadius(target, 4.2, 13 + phase * 3, .55, 8, 1.25);
        }
        emitTelegraph(target, 0xff9b55, age % 6 == 0);
    }

    private void runGolemVolley(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 16 || age == 28) {
            damageArc(target, 9.0, .52, 9 + phase * 2, .3, 8, 1.05);
        }
        emitTelegraph(target, 0xe8b04f, age == 9 || age == 22);
    }

    private void runEelCoil(Player target) {
        orbit(target, 5.5, .2D, boss.getId() % 2 == 0 ? 1 : -1, true);
        if (age == 24) {
            damageRadius(target, 3.6, 9 + phase * 2, .35, 8, 1.1);
        }
        emitTelegraph(target, 0x42c9ef, age == 18 || age == 30);
    }

    private void runEelDash(Player target) {
        Vec3 heading = facingTo(target);
        moveInDirection(heading, age < 8 ? .12 : .62, true);
        if (age == 10 || age == 17) {
            damageLine(target, heading, 6.5, 1.25, 13 + phase * 3, .55, 7, 1.3);
        }
        emitTelegraph(target, 0x5ce8ff, age == 5 || age == 14);
    }

    private void runEelCharge(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0x9d7cff, age % 6 == 0);
        // The full channel is part of the counter. A successful mechanism hit
        // opens EXPOSED, otherwise the discharge starts at finishMove().
    }

    private void runEelShock(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 4 || age == 11) {
            damageRadius(target, 6.0, 16 + phase * 4, .8, 8, 1.4);
            ringParticles(6.0, 0xb68cff);
        }
        emitTelegraph(target, 0xb68cff, age % 4 == 0);
    }

    private void runEelRebound(Player target) {
        orbit(target, 7.0, .28D, -1, true);
        if (age == 18) {
            damageArc(target, 8.0, .65, 10 + phase * 2, .45, 7, 1.15);
        }
        emitTelegraph(target, 0x53b9e7, age == 12 || age == 25);
    }

    private void runEelAbyss(Player target) {
        orbit(target, 9.0, .34D, boss.getId() % 2 == 0 ? 1 : -1, true);
        if (age == 28 || age == 52 || age == 70) {
            damageRadius(target, 4.4, 14 + phase * 3, .7, 8, 1.35);
            ringParticles(4.4, 0x476cff);
        }
        emitTelegraph(target, 0x476cff, age == 12 || age == 40 || age == 64);
    }

    private void runEelBite(Player target) {
        Vec3 heading = facingTo(target);
        moveInDirection(heading, age < 5 ? .1 : .7, true);
        if (age == 9) {
            damageLine(target, heading, 5.8, 1.2, 18 + phase * 3, .75, 7, 1.45);
        }
        emitTelegraph(target, 0x62d8f0, age == 3 || age == 7);
    }

    private void runEelTidecall(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 20 || age == 38 || age == 56) {
            damageRadius(target, 5.0 + age * .04, 18 + phase * 4, .9, 8, 1.5);
            ringParticles(5.0 + age * .04, 0x9a7cff);
        }
        emitTelegraph(target, 0x9a7cff, age % 8 == 0);
    }

    private void runEelBroken(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 24 || age == 48) {
            damageRadius(target, 4.0, 10 + phase * 2, .45, 8, 1.15);
        }
        emitTelegraph(target, 0x79a9ff, age % 7 == 0);
    }

    private void runEelRecover(Player target) {
        orbit(target, 6.0, .1D, 1, true);
    }

    private void runMarlinCruise(Player target) {
        orbit(target, 6.0, .18D, boss.getId() % 2 == 0 ? 1 : -1, true);
        emitTelegraph(target, 0x5ee9f5, age == 10 || age == 24);
    }

    private void runMarlinAim(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0x83edff, age % 5 == 0);
        if (age == 12) {
            damageLine(target, facingTo(target), 14.0, 1.0, 12 + phase * 2, .4, 7, 1.2);
        }
    }

    private void runMarlinDash(Player target) {
        Vec3 heading = facingTo(target);
        moveInDirection(heading, age < 7 ? .1 : .56, true);
        if (age == 9 || age == 16) {
            damageLine(target, heading, 5.5, 1.1, 12 + phase * 2, .5, 7, 1.3);
        }
        emitTelegraph(target, 0x61e7f2, age == 5 || age == 14);
    }

    private void runMarlinBreach(Player target) {
        double t = Mth.clamp(age / (double) move.duration(), 0, 1);
        Vec3 center = target.position().add(0, 0.4, 0);
        Vec3 side = new Vec3(-facingTo(target).z, 0, facingTo(target).x);
        Vec3 goal = center.add(side.scale(4.0)).add(0, 4.5 * Math.sin(t * Math.PI), 0);
        moveToward(goal, .8, true);
        if (age == 24 || age == 37) {
            damageRadius(target, 3.8, 13 + phase * 3, .65, 8, 1.25);
            ringParticles(3.8, 0x8fefff);
        }
        emitTelegraph(target, 0x8fefff, age == 12 || age == 30);
    }

    private void runMarlinWave(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 14 || age == 29) {
            damageRadius(target, 4.5 + age * .08, 14 + phase * 3, .8, 9, 1.35);
            ringParticles(4.5 + age * .08, 0x62dff2);
        }
        emitTelegraph(target, 0x62dff2, age % 6 == 0);
    }

    private void runMarlinWaterBlades(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        Vec3 forward = facingTo(target);
        if (age == 18 || age == 32 || age == 46 || age == 60) {
            damageLine(target, rotateHorizontal(forward, age % 2 == 0 ? .24 : -.24), 14.0, 1.15,
                    12 + phase * 3, .35, 7, 1.2);
        }
        emitTelegraph(target, 0x70e8ff, age % 8 == 0);
    }

    private void runMarlinSpiral(Player target) {
        orbit(target, 6.5, .34D, boss.getId() % 2 == 0 ? 1 : -1, true);
        if (age == 18 || age == 34 || age == 50) {
            damageArc(target, 7.0, .72, 13 + phase * 3, .55, 7, 1.2);
        }
        emitTelegraph(target, 0x60d9f2, age == 10 || age == 27 || age == 43);
    }

    private void runMarlinShortVolley(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        Vec3 forward = facingTo(target);
        if (age == 16 || age == 34 || age == 52) {
            damageLine(target, forward, 12.0, 1.0, 10 + phase * 2, .3, 7, 1.1);
        }
        emitTelegraph(target, 0x8cefff, age == 8 || age == 26 || age == 44);
    }

    private void runMarlinReprise(Player target) {
        orbit(target, 5.5, .26D, -1, true);
        if (age == 14 || age == 28 || age == 42) {
            damageRadius(target, 3.6, 11 + phase * 2, .45, 7, 1.1);
        }
        emitTelegraph(target, 0x59d4e8, age == 8 || age == 22 || age == 36);
    }

    private void runMarlinRecover(Player target) {
        orbit(target, 7.0, .12D, -1, true);
    }

    private void runGuardShell(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(target, 0x6ed7e8, age % 6 == 0);
        if (age == 22 || age == 37) {
            damageRadius(target, 3.0, 10 + phase * 2, .35, 8, 1.15);
        }
    }

    private void runGuardSweep(Player target) {
        steerLand(target, .14D);
        if (age == 12 || age == 21) {
            damageArc(target, 5.3, .85, 13 + phase * 2, .5, 7, 1.25);
        }
        emitTelegraph(target, 0x61d6e5, age == 7 || age == 16);
    }

    private void runGuardThrow(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        Vec3 heading = facingTo(target);
        if (age == 18 || age == 30) {
            damageLine(target, heading, 11.0, 1.35, 12 + phase * 2, .45, 8, 1.2);
        }
        emitTelegraph(target, 0x66dce7, age == 10 || age == 23);
    }

    private void runGuardTide(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 20 || age == 38 || age == 56) {
            damageRadius(target, 5.0 + age * .045, 15 + phase * 3, .8, 9, 1.35);
            ringParticles(5.0 + age * .045, 0x5fd9ef);
        }
        emitTelegraph(target, 0x78e2ef, age % 8 == 0);
    }

    private void runGuardRupture(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 24 || age == 46 || age == 68) {
            damageRadius(target, 5.2 + age * .03, 17 + phase * 3, .85, 8, 1.45);
            ringParticles(5.2 + age * .03, 0x65d8e8);
        }
        emitTelegraph(target, 0x65d8e8, age % 8 == 0);
    }

    private void runGuardTailSweep(Player target) {
        orbit(target, 4.8, .22D, -1, true);
        if (age == 24 || age == 48) {
            damageArc(target, 6.0, .9, 16 + phase * 3, .75, 8, 1.4);
        }
        emitTelegraph(target, 0x5bcfe3, age == 14 || age == 38);
    }

    private void runGuardReprise(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 12 || age == 28 || age == 44) {
            damageArc(target, 5.4, .8, 13 + phase * 2, .55, 7, 1.25);
        }
        emitTelegraph(target, 0x6ed7e8, age == 7 || age == 23 || age == 39);
    }

    private void runGuardFlood(Player target) {
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == 6 || age == 14 || age == 22) {
            damageRadius(target, 5.0, 14 + phase * 3, .7, 7, 1.35);
        }
        emitTelegraph(target, 0x78e2ef, age % 4 == 0);
    }

    private void runGuardRecover(Player target) {
        steerLand(target, .08D);
    }

    private boolean mechanismWindowOpen() {
        return kind == Kind.STAG && move == Move.STAG_RENEW
                || kind == Kind.EEL && (move == Move.EEL_CHARGE || move == Move.EEL_TIDECALL)
                || kind == Kind.GOLEM && (move == Move.GOLEM_UNSEAL
                || move == Move.GOLEM_INFUSE || move == Move.GOLEM_OVERDRIVE)
                || kind == Kind.GUARDIAN && move == Move.GUARD_RUPTURE;
    }

    private void registerMechanismHit(Player player) {
        long now = boss.level().getGameTime();
        Long previous = mechanismTicks.get(player.getUUID());
        if (previous != null && now - previous < 5) {
            return;
        }
        mechanismTicks.put(player.getUUID(), now);
        mechanism++;
        boss.level().broadcastEntityEvent(boss, (byte) 4);
        if (mechanism >= 3) {
            openExposure();
        }
    }

    private void openExposure() {
        move = kind == Kind.GOLEM ? Move.GOLEM_VALVE_BREAK
                : kind == Kind.EEL ? Move.EEL_BROKEN : Move.EXPOSED;
        age = 0;
        mechanism = 3;
        mechanismTicks.clear();
        boss.setDeltaMovement(Vec3.ZERO);
        emitTelegraph(null, 0x9effb7, true);
    }

    private void openRecoveryStomp() {
        move = Move.STAG_STOMP;
        age = 0;
        mechanism = 0;
        emitTelegraph(null, 0xd95b54, true);
    }

    private void finishMove() {
        if (move == Move.EEL_CHARGE) {
            start(Move.EEL_SHOCK);
            return;
        }
        if (move == Move.GOLEM_OVERDRIVE && mechanism >= 3) {
            start(Move.GOLEM_VALVE_BREAK);
            return;
        }
        if (move == Move.EEL_TIDECALL && mechanism >= 3) {
            start(Move.EEL_BROKEN);
            return;
        }
        if (isExposed()) {
            switch (kind) {
                case STAG -> move = Move.STAG_RECOVER;
                case GOLEM -> move = Move.GOLEM_RECOVER;
                case EEL -> move = Move.EEL_RECOVER;
                case MARLIN -> move = Move.MARLIN_RECOVER;
                case GUARDIAN -> move = Move.GUARD_RECOVER;
            }
        } else {
            move = Move.IDLE;
        }
        age = 0;
        mechanism = 0;
        mechanismTicks.clear();
        contactTicks.clear();
        boss.setDeltaMovement(Vec3.ZERO);
    }

    private boolean directPlayerAttack(DamageSource source) {
        if (!(source.getEntity() instanceof Player player)) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        return direct == null || direct == player;
    }

    private Player sourcePlayer(DamageSource source) {
        if (source.getEntity() instanceof Player player) {
            return player;
        }
        return source.getDirectEntity() instanceof Player player ? player : null;
    }

    private boolean isBehind(Player player) {
        Vec3 toPlayer = player.position().subtract(boss.position()).normalize();
        Vec3 forward = Vec3.directionFromRotation(0, boss.getYRot());
        return toPlayer.dot(forward) < -.25;
    }

    private void steerLand(Player target, double speed) {
        Vec3 targetPoint = target.position();
        Vec3 delta = targetPoint.subtract(boss.position());
        delta = new Vec3(delta.x, 0, delta.z);
        moveToward(boss.position().add(delta), speed, false);
    }

    private void orbit(Player target, double radius, double speed, int direction, boolean aquatic) {
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 radial = boss.position().subtract(center);
        radial = new Vec3(radial.x, aquatic ? radial.y * .25 : 0, radial.z);
        if (radial.lengthSqr() < .1) {
            radial = Vec3.directionFromRotation(0, boss.getYRot());
        } else {
            radial = radial.normalize();
        }
        Vec3 tangent = new Vec3(-radial.z, 0, radial.x).scale(direction);
        Vec3 goal = center.add(radial.scale(radius)).add(tangent.scale(Math.min(radius * .55, 3.0)));
        if (aquatic) {
            goal = goal.add(0, .7 * Math.sin((age + cycle * 11) * .13), 0);
        }
        moveToward(goal, speed, aquatic);
    }

    private void moveInDirection(Vec3 direction, double speed, boolean aquatic) {
        Vec3 delta = direction.normalize().scale(speed);
        if (!aquatic) {
            delta = new Vec3(delta.x, boss.getDeltaMovement().y, delta.z);
        }
        boss.getNavigation().stop();
        boss.setDeltaMovement(delta);
        face(direction);
    }

    private void moveToward(Vec3 goal, double speed, boolean aquatic) {
        Vec3 delta = goal.subtract(boss.position());
        if (!aquatic) {
            delta = new Vec3(delta.x, 0, delta.z);
        }
        if (delta.lengthSqr() > .0001) {
            Vec3 step = delta.normalize().scale(Math.min(speed, delta.length()));
            if (!aquatic) {
                step = new Vec3(step.x, boss.getDeltaMovement().y, step.z);
            }
            boss.setDeltaMovement(step);
            face(delta);
        } else {
            boss.setDeltaMovement(Vec3.ZERO);
        }
        boss.getNavigation().stop();
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr() > .0001) {
            float yaw = (float) (-Math.atan2(direction.x, direction.z) * 180 / Math.PI);
            boss.setYRot(Mth.approachDegrees(boss.getYRot(), yaw, 16));
            boss.setYHeadRot(boss.getYRot());
        }
        if (direction.lengthSqr() > .0001 && (kind == Kind.EEL || kind == Kind.MARLIN)) {
            float pitch = (float) (-Math.atan2(direction.y, direction.horizontalDistance()) * 180 / Math.PI);
            boss.setXRot(Mth.approachDegrees(boss.getXRot(), pitch, 12));
        }
    }

    private Vec3 rotateHorizontal(Vec3 direction, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(direction.x * cos - direction.z * sin, direction.y,
                direction.x * sin + direction.z * cos).normalize();
    }

    private Vec3 facingTo(LivingEntity target) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
        return delta.lengthSqr() < .001 ? Vec3.directionFromRotation(0, boss.getYRot()) : delta.normalize();
    }

    private void damageRadius(Player target, double radius, float damage, double knockback, int interval, double strength) {
        long now = boss.level().getGameTime();
        AABB box = boss.getBoundingBox().inflate(radius, 2.5, radius);
        if (validTarget(target)) {
            Vec3 delta = target.position().subtract(boss.position());
            if (delta.horizontalDistanceSqr() <= radius * radius && Math.abs(delta.y) <= 3.0) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
        for (Player player : boss.level().getEntitiesOfClass(Player.class, box, this::validTarget)) {
            if (player == target) {
                continue;
            }
            Vec3 delta = player.position().subtract(boss.position());
            if (delta.horizontalDistanceSqr() > radius * radius || Math.abs(delta.y) > 3.0) {
                continue;
            }
            damagePlayer(player, damage, knockback, interval, strength, now);
        }
        if (validTarget(target)) {
            Vec3 delta = target.position().subtract(boss.position());
            if (delta.horizontalDistanceSqr() <= radius * radius && Math.abs(delta.y) <= 3.0) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
    }

    private void damageArc(Player target, double reach, double halfAngle, float damage, double knockback, int interval, double strength) {
        Vec3 forward = facingTo(target);
        long now = boss.level().getGameTime();
        if (validTarget(target)) {
            Vec3 delta = target.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
            if (delta.length() <= reach && delta.normalize().dot(forward) >= Math.cos(halfAngle)) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
        for (Player player : boss.level().getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(reach, 2.5, reach), this::validTarget)) {
            if (player == target) {
                continue;
            }
            Vec3 delta = player.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
            if (delta.length() > reach || delta.normalize().dot(forward) < Math.cos(halfAngle)) {
                continue;
            }
            damagePlayer(player, damage, knockback, interval, strength, now);
        }
        if (validTarget(target)) {
            Vec3 delta = target.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
            if (delta.length() <= reach && delta.normalize().dot(forward) >= Math.cos(halfAngle)) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
    }

    private void damageLine(Player target, Vec3 forward, double length, double width, float damage, double knockback, int interval, double strength) {
        long now = boss.level().getGameTime();
        Vec3 origin = boss.getBoundingBox().getCenter();
        if (validTarget(target)) {
            Vec3 delta = target.getBoundingBox().getCenter().subtract(origin);
            double along = delta.dot(forward);
            Vec3 side = delta.subtract(forward.scale(along));
            if (along >= 0 && along <= length && side.length() <= width) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
        for (Player player : boss.level().getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(length, 2.5, length), this::validTarget)) {
            if (player == target) {
                continue;
            }
            Vec3 delta = player.getBoundingBox().getCenter().subtract(origin);
            double along = delta.dot(forward);
            Vec3 side = delta.subtract(forward.scale(along));
            if (along < 0 || along > length || side.length() > width) {
                continue;
            }
            damagePlayer(player, damage, knockback, interval, strength, now);
        }
        if (validTarget(target)) {
            Vec3 delta = target.getBoundingBox().getCenter().subtract(origin);
            double along = delta.dot(forward);
            Vec3 side = delta.subtract(forward.scale(along));
            if (along >= 0 && along <= length && side.length() <= width) {
                damagePlayer(target, damage, knockback, interval, strength, now);
            }
        }
    }

    private void damagePlayer(Player player, float damage, double knockback, int interval, double strength, long now) {
        Long previous = contactTicks.get(player.getUUID());
        if (previous != null && now - previous < interval) {
            return;
        }
        contactTicks.put(player.getUUID(), now);
        if (player.hurt(boss.damageSources().mobAttack(boss), damage)) {
            player.knockback(strength, boss.getX() - player.getX(), boss.getZ() - player.getZ());
        }
    }

    private void emitTelegraph(Player target, int color, boolean pulse) {
        BossFxDispatcher.emitTelegraph(boss, kind, target, color, pulse);
    }

    private void ringParticles(double radius, int color) {
        BossFxDispatcher.ring(boss, kind, radius, color);
    }

    private int telegraphColor(Move next) {
        if (next.name().startsWith("STAG")) return 0xd9a34f;
        if (next.name().startsWith("GOLEM")) return 0xf08c46;
        if (next.name().startsWith("EEL")) return 0x9d7cff;
        return next.name().startsWith("MARLIN") ? 0x6fe7f2 : 0x69dce8;
    }

    private float initialShield(Kind kind) {
        return kind == Kind.GUARDIAN ? 72F : 0F;
    }
}
