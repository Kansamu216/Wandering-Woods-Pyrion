package dev.kansamu.pyrion;
import net.minecraft.gametest.framework.GameTestHelper;
final class NaturalWorld {
    private static boolean preloaded;
    static void enable(GameTestHelper test) {
        var options = test.getLevel().getServer().getWorldData().worldGenOptions();
        if (!options.generateStructures()) try {
            var field = options.getClass().getDeclaredField("generateStructures");
            field.setAccessible(true);
            field.setBoolean(options, true);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        test.assertTrue(options.generateStructures(), "Natural structures disabled");
        if (!preloaded && java.nio.file.Files.exists(java.nio.file.Path.of("..", "reverse-route.flag"))) {
            preloaded = true;
            var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
            for (int z = QuarryTrail.Z + 21; z >= QuarryTrail.FORK; z -= 8) {
                world.getChunk(QuarryTrail.x(z) >> 4, z >> 4);
            }
            for (int row = HighwoodPlan.CREEK.z; row >= 0; row--) {
                int z = (row << 4) + 8;
                if (z >= ResinBend.START && z <= ResinBend.END) world.getChunk(ResinBend.x(z) >> 4, row);
                world.getChunk(HighwoodPlan.roadX(z) >> 4, row);
            }
            for (int cx = -2; cx >= -6; cx--) {
                for (int cz = 5; cz >= 0; cz--) world.getChunk(cx, cz);
            }
            System.out.println("ORDER south-to-north seed=" + world.getSeed());
        }
    }
}