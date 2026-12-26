package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaScenicSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void scenicLine(GameTestHelper test) {
        NaturalWorld.enable(test);
        ServerLevel level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        BlockPos datum = new BlockPos(Lossa.X, 0, Lossa.Z);
        int dial = count(level, datum.offset(-34, 60, -77), datum.offset(24, 100, -49),
                HorizonMaterials.SHELL_BRICKS.get(), HorizonMaterials.LOSSA_TILE.get());
        int aqueduct = count(level, datum.offset(-20, 30, -40), datum.offset(13, 56, -22),
                HorizonMaterials.SHELL_BRICKS.get(), HorizonMaterials.LOSSA_TILE.get());
        int waterway = countWater(level, datum.offset(-46, 30, 860), datum.offset(-20, 47, 872));
        int channelColumns = 0;
        StringBuilder channel = new StringBuilder();
        for (int dx = -14; dx <= 12; dx++) {
            int z = Lossa.Z - 31 + (int)Math.round(.25 * dx);
            boolean open = false;
            for (int y = 30; y <= 55; y++) {
                if (Tidewillow.water(level.getBlockState(new BlockPos(Lossa.X - 4 + dx, y, z)))) {
                    open = true;
                    break;
                }
            }
            if (open) channelColumns++;
            channel.append(open ? '1' : '0');
        }
        int conch = count(level, datum.offset(-28, -34, 956 - Lossa.Z), datum.offset(24, -4, 976 - Lossa.Z),
                HorizonMaterials.SHELL_BRICKS.get(), HorizonMaterials.LOSSA_TILE.get());
        test.assertTrue(dial > 24, "Tide dial missing " + dial);
        test.assertTrue(aqueduct > 12, "Broken aqueduct missing " + aqueduct);
        test.assertTrue(waterway > 50, "Aqueduct water lane missing " + waterway);
        test.assertTrue(conch > 10, "Rear conch missing " + conch);

        int window = 0;
        for (var p : BlockPos.betweenClosed(datum.offset(-10, 55, -75), datum.offset(0, 62, -50))) {
            if (Tidewillow.water(level.getBlockState(p))) window++;
        }
        test.assertTrue(window > 40, "Dial sealed its water window " + window);
        System.out.println("LOSSA scenic dial=" + dial + " aqueduct=" + aqueduct
                + " waterway=" + waterway + " channelColumns=" + channelColumns
                + " route=" + channel + " conch=" + conch);
        test.succeed();
    }

    private static int count(ServerLevel level, BlockPos min, BlockPos max,
                             net.minecraft.world.level.block.Block... blocks) {
        int count = 0;
        for (var p : BlockPos.betweenClosed(min, max)) {
            for (var block : blocks) {
                if (level.getBlockState(p).is(block)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static int countWater(ServerLevel level, BlockPos min, BlockPos max) {
        int count = 0;
        for (var p : BlockPos.betweenClosed(min, max)) {
            if (Tidewillow.water(level.getBlockState(p))) count++;
        }
        return count;
    }
}
