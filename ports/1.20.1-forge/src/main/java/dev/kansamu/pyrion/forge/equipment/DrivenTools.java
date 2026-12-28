package dev.kansamu.pyrion.forge.equipment;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = dev.kansamu.pyrion.shared.PyrionIds.MOD_ID)
public final class DrivenTools {
    private static final Tier TIER = SteelGear.DRIVEN_TIER;
    private static final int DIG_COST = 5;
    private static final int WAVE_COST = 40;

    private static float speed(ItemStack stack, float base) {
        return base == 8.5f && ForgeEquipmentState.read(stack).reinforced() ? 9.5f : base;
    }

    static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof TieredItem tool && tool.getTier() == TIER;
    }

    static boolean ready(ItemStack stack) {
        return ForgeEquipmentState.stored(stack) >= (stack.getItem() instanceof WaveSword ? WAVE_COST : DIG_COST);
    }

    private static boolean boosted(Player player, ItemStack tool, BlockState block) {
        return isTool(tool) && tool.getItem() instanceof DiggerItem && !player.isShiftKeyDown()
                && !player.isCreative() && !player.isSpectator() && tool.getDestroySpeed(block) > 1
                && tool.isCorrectToolForDrops(block) && ready(tool);
    }

    @SubscribeEvent
    public static void speed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (boosted(player, player.getMainHandItem(), event.getState())) {
            event.setNewSpeed(event.getNewSpeed() * (InlayCore.AMPLIFY.active(player.getMainHandItem()) ? 3 : 2));
        }
    }

    // Forge calls mineBlock before removal. Verify at tick end, including protection failures.
    private record Harvest(ItemStack tool, BlockPos pos, BlockState state, ServerLevel level) {}
    private static final java.util.Map<ServerPlayer, java.util.List<Harvest>> pending = new java.util.WeakHashMap<>();
    private static final Set<ServerPlayer> HARVESTING = new HashSet<>();

    private static void queue(LivingEntity user, ItemStack tool, BlockPos pos, BlockState state) {
        if (user instanceof ServerPlayer player && !HARVESTING.contains(player)
                && boosted(player, tool, state) && state.getDestroySpeed(player.level(), pos) > 0) {
            pending.computeIfAbsent(player, ignored -> new java.util.ArrayList<>())
                    .add(new Harvest(tool, pos.immutable(), state, player.serverLevel()));
        }
    }

    @SubscribeEvent
    public static void harvest(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var jobs = pending.remove(player);
        if (jobs == null) return;
        for (var job : jobs) {
            var level = job.level();
            var tool = job.tool();
            if (player.level() != level || !level.hasChunkAt(job.pos())
                    || level.getBlockState(job.pos()).is(job.state().getBlock())
                    || !ForgeEquipmentState.spend(level, tool, DIG_COST, level.getGameTime())) continue;
            boolean chain = InlayCore.CHAIN.active(tool);
            if (ready(tool) && (chain || InlayCore.SPREAD.active(tool))) {
                HARVESTING.add(player);
                try {
                    harvestNearby(player, tool, job.pos(), job.state(), chain);
                } finally {
                    HARVESTING.remove(player);
                }
            }
        }
    }

    // Use the normal survival break path for each block, including protection events,
    // enchantments and durability. Charge only after confirming the block actually changed.
    private static void harvestNearby(ServerPlayer player, ItemStack tool, BlockPos origin, BlockState first, boolean chain) {
        var level = player.serverLevel();
        var frontier = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        visited.add(origin);
        if (chain) {
            for (var side : Direction.values()) frontier.add(origin.relative(side));
        } else {
            var axis = Direction.orderedByNearest(player)[0].getAxis();
            int x = axis == Direction.Axis.X ? 0 : 1;
            int y = axis == Direction.Axis.Y ? 0 : 1;
            int z = axis == Direction.Axis.Z ? 0 : 1;
            for (var pos : BlockPos.betweenClosed(origin.offset(-x, -y, -z), origin.offset(x, y, z))) {
                frontier.add(pos.immutable());
            }
        }
        // Stone can take adjacent iron ore, but a soft center cannot skip an obsidian break.
        float maxHardness = chain ? Float.POSITIVE_INFINITY : 2 * first.getDestroySpeed(level, origin);
        int broken = 1;
        while (!frontier.isEmpty() && broken < 16 && player.getMainHandItem() == tool && ready(tool)) {
            var pos = frontier.removeFirst();
            if (!visited.add(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !player.mayBuild() || !level.mayInteract(player, pos)) continue;
            var state = level.getBlockState(pos);
            if (chain && !state.is(first.getBlock()) || state.hasBlockEntity()) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness <= 0 || hardness > maxHardness || !boosted(player, tool, state)
                    || !state.canHarvestBlock(level, pos, player)) continue;
            if (!player.gameMode.destroyBlock(pos) || level.getBlockState(pos).is(state.getBlock())) continue;
            ForgeEquipmentState.spend(level, tool, DIG_COST, level.getGameTime());
            broken++;
            if (chain) for (var side : Direction.values()) frontier.add(pos.relative(side));
        }
    }

    private static boolean seek(ServerLevel level, UseOnContext context) {
        var center = context.getClickedPos();
        BlockPos ore = null;
        double best = 65;
        for (var pos : BlockPos.withinManhattan(center, 8, 8, 8)) {
            double distance = pos.distSqr(center);
            if (distance >= best || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(RING_IRON_ORE.get()) && !state.is(PYRION_ORE.get()) && !state.is(RICH_PYRION_ORE.get())) continue;
            ore = pos.immutable();
            best = distance;
        }
        if (ore == null) return false;
        trace(level, context.getClickLocation(), ore.getCenter());
        return true;
    }

    private static void trace(ServerLevel level, net.minecraft.world.phys.Vec3 start, net.minecraft.world.phys.Vec3 end) {
        for (int i = 0; i <= 24; i++) {
            var p = start.lerp(end, i / 24.0);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    public static final class EchoPick extends PickaxeItem {
        public EchoPick() { super(TIER, 1, -2.8f, new Properties()); }
        @Override public int getMaxDamage(ItemStack stack) {
            return ForgeEquipmentState.durability(stack, getMaxDamage());
        }

        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            return speed(stack, super.getDestroySpeed(stack, state));
        }

        @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity user) {
            boolean mined = super.mineBlock(stack, level, state, pos, user);
            if (mined) queue(user, stack, pos, state);
            return mined;
        }
        @Override public InteractionResult useOn(UseOnContext context) {
            var player = context.getPlayer();
            var pick = context.getItemInHand();
            if (player == null || !player.isShiftKeyDown() || player.isSpectator() || !player.mayBuild()
                    || !InlayCore.AMPLIFY.active(pick) || player.getCooldowns().isOnCooldown(this)
                    || !context.getLevel().mayInteract(player, context.getClickedPos())) return InteractionResult.PASS;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (ForgeEquipmentState.stored(pick) < 25) {
                return InteractionResult.FAIL;
            }
            // Throttle empty searches as well, but only a visible answer costs liquid.
            player.getCooldowns().addCooldown(this, 30);
            if (!seek(level, context)) return InteractionResult.FAIL;
            ForgeEquipmentState.spend(level, pick, 25, level.getGameTime());
            return InteractionResult.CONSUME;
        }
    }

    public static final class Axe extends AxeItem {
        public Axe() { super(TIER, 5.5f, -3, new Properties()); }
        @Override public int getMaxDamage(ItemStack stack) {
            return ForgeEquipmentState.durability(stack, getMaxDamage());
        }

        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            return speed(stack, super.getDestroySpeed(stack, state));
        }

        @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity user) {
            boolean mined = super.mineBlock(stack, level, state, pos, user);
            if (mined) queue(user, stack, pos, state);
            return mined;
        }
    }

    public static final class Shovel extends ShovelItem {
        public Shovel() { super(TIER, 1.5f, -3, new Properties()); }
        @Override public int getMaxDamage(ItemStack stack) {
            return ForgeEquipmentState.durability(stack, getMaxDamage());
        }

        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            return speed(stack, super.getDestroySpeed(stack, state));
        }

        @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity user) {
            boolean mined = super.mineBlock(stack, level, state, pos, user);
            if (mined) queue(user, stack, pos, state);
            return mined;
        }
    }

    public static final class Hoe extends HoeItem {
        public Hoe() { super(TIER, -2, -1, new Properties()); }
        @Override public int getMaxDamage(ItemStack stack) {
            return ForgeEquipmentState.durability(stack, getMaxDamage());
        }

        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            return speed(stack, super.getDestroySpeed(stack, state));
        }

        @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity user) {
            boolean mined = super.mineBlock(stack, level, state, pos, user);
            if (mined) queue(user, stack, pos, state);
            return mined;
        }
    }

    public static final class WaveSword extends SwordItem {
        public WaveSword() { super(TIER, 3, -2.3f, new Properties()); }
        @Override public int getMaxDamage(ItemStack stack) {
            return ForgeEquipmentState.durability(stack, getMaxDamage());
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                    || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(stack);
            if (!ready(stack)) {
                return InteractionResultHolder.fail(stack);
            }
            if (level instanceof ServerLevel server && ForgeEquipmentState.spend(level, stack, WAVE_COST, server.getGameTime())) {
                player.getCooldowns().addCooldown(this, 24);
                cast(server, player, stack);
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        private static void cast(ServerLevel level, Player player, ItemStack stack) {
            var start = player.getEyePosition();
            var delta = player.getLookAngle().scale(12);
            var end = level.clip(new ClipContext(start, start.add(delta), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
            var hit = ProjectileUtil.getEntityHitResult(player, start, end, player.getBoundingBox()
                    .expandTowards(delta).inflate(1), entity -> entity instanceof Enemy && entity.isAlive()
                    && entity.isPickable() && !player.isAlliedTo(entity), start.distanceToSqr(end));
            if (hit != null) {
                end = hit.getLocation();
                if (hit.getEntity() instanceof LivingEntity target
                        && target.hurt(level.damageSources().thrown(player, player), InlayCore.AMPLIFY.active(stack) ? 9 : 6)) {
                    InlayCore.strike(stack, player, target);
                }
            }
            trace(level, start, end);
        }
    }
}
