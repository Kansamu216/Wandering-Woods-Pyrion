package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.combat.CombatArena;
import dev.kansamu.pyrion.forge.combat.CombatArenaBoundary;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeCombatArenaBoundaryGameTests {
    private PyrionForgeCombatArenaBoundaryGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_combat_arena_boundary")
    public static void ordinaryHostileSpawnIsCancelledInsideArena(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        PyrionBossEntity boss = arenaBoss(test, center, 5);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        test.assertTrue(zombie != null, "zombie could not be created");
        zombie.setPos(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);

        MobSpawnEvent.FinalizeSpawn event = new MobSpawnEvent.FinalizeSpawn(
                zombie,
                level,
                zombie.getX(),
                zombie.getY(),
                zombie.getZ(),
                level.getCurrentDifficultyAt(zombie.blockPosition()),
                MobSpawnType.NATURAL,
                null,
                null,
                null);
        CombatArenaBoundary.finalizeSpawn(event);

        test.assertTrue(boss.hasArena(), "test boss did not own an arena");
        test.assertTrue(CombatArenaBoundary.shouldBlockSpawn(level, zombie),
                "ordinary hostile spawn was not recognized inside the arena");
        test.assertTrue(event.isSpawnCancelled(),
                "ordinary hostile spawn was not cancelled inside the arena");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_combat_arena_boundary")
    public static void ordinaryHostileDamageIsCancelledForArenaPlayer(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        arenaBoss(test, center, 6);
        var player = test.makeMockPlayer();
        player.setPos(center.getX() + 1.5D, center.getY(), center.getZ() + 0.5D);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        test.assertTrue(zombie != null, "zombie could not be created");
        zombie.setPos(center.getX() + 4.0D, center.getY(), center.getZ() + 0.5D);
        level.addFreshEntity(zombie);

        DamageSource source = level.damageSources().mobAttack(zombie);
        LivingHurtEvent event = new LivingHurtEvent(player, source, 6.0F);
        CombatArenaBoundary.incomingDamage(event);

        test.assertTrue(CombatArenaBoundary.blocksDamage(player, source),
                "ordinary hostile damage was not identified for an arena player");
        test.assertTrue(event.isCanceled(),
                "ordinary hostile damage was not cancelled for an arena player");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_combat_arena_boundary", timeoutTicks = 20)
    public static void loadedHostileMobLosesTargetAndExitsArena(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        placeFloor(level, center, 14);
        PyrionBossEntity boss = arenaBoss(test, center, 4);
        var player = test.makeMockPlayer();
        player.setPos(center.getX() + 1.0D, center.getY(), center.getZ() + 0.5D);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        test.assertTrue(zombie != null, "zombie could not be created");
        zombie.setPos(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);
        zombie.setTarget(player);
        level.addFreshEntity(zombie);

        CombatArenaBoundary.livingTick(new LivingEvent.LivingTickEvent(zombie));

        test.assertTrue(zombie.getTarget() == null,
                "loaded ordinary hostile mob kept a challenge player as target");
        test.assertFalse(CombatArena.contains(boss, zombie),
                "loaded ordinary hostile mob was not moved out of the arena");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_combat_arena_boundary")
    public static void bossAndTamedPetRemainInsideArena(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        placeFloor(level, center, 10);
        PyrionBossEntity boss = arenaBoss(test, center, 5);
        Wolf wolf = EntityType.WOLF.create(level);
        test.assertTrue(wolf != null, "wolf could not be created");
        var player = test.makeMockPlayer();
        wolf.tame(player);
        wolf.setPos(center.getX() + 1.0D, center.getY(), center.getZ() + 0.5D);
        level.addFreshEntity(wolf);

        CombatArenaBoundary.livingTick(new LivingEvent.LivingTickEvent(boss));
        CombatArenaBoundary.livingTick(new LivingEvent.LivingTickEvent(wolf));

        test.assertFalse(CombatArenaBoundary.isOrdinaryHostile(boss),
                "Pyrion boss was classified as an ordinary hostile mob");
        test.assertFalse(CombatArenaBoundary.isOrdinaryHostile(wolf),
                "tamed pet was classified as an ordinary hostile mob");
        test.assertTrue(CombatArena.contains(boss, wolf),
                "tamed pet was moved out of the arena");
        test.assertTrue(wolf.isAlive(), "tamed pet was removed from the arena");
        test.succeed();
    }

    private static PyrionBossEntity arenaBoss(GameTestHelper test, BlockPos center, int radius) {
        ServerLevel level = test.getLevel();
        CrownStagEntity boss = PyrionForgeEntityRegistries.CROWN_STAG.create(level);
        test.assertTrue(boss != null, "crown_stag could not be created");
        boss.setPos(center.getCenter());
        boss.setArena(center, radius, center.getY() - 2, center.getY() + 8);
        level.addFreshEntity(boss);
        return boss;
    }

    private static void placeFloor(ServerLevel level, BlockPos center, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                level.setBlock(center.offset(x, -1, z),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }
}
