package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeEntityGameTests {
    private PyrionForgeEntityGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_entities")
    public static void entityTypesAreRegistered(GameTestHelper test) {
        List<EntityType<?>> types = List.of(
                PyrionForgeEntityRegistries.WOODLAND_FAUNA,
                PyrionForgeEntityRegistries.CROWN_STAG,
                PyrionForgeEntityRegistries.FORGE_GOLEM,
                PyrionForgeEntityRegistries.LOSSA_EEL,
                PyrionForgeEntityRegistries.LOSSA_MARLIN,
                PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                PyrionForgeEntityRegistries.TRENCHJAW);
        for (EntityType<?> type : types) {
            test.assertTrue(type != null, "entity type was not assigned during Forge registration");
            test.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(type) != null,
                    "entity type is missing from the runtime registry");
        }
        test.assertTrue(BuiltInRegistries.ENTITY_TYPE.get(
                        new ResourceLocation(PyrionIds.MOD_ID, "crown_stag"))
                == PyrionForgeEntityRegistries.CROWN_STAG,
                "crown_stag has the wrong runtime registry entry");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_entities")
    public static void entitiesCanSpawnAndSaveArena(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var center = test.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        PyrionBossEntity boss = PyrionForgeEntityRegistries.CROWN_STAG.create(level);
        test.assertTrue(boss != null, "crown_stag could not be constructed");
        boss.setPos(center.getCenter());
        boss.setArena(center, 10, center.getY() - 2, center.getY() + 8);
        level.addFreshEntity(boss);
        test.assertTrue(boss.isAlive() && boss.hasArena(), "crown_stag was not added with an arena");

        CompoundTagCheck.check(test, boss);
        WoodlandFaunaEntity fauna = PyrionForgeEntityRegistries.WOODLAND_FAUNA.create(level);
        test.assertTrue(fauna != null, "woodland_fauna could not be constructed");
        fauna.setPos(center.east().getCenter());
        level.addFreshEntity(fauna);
        test.assertTrue(fauna.isAlive(), "woodland_fauna was not added to the level");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_entities", timeoutTicks = 100)
    public static void arenaRestrictsDamageAndSpecialAttack(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var center = test.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        Player player = test.makeMockPlayer();
        CrownStagEntity boss = PyrionForgeEntityRegistries.CROWN_STAG.create(level);
        test.assertTrue(boss != null, "crown_stag could not be constructed");
        boss.setPos(center.getCenter());
        boss.setArena(center, 8, center.getY() - 2, center.getY() + 8);
        level.addFreshEntity(boss);
        player.setPos(center.getCenter().add(2.0D, 0.0D, 0.0D));
        boss.setTarget(player);
        float before = boss.getHealth();
        AtomicInteger age = new AtomicInteger();

        test.onEachTick(() -> {
            int tick = age.getAndIncrement();
            if (level.getGameTime() % 20 == 0) {
                boss.setTarget(player);
            }
            if (level.getGameTime() % 30 == 0) {
                player.setPos(center.getCenter().add(2.0D, 0.0D, 0.0D));
            }
            if (tick >= 70) {
                test.assertTrue(player.getHealth() < player.getMaxHealth(),
                        "the boss never dealt baseline combat damage");
                player.setPos(center.getCenter().add(20.0D, 0.0D, 0.0D));
                test.assertFalse(boss.hurt(level.damageSources().playerAttack(player), 5.0F),
                        "a player outside the arena damaged the boss");
                test.assertTrue(boss.getHealth() <= before,
                        "boss health changed in an invalid direction");
                test.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "pyrion_entities", timeoutTicks = 120)
    public static void trenchjawVerticalSliceIsRegisteredAndAttacksInWater(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var origin = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        for (int x = -2; x <= 8; x++) {
            for (int y = 0; y <= 4; y++) {
                for (int z = -2; z <= 8; z++) {
                    level.setBlock(origin.offset(x, y, z),
                            net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
                }
            }
        }
        TrenchjawEntity trenchjaw = PyrionForgeEntityRegistries.TRENCHJAW.create(level);
        test.assertTrue(trenchjaw != null, "trenchjaw could not be constructed");
        trenchjaw.setPos(origin.getX() + 3.5D, origin.getY() + 2.0D, origin.getZ() + 3.5D);
        trenchjaw.setHome(origin.offset(3, 2, 3));
        level.addFreshEntity(trenchjaw);

        var target = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        test.assertTrue(target != null, "trenchjaw test target could not be constructed");
        target.setPos(origin.getX() + 5.0D, origin.getY() + 2.0D, origin.getZ() + 3.5D);
        level.addFreshEntity(target);
        trenchjaw.setEncounterTarget(target);
        float before = target.getHealth();
        AtomicInteger ticks = new AtomicInteger();
        test.onEachTick(() -> {
            int tick = ticks.getAndIncrement();
            if (tick == 4) {
                test.assertTrue(trenchjaw.home().equals(origin.offset(3, 2, 3)),
                        "trenchjaw did not retain its patrol home");
                CompoundTagCheck.checkTrenchjaw(test, trenchjaw);
            }
            if (tick >= 90) {
                test.assertTrue(trenchjaw.isAlive(), "trenchjaw died during its water encounter");
                test.assertTrue(target.getHealth() < before,
                        "trenchjaw did not complete its telegraphed water bite, distance="
                                + trenchjaw.distanceToSqr(target)
                                + ", water=" + trenchjaw.isInWater()
                                + ", target=" + (trenchjaw.getTarget() == target));
                test.succeed();
            }
        });
    }

    private static final class CompoundTagCheck {
        private static void check(GameTestHelper test, PyrionBossEntity boss) {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            boss.addAdditionalSaveData(tag);
            test.assertTrue(tag.getBoolean("PyrionArenaBound"),
                    "arena state was not written to entity NBT");
            test.assertTrue(tag.contains("PyrionArenaCenter"),
                    "arena center was not written to entity NBT");
        }

        private static void checkTrenchjaw(GameTestHelper test, TrenchjawEntity trenchjaw) {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            trenchjaw.addAdditionalSaveData(tag);
            test.assertTrue(tag.contains("PyrionTrenchjawHome"),
                    "trenchjaw patrol home was not written to entity NBT");
        }
    }
}
