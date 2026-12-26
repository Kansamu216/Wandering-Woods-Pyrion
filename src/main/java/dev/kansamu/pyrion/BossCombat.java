package dev.kansamu.pyrion;

import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/** Synchronous server hooks. No handler is required for an encounter to run. */
public final class BossCombat {
    private BossCombat() {}

    public static boolean isTimingShield(ItemStack stack) {
        return stack.getItem() instanceof PyrionShield;
    }

    public static boolean inLandChallenge(Player player) {
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != GroveTravel.WOODS) return false;
        var pos = player.blockPosition();
        return (CrownStone.inside(pos) || CrownStone.inForge(pos)) && CrownStone.guarded(level, pos);
    }

    /** Posted after contact deduplication. Pulse timing and shield eligibility are independent. */
    public static final class Incoming extends Event {
        public final Player player;
        public final boolean blockable, evadable;
        private boolean avoided;

        Incoming(Player player, boolean blockable, boolean evadable) {
            this.player = player;
            this.blockable = blockable;
            this.evadable = evadable;
        }

        public void evade() { avoided = evadable; }
        public boolean wasEvaded() { return avoided; }
    }

    static boolean avoided(Player player, BossBalance.Hit hit, boolean pulse) {
        boolean blockable = hit != BossBalance.Hit.UNBLOCKABLE;
        return !player.level().isClientSide && NeoForge.EVENT_BUS.post(
                new Incoming(player, blockable, blockable || pulse)).avoided;
    }

    /** Opaque identity shared by the two bodies. Replaced on encounter reset. */
    public static final class Duel {
        Duel() {}
    }

    /** A timing shield has actually deflected a valid attack in the shared encounter. */
    public static final class Guard extends Event {
        public final Player player;
        public final Duel duel;
        private int grace;

        Guard(Player player, Duel duel) {
            this.player = player;
            this.duel = duel;
        }

        public void extendSpacing(int ticks) { grace = Math.max(grace, ticks); }
        int spacing() { return grace; }
    }

    /** Only direct player melee qualifies. The first claimant gets the real hurt result once. */
    public static final class Melee extends Event {
        public final Player player;
        public final Duel duel;
        private float factor = 1;
        private Consumer<Boolean> onResult;

        Melee(Player player, Duel duel) {
            this.player = player;
            this.duel = duel;
        }

        public boolean claim(float multiplier, Consumer<Boolean> result) {
            if (onResult != null || !Float.isFinite(multiplier) || multiplier <= 0) return false;
            onResult = Objects.requireNonNull(result);
            factor = multiplier;
            return true;
        }

        float damage(float original) { return original * factor; }
        void finish(boolean landed) {
            if (onResult != null) onResult.accept(landed);
        }
    }
}
