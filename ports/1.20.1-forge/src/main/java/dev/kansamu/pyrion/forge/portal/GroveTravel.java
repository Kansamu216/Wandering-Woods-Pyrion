package dev.kansamu.pyrion.forge.portal;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.BANNERFIG_LOG;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.GROVE_SILL;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.PYRION_TOTEM;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.TRAIL_POST;
import dev.kansamu.pyrion.forge1201.audio.ForgeAudioEvents;
import dev.kansamu.pyrion.shared.PyrionIds;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class GroveTravel {
    static final ResourceKey<Level> WOODS = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "wandering_woods"));
    private static final String ORIGIN = "pyrion:grove_sill";
    private static final Map<ServerPlayer, Integer> NEXT_MISS = new WeakHashMap<>();
    private static final int[] STEPS = {0, 2, -2, 5, -5, 10, -10, 18, -18};

    private GroveTravel() {}

    static void enter(ServerPlayer player, BlockPos sill) {
        if (!ready(player)) return;
        ServerLevel from = player.serverLevel();
        if (from.dimension() != Level.OVERWORLD || !from.getBlockState(sill).is(GROVE_SILL.get())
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

    static void forgetOrigin(CompoundTag data) {
        data.getCompound(Player.PERSISTED_NBT_TAG).remove(ORIGIN);
        data.remove(ORIGIN);
    }

    static BlockPos origin(CompoundTag data, ServerLevel level) {
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.contains(ORIGIN, Tag.TAG_LONG)) return BlockPos.of(persisted.getLong(ORIGIN));
        return data.contains(ORIGIN, Tag.TAG_LONG) ? BlockPos.of(data.getLong(ORIGIN)) : level.getSharedSpawnPos();
    }

    static BlockPos missingSill(ServerLevel woods, BlockPos exit, BlockPos clicked, Direction face) {
        // Target the replacement block or the exposed face where the saved sill used to be.
        if (exit == null || !(exit.equals(clicked) || (face != null && exit.equals(clicked.relative(face))))) return null;
        return woods.getBlockState(exit).is(GROVE_SILL.get()) ? null : exit;
    }

    static boolean usableExit(ServerLevel woods, BlockPos exit, BlockPos savedExit) {
        return exit.equals(savedExit) || (woods.getBlockState(exit).is(GROVE_SILL.get())
                && GroveFrame.matches(woods, exit));
    }

    static void home(ServerPlayer player, BlockPos exit) {
        if (player.level().dimension() != WOODS || !ready(player) || !player.isHolding(PYRION_TOTEM.get())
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
            forgetOrigin(data);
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
                    if (!cells.maybeHas(state -> state.is(TRAIL_POST.get()))) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!cells.getBlockState(x, y, z).is(TRAIL_POST.get())) continue;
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
        if (!level.isLoaded(center) || !level.getBlockState(center.above(8)).is(BANNERFIG_LOG.get())) return null;
        for (int dy = -3; dy <= 3; dy++) {
            var feet = marker.offset(2, dy, -3);
            if (!level.isLoaded(feet)) continue;
            var ground = level.getBlockState(feet.below());
            if ((ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.ROOTED_DIRT)) && safe(level, feet)) return feet;
        }
        return null;
    }

    static BlockPos returnSpot(ServerLevel level, BlockPos sill) {
        if (!level.getWorldBorder().isWithinBounds(sill) || level.isOutsideBuildHeight(sill)) return null;
        if (!level.getBlockState(sill).is(GROVE_SILL.get())) return null;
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
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(BlockTags.PLANKS) || ground.is(Blocks.COBBLESTONE) || ground.is(Blocks.SAND) || ground.is(Blocks.GRAVEL) || ground.is(GROVE_SILL.get()))) return false;
        if (!ground.isCollisionShapeFullBlock(level, feet.below()) || !ground.getFluidState().isEmpty()) return false;
        for (var pos : BlockPos.betweenClosed(feet, feet.above())) {
            var state = level.getBlockState(pos);
            if (!(state.isAir() || state.is(Blocks.GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN))) return false;
        }
        var box = new AABB(feet).expandTowards(0, 1, 0).deflate(0.01);
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(box);
    }

    private static boolean ready(ServerPlayer player) {
        if (player.isPassenger() || player.isVehicle()) {
            message(player, "mount");
            return false;
        }
        return player.isAlive() && !player.isSpectator() && !player.getCooldowns().isOnCooldown(PYRION_TOTEM.get());
    }

    private static boolean move(ServerPlayer player, ServerLevel target, BlockPos feet, boolean faceTrail) {
        if (feet == null || !safe(target, feet)) {
            unsafe(player);
            return false;
        }
        Vec3 pos = Vec3.atBottomCenterOf(feet);
        if (!player.teleportTo(target, pos.x, pos.y, pos.z, Set.of(), faceTrail ? 0 : player.getYRot(), faceTrail ? 0 : player.getXRot())
                || player.level() != target) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.getCooldowns().addCooldown(PYRION_TOTEM.get(), 40);
        var sound = ForgeAudioEvents.get(target.dimension() == WOODS ? "grove.enter" : "grove.return");
        player.playNotifySound(sound.get(), SoundSource.PLAYERS, .74f, 1);
        return true;
    }

    // Some Forge language packs do not yet ship the mainline gate messages.
    static void message(ServerPlayer player, String id) {
        String fallback = switch (id) {
            case "frame" -> "Use two three-high redheart log posts, four jadevein logs across the top, a jadevein plank beside the sill and a clear 2x3 opening.";
            case "missing" -> "The destination dimension is unavailable.";
            case "mount" -> "Dismount first.";
            case "fallback" -> "The return gate is unusable. You landed at a safe spot nearby.";
            case "search" -> "Stay near the gate while the totem finds the forest entrance.";
            case "cancel" -> "Search stopped. Hold the totem and try again beside the complete gate.";
            default -> "No safe landing nearby. Try another position.";
        };
        if ("zh_cn".equals(player.getLanguage())) {
            fallback = switch (id) {
                case "frame" -> "门框需要两根三格高穿风原木柱、四格挑灯原木横梁、门枕旁一格挑灯木板和 2×3 空门洞。";
                case "missing" -> "目标维度暂不可用。";
                case "mount" -> "请先离开坐骑。";
                case "fallback" -> "回程门已失效，已改用附近的安全落点。";
                case "search" -> "请留在门边，图腾正指向维拉密林的入口。";
                case "cancel" -> "已停止寻路。请手持图腾，在完整的门框旁重新激活。";
                case "unsafe" -> "附近没有安全落点，请换个位置再试。";
                default -> fallback;
            };
        }
        player.displayClientMessage(Component.translatableWithFallback("pyrion.gate." + id, fallback), true);
    }

    static void unsafe(ServerPlayer player) {
        if (player.tickCount < NEXT_MISS.getOrDefault(player, 0)) return;
        NEXT_MISS.put(player, player.tickCount + 100);
        player.playNotifySound(ForgeAudioEvents.get("gear.lens_miss").get(), SoundSource.PLAYERS, .4f, .85f);
        message(player, "unsafe");
    }
}
