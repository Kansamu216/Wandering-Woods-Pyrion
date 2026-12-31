package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * 储罐方块实体：每一格独立持久化自己的库存（8 桶 / 8000 mB）。
 *
 * <p>组成规则：同一 Y 层上水平相邻的储罐连通后，若整体恰好填满一个 2×2 或 3×3 的正方形，
 * 这些格子对外视为一个储罐；否则每格各自独立。判定完全由方块自身的连通形状决定，
 * 因此任何一格算出的成员集合都是同一批格子（没有“谁是控制器”的先后问题）。
 *
 * <p>库存守恒：液体始终保存在各自格子里，组成只影响“对外显示的合计与分配”，
 * 拆开时各格仍持有自己的那部分，既不复制也不丢失，也没有合并迁移步骤。
 */
final class Tank extends BlockEntity {
    /** 每格容量：8 桶。 */
    static final int UNIT = 8000;
    private static final Direction[] SIDES = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };
    private static final Comparator<Tank> ORDER = Comparator
            .comparingInt((Tank tank) -> tank.worldPosition.getY())
            .thenComparingInt(tank -> tank.worldPosition.getX())
            .thenComparingInt(tank -> tank.worldPosition.getZ());

    private FluidStack fluid = FluidStack.EMPTY;
    private static final java.util.concurrent.atomic.AtomicLong LAYOUT_VERSION = new java.util.concurrent.atomic.AtomicLong();
    private long cachedVersion;
    private long cachedTick = Long.MIN_VALUE;
    private List<Tank> cachedMembers = List.of(this);
    private final IFluidHandler port = new Port(false);
    private boolean reserveFlask;

    Tank(BlockPos pos, BlockState state) {
        super(Pyrion.TANK_BE.get(), pos, state);
    }

    IFluidHandler port() {
        return port;
    }

    // Never expose the manual handler as a block capability, even during a player interaction.
    IFluidHandler playerPort(Player player) {
        return player.isFakePlayer() || player.isSpectator() ? port : new Port(true);
    }

    /** 当前格自持的液体快照。 */
    FluidStack stored() {
        return fluid.copy();
    }

    // One flask per assembled tank. A newly connected face must respect it before the next settle.
    static int reserve(List<Tank> group) {
        for (Tank member : group) if (member.reserveFlask) return FieldFlask.CAPACITY;
        return 0;
    }

    int toggleReserve() {
        var group = members(this);
        boolean enable = reserve(group) == 0;
        for (Tank member : group) member.reserveFlask = enable;
        for (Tank member : group) member.markChanged();
        return enable ? FieldFlask.CAPACITY : 0;
    }

    /** A shared surface height based on all loaded members. */
    float fillRatio() {
        List<Tank> group = members(this);
        int amount = totalAmount(group);
        int baseY = group.getFirst().getBlockPos().getY();
        int layerSize = 0;
        for (Tank member : group) {
            if (member.getBlockPos().getY() == baseY) layerSize++;
        }
        return Math.clamp(amount / (float) (layerSize * UNIT) - (worldPosition.getY() - baseY), 0, 1);
    }

    static boolean isPyrion(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid().isSame(Pyrion.SOURCE.get());
    }

    // ---------------------------------------------------------------- 分组

    // During ticket removal the chunk can become inaccessible before setRemoved runs.
    private boolean available() {
        return !isRemoved() && level != null && level.isLoaded(worldPosition)
                && level.getBlockEntity(worldPosition) == this;
    }

    /** 返回与 origin 处于同一方形储罐的成员（含自身），按 y、x、z 排序保证确定性。 */
    static List<Tank> members(Tank origin) {
        Level level = origin.level;
        // A stale read must never publish a retired cell into a live neighbor's cache.
        if (!origin.available()) {
            return List.of(origin);
        }
        long now = level.getGameTime();
        long version = LAYOUT_VERSION.get();
        if (origin.cachedTick == now && origin.cachedVersion == version
                && cachedChunksLoaded(level, origin.cachedMembers)) {
            return origin.cachedMembers;
        }
        List<Tank> group = resolve(origin);
        // A complete group is resolved identically from any member.
        for (Tank member : group) {
            member.cachedTick = now;
            member.cachedVersion = version;
            member.cachedMembers = group;
        }
        return group;
    }

    // A neighboring chunk can lose its ticket in this same tick. All layers
    // share one square footprint, at most three blocks wide in either direction.
    private static boolean cachedChunksLoaded(Level level, List<Tank> group) {
        var first = group.getFirst().worldPosition;
        var last = group.getLast().worldPosition;
        boolean acrossX = (first.getX() >> 4) != (last.getX() >> 4);
        boolean acrossZ = (first.getZ() >> 4) != (last.getZ() >> 4);
        if (!acrossX && !acrossZ) return true;
        if (!level.isLoaded(first) || !level.isLoaded(last)) return false;
        if (!acrossX || !acrossZ) return true;
        return level.isLoaded(new BlockPos(first.getX(), first.getY(), last.getZ()))
                && level.isLoaded(new BlockPos(last.getX(), first.getY(), first.getZ()));
    }

    private static List<Tank> resolve(Tank origin) {
        List<Tank> layer = resolveLayer(origin);
        Level level = origin.level;
        int y = origin.worldPosition.getY();
        int bottom = y;
        // A group contains equal, complete adjacent layers. Tall stacks divide into groups of at most three.
        while (matchingLayer(level, layer, bottom - y - 1) != null) bottom--;
        int first = y - Math.floorMod(y - bottom, 3);
        List<Tank> group = new ArrayList<>(27);
        for (int height = first; height < first + 3; height++) {
            List<Tank> next = matchingLayer(level, layer, height - y);
            if (next == null) break;
            group.addAll(next);
        }
        return group.isEmpty() ? layer : List.copyOf(group);
    }

    private static List<Tank> matchingLayer(Level level, List<Tank> reference, int offset) {
        if (offset == 0) return reference;
        BlockPos pos = reference.getFirst().worldPosition.offset(0, offset, 0);
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof Tank candidate)) return null;
        List<Tank> layer = resolveLayer(candidate);
        if (reference.size() != layer.size()) return null;
        for (int i = 0; i < reference.size(); i++) {
            if (!reference.get(i).worldPosition.offset(0, offset, 0).equals(layer.get(i).worldPosition)) return null;
        }
        return layer;
    }

    private static List<Tank> resolveLayer(Tank origin) {
        List<Tank> single = List.of(origin);
        Level level = origin.level;
        if (level == null) {
            return single;
        }
        if (!(origin.getBlockState().getBlock() instanceof TankBlock)) {
            return single;
        }
        BlockPos start = origin.worldPosition;
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        List<Tank> found = new ArrayList<>();
        found.add(origin);
        seen.add(start);
        open.add(start);
        int minX = start.getX();
        int maxX = minX;
        int minZ = start.getZ();
        int maxZ = minZ;
        while (!open.isEmpty()) {
            BlockPos current = open.poll();
            for (Direction side : SIDES) {
                BlockPos next = current.relative(side);
                if (!seen.add(next)) {
                    continue;
                }
                if (!level.isLoaded(next)) {
                    continue;
                }
                if (!(level.getBlockState(next).getBlock() instanceof TankBlock)) {
                    continue;
                }
                if (!(level.getBlockEntity(next) instanceof Tank tank)) {
                    continue;
                }
                if (found.size() >= 9) {
                    return single; // 大于 3×3，不属于受支持的形状
                }
                found.add(tank);
                minX = Math.min(minX, next.getX());
                maxX = Math.max(maxX, next.getX());
                minZ = Math.min(minZ, next.getZ());
                maxZ = Math.max(maxZ, next.getZ());
                open.add(next);
            }
        }
        int width = maxX - minX + 1;
        int depth = maxZ - minZ + 1;
        if (width != depth || (width != 2 && width != 3)) {
            return single;
        }
        if (found.size() != width * width) {
            return single;
        }
        found.sort(ORDER);
        return List.copyOf(found);
    }

    // A layout edit can affect other layers of a tall stack in the same tick.
    static void invalidateLayout() { LAYOUT_VERSION.incrementAndGet(); }

    @Override public void setRemoved() {
        super.setRemoved();
        cachedMembers = List.of(this);
        invalidateLayout();
    }

    @Override public void clearRemoved() {
        super.clearRemoved();
        invalidateLayout();
    }

    @Override public void onChunkUnloaded() {
        super.onChunkUnloaded();
        cachedMembers = List.of(this);
        invalidateLayout();
    }

    // ---------------------------------------------------------------- 库存变更

    static int totalAmount(List<Tank> group) {
        int amount = 0;
        for (Tank member : group) amount += member.fluid.getAmount();
        return amount;
    }

    // Reconcile old saves and newly joined layers even when no pipe is transferring fluid.
    static void settle(List<Tank> group) {
        if (group.size() > 1) redistribute(group, totalAmount(group));
    }

    /** Persist and sync exact amounts so the shared liquid line cannot lag. */
    private void markChanged() {
        setChanged();
        Level level = this.level;
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    private static void redistribute(List<Tank> group, int amount) {
        // Publish updates only after every cell has its final share. At most 27 cells.
        boolean reserveFlask = reserve(group) > 0;
        int changed = 0;
        int from = 0;
        while (from < group.size()) {
            int end = from + 1;
            int y = group.get(from).worldPosition.getY();
            while (end < group.size() && group.get(end).worldPosition.getY() == y) end++;
            int cells = end - from;
            int share = Math.min(amount, cells * UNIT);
            for (int i = from; i < end; i++) {
                Tank part = group.get(i);
                if (part.reserveFlask != reserveFlask) {
                    part.reserveFlask = reserveFlask;
                    changed |= 1 << i;
                }
                int target = share / cells + (i - from < share % cells ? 1 : 0);
                if (target == part.fluid.getAmount()) continue;
                if (target == 0) part.fluid = FluidStack.EMPTY;
                else if (part.fluid.isEmpty()) part.fluid = new FluidStack(Pyrion.SOURCE.get(), target);
                else part.fluid.setAmount(target);
                changed |= 1 << i;
            }
            amount -= share;
            from = end;
        }
        while (changed != 0) {
            group.get(Integer.numberOfTrailingZeros(changed)).markChanged();
            changed &= changed - 1;
        }
    }

    // ---------------------------------------------------------------- 持久化与同步

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (reserveFlask) tag.putBoolean("ReserveFlask", true);
        if (!fluid.isEmpty()) {
            tag.put("Fluid", fluid.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        reserveFlask = tag.getBoolean("ReserveFlask");
        FluidStack loaded = FluidStack.parseOptional(registries, tag.getCompound("Fluid"));
        if (loaded.getAmount() > UNIT) {
            loaded.setAmount(UNIT);
        }
        if (!loaded.isEmpty() && !isPyrion(loaded)) {
            loaded = FluidStack.EMPTY; // 只接受燃素，其它流体一律丢弃
        }
        fluid = loaded;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("ReserveFlask", reserveFlask);
        tag.put("Fluid", fluid.isEmpty() ? new CompoundTag() : fluid.save(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---------------------------------------------------------------- 对外接口

    /**
     * 单槽 IFluidHandler：getFluidInTank 返回整个方阵的合计，容量为 格数 × 8 桶。
     * 每一个方法都按当前形状重新取成员，因此放下/破坏相邻储罐后立即生效，无需失效缓存。
     */
    private final class Port implements IFluidHandler {
        private final boolean manual;

        private Port(boolean manual) {
            this.manual = manual;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0 || !available()) {
                return FluidStack.EMPTY;
            }
            int total = totalAmount(members(Tank.this));
            return total <= 0 ? FluidStack.EMPTY : new FluidStack(Pyrion.SOURCE.get(), total);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 && available() ? members(Tank.this).size() * UNIT : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && available() && isPyrion(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) {
                return 0;
            }
            List<Tank> group = members(Tank.this);
            int total = totalAmount(group);
            int moved = Math.min(group.size() * UNIT - total, resource.getAmount());
            if (moved <= 0 || action.simulate()) {
                return Math.max(0, moved);
            }
            redistribute(group, total + moved);
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!isPyrion(resource)) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || !available()) {
                return FluidStack.EMPTY;
            }
            List<Tank> group = members(Tank.this);
            int total = totalAmount(group);
            int taking = Math.min(maxDrain, manual ? total : total - reserve(group));
            if (taking <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                redistribute(group, total - taking);
            }
            return new FluidStack(Pyrion.SOURCE.get(), taking);
        }
    }
}
