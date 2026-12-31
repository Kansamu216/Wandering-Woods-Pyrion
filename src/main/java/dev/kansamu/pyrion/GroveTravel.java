package dev.kansamu.pyrion;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Pyrion.ID)
public final class GroveTravel {
    static final ResourceKey<Level> WOODS = ResourceKey.create(Registries.DIMENSION, Pyrion.id("wandering_woods"));
    private static final String ORIGIN = "pyrion:grove_sill";
    private static final int[] STEPS = {0, 2, -2, 5, -5, 10, -10, 18, -18};

    private GroveTravel() {}

    static void enter(ServerPlayer player, BlockPos sill) {
        if (!ready(player)) return;
        ServerLevel from = player.serverLevel();
        if (from.dimension() != Level.OVERWORLD || !from.getBlockState(sill).is(Pyrion.GROVE_SILL.get())
                || !GroveFrame.matches(from, sill)) {
            message(player, "frame");
            return;
        }
        ServerLevel to = from.getServer().getLevel(WOODS);
        if (to == null) {
            message(player, "missing");
            return;
        }
        GroveArrival.begin(player, to, sill);
    }

    static boolean arrive(ServerPlayer player, ServerLevel woods, BlockPos sill, BlockPos spot, boolean trail) {
        var landing = GroveLanding.get(woods);
        if (landing.exit() == null) {
            unsafe(player);
            return false;
        }
        if (!move(player, woods, spot, trail)) return false;
        rememberOrigin(player.getPersistentData(), sill);
        return true;
    }

    static void rememberOrigin(CompoundTag data, BlockPos sill) {
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putLong(ORIGIN, sill.asLong());
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        data.remove(ORIGIN);
    }

    // Alpha.1 stored the sill outside PlayerPersisted, which is all restoreFrom copies.
    @SubscribeEvent
    public static void restoreLegacyOrigin(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var old = event.getOriginal().getPersistentData();
        if (!old.contains(ORIGIN, Tag.TAG_LONG)) return;
        var data = player.getPersistentData();
        if (!data.getCompound(Player.PERSISTED_NBT_TAG).contains(ORIGIN, Tag.TAG_LONG)) {
            rememberOrigin(data, BlockPos.of(old.getLong(ORIGIN)));
        }
    }

    static BlockPos origin(CompoundTag data, ServerLevel level) {
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.contains(ORIGIN, Tag.TAG_LONG)) return BlockPos.of(persisted.getLong(ORIGIN));
        return data.contains(ORIGIN, Tag.TAG_LONG) ? BlockPos.of(data.getLong(ORIGIN)) : level.getSharedSpawnPos();
    }

    static BlockPos missingSill(ServerLevel woods, BlockPos exit, BlockPos clicked, Direction face) {
        // Target the replacement block or the exposed face where the saved sill used to be.
        if (exit == null || !(exit.equals(clicked) || exit.equals(clicked.relative(face)))) return null;
        return woods.getBlockState(exit).is(Pyrion.GROVE_SILL.get()) ? null : exit;
    }

    static boolean usableExit(ServerLevel woods, BlockPos exit, BlockPos savedExit) {
        return exit.equals(savedExit) || (woods.getBlockState(exit).is(Pyrion.GROVE_SILL.get())
                && GroveFrame.matches(woods, exit));
    }

    static void home(ServerPlayer player, BlockPos exit) {
        if (player.level().dimension() != WOODS || !ready(player) || !player.isHolding(Pyrion.TOTEM.get())
                || !exit.closerToCenterThan(player.position(), 8)) return;
        if (!usableExit(player.serverLevel(), exit, GroveLanding.get(player.serverLevel()).exit())) {
            message(player, "frame");
            return;
        }
        var data = player.getPersistentData();
        ServerLevel to = player.serverLevel().getServer().overworld();
        BlockPos origin = origin(data, to);
        BlockPos target = returnSpot(to, origin);
        boolean fallback = target == null;
        if (fallback) target = fallbackSpot(to, origin);
        if (target == null) target = surface(to, to.getSharedSpawnPos());
        if (move(player, to, target, false)) {
            data.getCompound(Player.PERSISTED_NBT_TAG).remove(ORIGIN);
            data.remove(ORIGIN);
            if (fallback) message(player, "fallback");
        }
    }

    /** Search only loaded block sections which actually contain a double-band marker. */
    static BlockPos nearbyTrail(ServerLevel level, BlockPos from) {
        return nearbyTrail(level, from, 3);
    }

    static BlockPos nearbyTrail(ServerLevel level, BlockPos from, int radius) {
        BlockPos best = null;
        double distance = 48 * 48;
        for (int cx = (from.getX() >> 4) - radius; cx <= (from.getX() >> 4) + radius; cx++) {
            for (int cz = (from.getZ() >> 4) - radius; cz <= (from.getZ() >> 4) + radius; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int section = 0; section < chunk.getSectionsCount(); section++) {
                    int y0 = chunk.getSectionYFromSectionIndex(section) << 4;
                    if (y0 > from.getY() + 24 || y0 + 15 < from.getY() - 24) continue;
                    var cells = chunk.getSection(section);
                    if (!cells.maybeHas(state -> state.is(Pyrion.TRAIL_POST.get()))) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!cells.getBlockState(x, y, z).is(Pyrion.TRAIL_POST.get())) continue;
                        var marker = new BlockPos((cx << 4) + x, y0 + y, (cz << 4) + z);
                        var path = trailStart(level, marker);
                        if (path != null && path.distSqr(from) < distance) {
                            best = path;
                            distance = path.distSqr(from);
                        }
                    }
                }
            }
        }
        return best;
    }

    private static BlockPos trailStart(ServerLevel level, BlockPos marker) {
        var center = marker.offset(2, 0, 10);
        if (!level.isLoaded(center) || !level.getBlockState(center.above(8)).is(WorkshopTrees.BANNERFIG.log.get())) return null;
        for (int dy = -3; dy <= 3; dy++) {
            var feet = marker.offset(2, dy, -3);
            if (!level.isLoaded(feet)) continue;
            var ground = level.getBlockState(feet.below());
            if (TrailVerge.isTread(ground) && safe(level, feet)) return feet;
        }
        return null;
    }

    static BlockPos returnSpot(ServerLevel level, BlockPos sill) {
        if (!level.getWorldBorder().isWithinBounds(sill) || level.isOutsideBuildHeight(sill)) return null;
        if (!level.getBlockState(sill).is(Pyrion.GROVE_SILL.get())) return null;
        // A return can load the frame's immediate neighbour even at a chunk seam.
        level.getChunkAt(sill.offset(2, 0, 2));
        level.getChunkAt(sill.offset(-2, 0, -2));
        level.getChunkAt(sill.offset(-2, 0, 2));
        level.getChunkAt(sill.offset(2, 0, -2));
        return GroveFrame.matches(level, sill) && safe(level, sill.above()) ? sill.above() : null;
    }

    static BlockPos fallbackSpot(ServerLevel level, BlockPos sill) {
        // A roof or an ocean can hide the other half of a perfectly usable threshold from the heightmap.
        if (level.getWorldBorder().isWithinBounds(sill) && !level.isOutsideBuildHeight(sill)) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var feet = sill.relative(side).above();
                if (safe(level, feet)) return feet;
            }
        }
        return surface(level, sill);
    }

    static BlockPos surface(ServerLevel level, BlockPos center) {
        return surface(level, center, true);
    }

    static BlockPos loadedSurface(ServerLevel level, BlockPos center) {
        return surface(level, center, false);
    }

    private static BlockPos surface(ServerLevel level, BlockPos center, boolean load) {
        for (int dx : STEPS) {
            for (int dz : STEPS) {
                var column = center.offset(dx, 0, dz);
                if (!level.getWorldBorder().isWithinBounds(column)) continue;
                if (!load && !level.isLoaded(column)) continue;
                if (load) level.getChunkAt(column);
                var feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                // Check the forest floor underneath branches, without entering caves.
                for (int step = 0; step <= 44; step++) {
                    var candidate = feet.below(step);
                    var floor = level.getBlockState(candidate.below());
                    if (floor.isAir() || floor.is(BlockTags.LOGS) || floor.is(BlockTags.LEAVES)) continue;
                    if (safe(level, candidate)) return candidate;
                    break;
                }
            }
        }
        return null;
    }

    static boolean safe(ServerLevel level, BlockPos feet) {
        if (feet.getY() <= level.getMinBuildHeight() || level.isOutsideBuildHeight(feet.above())) return false;
        var ground = level.getBlockState(feet.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(Pyrion.WORN_PAVERS.get())
                || ground.is(BlockTags.PLANKS) || ground.is(Blocks.COBBLESTONE) || ground.is(Blocks.SAND) || ground.is(Blocks.GRAVEL) || ground.is(Pyrion.GROVE_SILL.get()))) return false;
        if (!ground.isCollisionShapeFullBlock(level, feet.below()) || !ground.getFluidState().isEmpty()) return false;
        // A whole stack of sand or gravel can still be present before its first falling tick.
        var support = feet.below();
        while (ground.getBlock() instanceof FallingBlock) {
            support = support.below();
            ground = level.getBlockState(support);
            if (FallingBlock.isFree(ground)) return false;
        }
        for (var pos : BlockPos.betweenClosed(feet, feet.above())) {
            var state = level.getBlockState(pos);
            if (!(state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN))) return false;
        }
        var box = new AABB(feet).expandTowards(0, 1, 0).deflate(0.01);
        if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(box)) return false;
        // Players can push each other even when they don't count as solid collisions.
        var standing = EntityType.PLAYER.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(feet));
        for (var player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && player.getBoundingBox().intersects(standing)) return false;
        }
        return true;
    }

    private static boolean ready(ServerPlayer player) {
        if (player.isPassenger() || player.isVehicle()) {
            message(player, "mount");
            return false;
        }
        return player.isAlive() && !player.isSpectator() && !player.getCooldowns().isOnCooldown(Pyrion.TOTEM.get());
    }

    private static boolean move(ServerPlayer player, ServerLevel target, BlockPos feet, boolean faceTrail) {
        if (feet == null) {
            unsafe(player);
            return false;
        }
        Vec3 pos = Vec3.atBottomCenterOf(feet);
        if (!player.teleportTo(target, pos.x, pos.y, pos.z, Set.of(), faceTrail ? 0 : player.getYRot(), faceTrail ? 0 : player.getXRot())
                || player.level() != target) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.getCooldowns().addCooldown(Pyrion.TOTEM.get(), 40);
        var sound = target.dimension() == WOODS ? PyrionSounds.GROVE_ENTER : PyrionSounds.GROVE_RETURN;
        player.playNotifySound(sound.get(), net.minecraft.sounds.SoundSource.PLAYERS, .74f, 1);
        return true;
    }

    private static void message(ServerPlayer player, String id) {
        WorkshopReading.note(player, Pyrion.TOTEM.get(), player.blockPosition(), Component.translatable("pyrion.gate." + id));
    }

    static void unsafe(ServerPlayer player) {
        var sound = PyrionSounds.GEAR_LENS_MISS.get();
        if (!PyrionSounds.ready(player, sound, 100)) return;
        player.playNotifySound(sound, net.minecraft.sounds.SoundSource.PLAYERS, .4f, .85f);
        player.displayClientMessage(Component.translatable("pyrion.gate.unsafe"), true);
    }
}
