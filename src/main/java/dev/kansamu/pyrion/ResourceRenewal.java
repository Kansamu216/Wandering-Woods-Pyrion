package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One timer per natural site, shared by the whole world. Never tickets a chunk. */
@EventBusSubscriber(modid = Pyrion.ID)
public final class ResourceRenewal extends SavedData {
    private static final Factory<ResourceRenewal> FACTORY =
            new Factory<>(ResourceRenewal::new, ResourceRenewal::load);
    private final Map<BlockPos, Long> due = new HashMap<>();

    static ResourceRenewal get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "pyrion_resource_renewal");
    }

    static ResourceRenewal load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new ResourceRenewal();
        for (var element : tag.getList("Sites", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) element;
            if (!entry.contains("Pos", Tag.TAG_LONG) || !entry.contains("Due", Tag.TAG_LONG)) continue;
            var pos = BlockPos.of(entry.getLong("Pos"));
            if (RenewableSites.chunks().contains(new ChunkPos(pos))) result.due.put(pos, entry.getLong("Due"));
        }
        return result;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var entries = new ListTag();
        due.forEach((pos, time) -> {
            var entry = new CompoundTag();
            entry.putLong("Pos", pos.asLong());
            entry.putLong("Due", time);
            entries.add(entry);
        });
        tag.put("Sites", entries);
        return tag;
    }

    static int interval(BlockState original) {
        return original.is(Pyrion.WIND_FLAX.get()) ? 12000 : 24000;
    }

    static boolean vacant(BlockState original, BlockState state) {
        if (original.is(Pyrion.PEARL_REEF.get())) return state.is(Blocks.WATER) && state.getFluidState().isSource();
        // The western crust by the spring immediately floods with running water when mined.
        return state.isAir() || (original.is(HorizonMaterials.SULFUR_CRUST.get())
                && state.is(Blocks.WATER) && !state.getFluidState().isSource());
    }

    private void start(BlockPos pos, BlockState state, long now) {
        if (due.putIfAbsent(pos.immutable(), now + interval(state)) == null) setDirty();
    }

    // BreakEvent can still be vetoed or fail to remove the block.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void harvest(BlockDropsEvent event) {
        if (event.isCanceled() || !(event.getBreaker() instanceof ServerPlayer)) return;
        recordHarvest(event.getLevel(), event.getPos(), event.getState());
    }

    static void recordHarvest(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.dimension() == GroveTravel.WOODS && RenewableSites.harvested(level, pos, state)) {
            get(level).start(pos, state, level.getGameTime());
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != GroveTravel.WOODS) return;
        long now = level.getGameTime();
        if (now % 100 != 0) return;
        ResourceRenewal data = null;
        for (var chunk : RenewableSites.chunks()) {
            var sites = RenewableSites.find(level, chunk);
            if (sites.isEmpty()) continue;
            if (data == null) data = get(level);
            for (var site : sites) data.visit(level, site.pos(), site.original(), now);
        }
    }

    // A first visit to an already depleted old save starts a full interval.
    // An overdue visit restores at most one block and never issues item drops.
    void visit(ServerLevel level, BlockPos pos, long now) {
        var original = RenewableSites.original(level, pos);
        if (original != null) visit(level, pos, original, now);
    }

    private void visit(ServerLevel level, BlockPos pos, BlockState original, long now) {
        var state = level.getBlockState(pos);
        if (state == original) {
            if (due.remove(pos) != null) setDirty();
            return;
        }
        if (!vacant(original, state)) return;
        // These side passages did not exist in earlier worlds. An empty space alone
        // is not evidence that a player harvested a deposit here.
        if (!due.containsKey(pos) && RenewableSites.passage(pos)) return;
        start(pos, original, now);
        if (now < due.get(pos) || !level.getWorldBorder().isWithinBounds(pos) || !neighborsLoaded(level, pos)
                || !original.canSurvive(level, pos) || !level.getEntities(null, new AABB(pos)).isEmpty()) return;
        if (level.setBlock(pos, original, Block.UPDATE_ALL)) {
            due.remove(pos);
            setDirty();
        }
    }

    // UPDATE_ALL reads adjacent blocks, including across a chunk edge.
    private static boolean neighborsLoaded(ServerLevel level, BlockPos pos) {
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        for (var side : Direction.Plane.HORIZONTAL) {
            int x = (pos.getX() + side.getStepX()) >> 4;
            int z = (pos.getZ() + side.getStepZ()) >> 4;
            if ((x != chunkX || z != chunkZ) && level.getChunkSource().getChunkNow(x, z) == null) return false;
        }
        return true;
    }
}
