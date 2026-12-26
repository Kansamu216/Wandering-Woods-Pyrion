package dev.kansamu.pyrion;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import static dev.kansamu.pyrion.TrailClient.*;
import static dev.kansamu.pyrion.TrailBag.log;

/** Opt-in on fresh Trail worlds only. Separate name,x,y,z,yaw,pitch cameras with _.
 * y=0 uses the surface, negative values offset above it. The root and orchard presets use the ladder. */
final class TrailLandscape {
    private static final String PATH = System.getProperty("pyrion.landscape", "");
    private static final String[] VIEWS = PATH.split("_");
    private static int current;
    static boolean active() { return !PATH.isBlank(); }

    // Cameras sixteen blocks north of a spring. Inspect after simulation, without correcting any blocks.
    private static void audit(net.minecraft.server.level.ServerLevel world, int x, int z) {
        int y = world.getMaxBuildHeight() - 1;
        var p = new BlockPos.MutableBlockPos();
        while (y > 95 && !world.getFluidState(p.set(x,y,z)).isSource()) y--;
        if (y <= 95) throw new IllegalStateException("Missing spring at " + x + ", " + z);
        int source = y;
        while (--y > 90 && !world.getFluidState(p.set(x,y,z)).isSource()) {
            if (!world.getBlockState(p).is(Blocks.WATER)) throw new IllegalStateException("Broken fall " + p);
        }
        if (y <= 90 || source - y < 5) throw new IllegalStateException("Missing basin " + p);
        int leaks = 0;
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
            for (int down = 2; down <= 12; down++) {
                if (!world.getFluidState(p.set(x + dx, y - down, z + dz)).isEmpty()) leaks++;
            }
        }
        log("POOL x=" + x + " z=" + z + " source=" + source + " impact=" + y + " leaks=" + leaks);
        if (leaks != 0) throw new IllegalStateException("Active water below basin " + x + "," + z);
    }

    static void tick(Minecraft mc) {
        if (stage == 22) {
            if (ticks >= 10) {
                log("LANDSCAPE complete " + current);
                stage = -1;
                mc.stop();
            }
            return;
        }
        if (stage == 21) {
            if (mc.level.dimension() != GroveTravel.WOODS || ticks < 85) return;
            var name = VIEWS[current].split(",")[0];
            photo(mc, name);
            log("LANDSCAPE " + name + " at " + mc.player.position());
            current++;
            int nextStage = current == VIEWS.length ? 22 : 1;
            if (name.startsWith("pool-")) {
                var c = VIEWS[current - 1].split(",");
                int x = Integer.parseInt(c[1]), z = Integer.parseInt(c[3]) + 16;
                run(mc, nextStage, p -> audit(p.serverLevel(), x, z));
            } else next(nextStage);
            return;
        }
        if (current == 0 && mc.player.tickCount < 70 || ticks < 6) return;
        mc.options.hideGui = true;
        var c = VIEWS[current].split(",");
        if (c.length != 6 || !c[0].matches("[a-zA-Z0-9-]+")) throw new IllegalArgumentException(VIEWS[current]);
        int x = Integer.parseInt(c[1]), y = Integer.parseInt(c[2]), z = Integer.parseInt(c[3]);
        run(mc, 21, p -> {
            var level = p.getServer().getLevel(GroveTravel.WOODS);
            p.setGameMode(GameType.SPECTATOR);
            level.setDayTime(c[0].equals("twilight") ? 12600 : 2300);
            level.setWeatherParameters(6000, 0, false, false);
            level.getChunk(x >> 4, z >> 4);
            int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            log("LANDSCAPE ground " + c[0] + " " + floor);
            int height = y > 0 ? y : floor - y;
            if (c[0].equals("rootway") || c[0].equals("fruit")) {
                int ladderZ = c[0].equals("rootway") ? 44 : 40;
                int base = 60;
                while (base < 180 && !level.getBlockState(new BlockPos(-584, base, ladderZ)).is(Blocks.LADDER)) base++;
                if (base == 180) throw new IllegalStateException("Elan ladder missing");
                height = base + y;
            }
            if (!p.teleportTo(level, x + .5, height, z + .5, Set.of(),
                    Float.parseFloat(c[4]), Float.parseFloat(c[5]))) throw new IllegalStateException("teleport failed");
        });
    }
}
