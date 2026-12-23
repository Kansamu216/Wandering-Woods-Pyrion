package dev.kansamu.pyrion;

import dev.kansamu.boss.Combo;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Encounter;
import java.util.Comparator;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.world.entity.player.Player;

/** One meter per encounter. Channel interruption continues to use Encounter.pressure(). */
final class BossBalance {
    enum Hit { NORMAL, HEAVY, UNBLOCKABLE }

    // Let an incoming parry stop this sample before the sweep reaches unguarded players.
    static final Comparator<Player> DEFENDERS_FIRST = Comparator.comparingInt(player ->
            player.getUseItem().getItem() instanceof PyrionShield ? player.getTicksUsingItem() : Integer.MAX_VALUE);
    static final int LIMIT = 3;
    private static final int FIRST_DECAY = 100;
    private static final int DECAY_INTERVAL = 40;

    private final Encounter<?> fight;
    private final IntConsumer react;
    private final Consumer<Player> onParry;
    private int points;
    private long lastParry;
    private Encounter.Frame<?> contactFrame;
    private UUID defender;
    private int pulse = -1;
    private int credited;

    BossBalance(Encounter<?> fight, IntConsumer react) {
        this(fight, react, player -> {});
    }

    BossBalance(Encounter<?> fight, IntConsumer react, Consumer<Player> onParry) {
        this.onParry = onParry;
        this.fight = fight;
        this.react = react;
    }

    static Hit hit(WardenMove move, Combo.Beat<WardenMove.Edge> beat) {
        if (move.heavy(beat.cue())) return Hit.HEAVY;
        return switch (beat.kind()) {
            case GOLD, THRUST, BOLT -> Hit.NORMAL;
            case RED -> move == WardenMove.ECLIPSE ? Hit.UNBLOCKABLE : Hit.NORMAL;
            case LOW_EDGE, LINE, SURGE, OUTER, CRATER, BARRAGE -> Hit.UNBLOCKABLE;
        };
    }

    static Hit hit(StagMove move, Cue cue) {
        if (move.heavy(cue.pulse())) return Hit.HEAVY;
        return switch (move) {
            case FORK, TIDE, BLOOM, SOW, REND -> Hit.UNBLOCKABLE;
            case BOUND -> cue.pulse() == 0 ? Hit.NORMAL : Hit.UNBLOCKABLE;
            default -> Hit.NORMAL;
        };
    }

    int points(long tick) {
        long elapsed = tick - lastParry;
        if (elapsed < FIRST_DECAY) return points;
        return (int)Math.max(0, points - 1 - (elapsed - FIRST_DECAY) / DECAY_INTERVAL);
    }

    void reset() {
        points = 0;
        lastParry = 0;
        contactFrame = null;
        defender = null;
        pulse = -1;
        credited = 0;
    }

    boolean contact(Player player, Cue cue) {
        if (!fight.contact(cue.pulse(), player.getUUID())) return false;
        // Branches keep the same cast clock. Multiple defenders can block the same
        // sweep, but its contribution is the strongest parry, once for the party.
        if (contactFrame == null || contactFrame.start() != fight.frame().start() || pulse != cue.pulse()) {
            pulse = cue.pulse();
            credited = 0;
        }
        contactFrame = fight.frame();
        defender = player.getUUID();
        return true;
    }

    void parry(Player player, Hit type, boolean driven) {
        if (contactFrame != fight.frame() || !player.getUUID().equals(defender)) return;
        defender = null;
        if (type == Hit.UNBLOCKABLE || contactFrame.transforming()) return;
        onParry.accept(player);
        int power = type == Hit.HEAVY ? LIMIT : driven ? 2 : 1;
        if (power <= credited) return;
        long tick = player.level().getGameTime();
        points = Math.min(LIMIT, points(tick) + power - credited);
        lastParry = tick;
        credited = power;
        int result = points;
        if (result == LIMIT) reset();
        react.accept(result);
    }

    static float recoil(float age, int points) {
        return Curve.hold(age, 0, 2, 3, 10) * points / (LIMIT - 1);
    }
}
