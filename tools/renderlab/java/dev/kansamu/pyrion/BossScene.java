package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;
import dev.kansamu.fx.minecraft.FxFieldShader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;

import static dev.kansamu.pyrion.WardenMove.*;

/** Render-lab fixture. All attacks use the mod's tracked entity, rig and client effects. */
public final class BossScene {
    private static final BlockPos ORIGIN = new BlockPos(90, -60, 0);
    private static final UUID ACTOR = UUID.fromString("0fe56be1-667a-48cd-85ba-72ae90eb67ab");
    private static final AABB STAGE = new AABB(ORIGIN).inflate(5, 8, 6);
    public static final Vec3 VIEW = new Vec3(85.5, -56, 9.5);
    public static final float YAW = -148f, PITCH = 20f;

    // A .26 stride closes the loop: VAULT travels 1.61 and SKIM travels .26 - 1.87.
    private static final float STRIDE = .26f;
    static final int PERIOD = VAULT.duration() + FLASH.duration() + SKIM.duration();
    private static final WeakHashMap<ServerLevel, Long> starts = new WeakHashMap<>();
    private static boolean listening;

    private BossScene() {}

    public static void build(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        // The feet stand at y=-60. Keep the landing die clear of raised blocks.
        for (int x = -11; x <= 11; x++) {
            for (int z = -11; z <= 11; z++) {
                int a = Math.abs(x), b = Math.abs(z);
                if (a + b > 17) continue;
                boolean rim = a == 11 || b == 11 || a + b == 17;
                int r2 = x*x + z*z;
                Block floor = rim ? Blocks.POLISHED_BLACKSTONE_BRICKS
                        : r2 >= 35 && r2 <= 44 ? Blocks.POLISHED_ANDESITE
                        : r2 < 35 ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS;
                if ((a == 6 && b == 0) || (a == 0 && b == 6) || (a == 5 && b == 4))
                    floor = Blocks.OCHRE_FROGLIGHT;
                place(level, x, -1, z, floor);
                if (rim && z < 6) place(level, x, 0, z, Blocks.DEEPSLATE_BRICKS);
                if ((a == 7 && b == 9) || (a == 10 && b == 3)) {
                    for (int y = 0; y < 3; y++) place(level, x, y, z, Blocks.DEEPSLATE_TILES);
                    place(level, x, 3, z, Blocks.OCHRE_FROGLIGHT);
                    place(level, x, 4, z, Blocks.POLISHED_BLACKSTONE_SLAB);
                }
            }
        }
        // Support a walking player as well as a flying camera, looking away from the workshop.
        for (int x = -6; x <= -5; x++)
            for (int z = 9; z <= 10; z++)
                for (int y = 0; y < 4; y++) place(level, x, y, z, Blocks.STONE_BRICKS);

        if (!listening) {
            NeoForge.EVENT_BUS.addListener(BossScene::keepActor);
            listening = true;
        }
        starts.put(level, level.getGameTime());
        ForgeGolem boss = actor(level);
        if (boss != null) pose(boss, level.getGameTime(), 0);
    }

    private static void place(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(ORIGIN.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    // Persistence alone does not protect a Monster on Peaceful. Leave world difficulty untouched.
    private static void keepActor(MobDespawnEvent event) {
        if (event.getEntity() instanceof ForgeGolem boss && ACTOR.equals(boss.getUUID())
                && boss.level().dimension() == Level.OVERWORLD)
            event.setResult(MobDespawnEvent.Result.DENY);
    }

    private static ForgeGolem actor(ServerLevel level) {
        var existing = level.getEntity(ACTOR);
        if (existing instanceof ForgeGolem boss) return boss.isAlive() ? boss : null;
        if (existing != null) return null;
        ForgeGolem boss = WoodlandFauna.GOLEM.get().create(level);
        if (boss == null) return null;
        boss.setUUID(ACTOR);
        boss.moveTo(ORIGIN.getX() + .5, ORIGIN.getY(), ORIGIN.getZ() + .5, 0, 0);
        boss.setPersistenceRequired();
        boss.setInvulnerable(true);
        boss.setNoGravity(true);
        boss.setNoAi(true); // The encounter AI would teleport to CrownStone.FLOOR_CENTER.
        return level.addFreshEntity(boss) ? boss : null;
    }

    public static void tick(ServerLevel level) {
        Long start = starts.get(level);
        if (start == null || !level.isPositionEntityTicking(ORIGIN)) return;
        ForgeGolem boss = actor(level);
        if (boss == null) return;
        long now = level.getGameTime();
        pose(boss, now, Math.floorMod(now - start, PERIOD));
    }

    private static void pose(ForgeGolem boss, long now, int step) {
        WardenMove move = VAULT;
        float forward = 0;
        if (step >= VAULT.duration()) {
            step -= VAULT.duration();
            forward = VAULT.advance(VAULT.duration(), STRIDE);
            move = FLASH;
            if (step >= FLASH.duration()) {
                step -= FLASH.duration();
                move = SKIM;
            }
        }
        if (boss.move() != move || (int) boss.elapsed(0) != step)
            Script.cast(boss, move, now - step);

        // Absolute root motion avoids drift and makes resuming a previously unloaded chunk deterministic.
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setPos(ORIGIN.getX() + .5, ORIGIN.getY() + move.airborne(step),
                ORIGIN.getZ() + .5 + forward + move.advance(step, STRIDE));
        boss.setYRot(0);
        boss.setYBodyRot(0);
        boss.setYHeadRot(0);
    }

    // Test-only access at move boundaries. publish() owns all phase, timing and pose synchronization.
    private static final class Script {
        private static final Field FIGHT;
        private static final Method PUBLISH;
        private static final EntityDataAccessor<Float> STEP;

        static {
            try {
                FIGHT = ForgeGolem.class.getDeclaredField("fight");
                PUBLISH = ForgeGolem.class.getDeclaredMethod("publish");
                Field stride = ForgeGolem.class.getDeclaredField("STRIDE");
                FIGHT.setAccessible(true);
                PUBLISH.setAccessible(true);
                stride.setAccessible(true);
                @SuppressWarnings("unchecked")
                var key = (EntityDataAccessor<Float>) stride.get(null);
                STEP = key;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        @SuppressWarnings("unchecked")
        static void cast(ForgeGolem boss, WardenMove move, long start) {
            try {
                var fight = (Encounter<WardenMove>) FIGHT.get(boss);
                fight.restore(2);
                if (!fight.cast(move, start, 0)) throw new IllegalStateException("Rejected lab move " + move);
                boss.getEntityData().set(STEP, STRIDE);
                PUBLISH.invoke(boss);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot publish forge golem animation", e);
            }
        }
    }

    public static String audit(ClientLevel level) {
        if (level == null || level.dimension() != Level.OVERWORLD) return null;
        var mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null) return null;
        var frustum = mc.levelRenderer.getFrustum();
        var camera = mc.gameRenderer.getMainCamera();
        if (frustum == null || !camera.isInitialized()
                || camera.getPosition().distanceToSqr(ORIGIN.getCenter()) > 32 * 32) return null;
        for (var boss : level.getEntitiesOfClass(ForgeGolem.class, STAGE)) {
            if (!ACTOR.equals(boss.getUUID()) || !boss.isAlive() || boss.isInvisible()
                    || !frustum.isVisible(boss.getBoundingBox())) continue;
            WardenMove move = boss.move();
            if (move != VAULT && move != FLASH && move != SKIM) return null;
            int age = (int) boss.elapsed(0);
            int impact = move.combo.beats().getFirst().cue().impact();
            boolean field = move == VAULT && FxFieldShader.available() && RenderPolicy.useFieldShader();
            return "boss=1|move=" + move.name() + "|age=" + age + "/" + move.duration()
                    + "|hitDelta=" + (age - impact) + "|phase=" + boss.phase()
                    + "|flw=" + (RenderBackend.golemActive(level) ? 1 : 0)
                    + "|field=" + (field ? 1 : 0) + "|stamp=" + (move == VAULT && ForgeStamp.available() ? 1 : 0);
        }
        return null;
    }
}
