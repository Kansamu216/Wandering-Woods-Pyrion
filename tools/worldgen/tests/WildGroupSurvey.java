package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WildGroupSurvey {
    @GameTest(template = "tree_test")
    public static void habitats(GameTestHelper test) {
        var registry = test.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (String name : List.of("highwood", "elan", "elan_heights", "sova", "sova_glacier",
                "sinter_springs", "geothermal_canyon", "lossa")) {
            var biome = registry.get(Pyrion.id(name));
            var type = switch (name) {
                case "highwood" -> WoodlandFauna.DOE.get();
                case "sinter_springs" -> WoodlandFauna.TORTOISE.get();
                case "geothermal_canyon" -> WoodlandFauna.BEETLE.get();
                case "lossa" -> WoodlandFauna.GOLDSAIL.get();
                default -> WoodlandFauna.HARE.get();
            };
            test.assertTrue(biome != null && biome.getMobSettings().getMobs(type.getCategory()).unwrap().stream()
                    .anyMatch(row -> row.type == type && row.maxCount >= 2 && row.maxCount <= 5), "Missing group " + name);
        }
        test.assertTrue(WoodlandFauna.grazerGround(WoodlandFauna.HARE.get(), Blocks.SNOW_BLOCK.defaultBlockState())
                && !WoodlandFauna.grazerGround(WoodlandFauna.HARE.get(), Blocks.BLUE_ICE.defaultBlockState())
                && WoodlandFauna.grazerGround(WoodlandFauna.BEETLE.get(), Pyrion.CINDER_BRECCIA.get().defaultBlockState())
                && !WoodlandFauna.grazerGround(WoodlandFauna.BOAR.get(), Pyrion.FROST_SCREE.get().defaultBlockState()),
                "Habitat substrate mismatch");
        test.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 600)
    public static void shoalsAndHerds(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var p = new BlockPos(246, 49, 1130);
        test.assertFalse(Goldsail.openShelf(world, new BlockPos(Lossa.X, 35, Lossa.Z)), "Arena fish");
        var a = WoodlandFauna.GOLDSAIL.get().create(world);
        var b = WoodlandFauna.GOLDSAIL.get().create(world);
        a.moveTo(p, 0, 0);
        b.moveTo(p.east(3), 0, 0);
        var group = a.finalizeSpawn(world, world.getCurrentDifficultyAt(p), MobSpawnType.NATURAL, null);
        b.finalizeSpawn(world, world.getCurrentDifficultyAt(p), MobSpawnType.NATURAL, group);
        var tag = new CompoundTag();
        b.addAdditionalSaveData(tag);
        test.assertTrue(!a.isPersistenceRequired() && !b.isPersistenceRequired()
                && tag.getLong("Reef") == p.asLong() && tag.getInt("ShoalSlot") == 1, "Natural shoal lost grouping");
        var meadow = new BlockPos(-967, 270, 224);
        var first = WoodlandFauna.HARE.get().create(world);
        var last = WoodlandFauna.HARE.get().create(world);
        first.moveTo(meadow, 0, 0);
        last.moveTo(meadow.east(7), 0, 0);
        var pair = List.<net.minecraft.world.entity.PathfinderMob>of(first, last);
        test.assertTrue(new WildGroupGoal(last, 2).choosePeer(pair), "Straggler did not follow");
        test.assertFalse(new WildGroupGoal(first, 2).choosePeer(pair), "Mutual following");
        last.moveTo(meadow.east(2), 0, 0);
        test.assertFalse(new WildGroupGoal(last, 2).choosePeer(pair), "Herd crowding");
        test.succeed();
    }
}
