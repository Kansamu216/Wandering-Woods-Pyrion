package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidUtil;

class ForgingTableBlock extends WorkshopFrame {
    private static final MapCodec<ForgingTableBlock> CODEC = simpleCodec(ForgingTableBlock::new);

    ForgingTableBlock() { this(settings()); }

    private ForgingTableBlock(Properties properties) { super(properties, 3, 2, 3); }

    @Override protected MapCodec<ForgingTableBlock> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) == anchor ? new ForgingTable(pos, state) : WorkshopPort.create(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.FORGING_BE.get(), ForgingTable::tick);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || stack.is(Pyrion.WRENCH.get()) || stack.is(Pyrion.BUCKET.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(machine(level, pos) instanceof ForgingTable table)) return ItemInteractionResult.FAIL;
        if (!level.isClientSide && !player.isSpectator()) {
            if (!collect(table, player)) feedOne(table, player, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void feedOne(ForgingTable table, Player player, ItemStack stack) {
        for (int slot = 0; slot < ForgingTable.OUTPUT; slot++) {
            if (!table.automation.insertItem(slot, stack.copyWithCount(1), false).isEmpty()) continue;
            stack.consume(1, player);
            return;
        }
    }

    private static boolean collect(ForgingTable table, Player player) {
        var result = table.inventory.removeItem(ForgingTable.OUTPUT, Integer.MAX_VALUE);
        if (result.isEmpty()) return false;
        player.getInventory().placeItemBackInInventory(result);
        return true;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && machine(level, pos) instanceof ForgingTable machine) {
            if (player.isShiftKeyDown() || player.isSpectator()) {
                player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new ForgingMenu(id, inv, machine.inventory, machine.data), getName()));
            } else {
                collect(machine, player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void fillBucket(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Pyrion.BUCKET.get())) return;
        Level level = event.getLevel();
        if (!(machine(level, event.getPos()) instanceof ForgingTable device)) return;
        if (!level.isClientSide) {
            if (!FluidUtil.interactWithFluidHandler(event.getEntity(), event.getHand(), device.inlet)) {
                WorkshopReading.note(event.getEntity(), Pyrion.WRENCH.get(), event.getPos(), Component.translatable(
                        "screen.pyrion.buffer", device.data.get(0), ForgingTable.CAPACITY));
            }
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    static final int STRIKE = 1;

    @Override public boolean triggerEvent(BlockState state, Level world, BlockPos pos, int id, int data) {
        if (id != STRIKE) return super.triggerEvent(state, world, pos, id, data);
        if (state.getValue(CELL) != anchor) return false;
        if (world.isClientSide) {
            if (world.getBlockEntity(pos) instanceof ForgingTable table) table.seatHammer(data);
            strike(world, pos, state, ForgingPlan.Operation.fromEvent(data), ForgingPlan.Operation.strikeNumber(data));
        }
        return true;
    }

    private static void strike(Level world, BlockPos pos, BlockState state, ForgingPlan.Operation operation, int strike) {
        var front = state.getValue(FACING);
        var hit = WorkshopMotion.impact(pos, front);
        if (operation == ForgingPlan.Operation.ROLLING) {
            float surface = WorkshopMotion.ANVIL_Y + WorkshopMotion.billet(strike).height();
            hit = hit.add(0, (surface - WorkshopMotion.BILLET_Y) / 16, 0);
        }
        var random = world.getRandom();
        boolean crystal = operation == ForgingPlan.Operation.INLAY;
        float pitch = .93f + random.nextFloat() * .09f + .025f * strike;
        var sound = crystal ? PyrionSounds.WORKSHOP_INLAY.get() : PyrionSounds.WORKSHOP_STRIKE.get();
        WorkshopAudio.impact(world, hit, sound, pitch);
        if (crystal) return;
        int sparks = operation == ForgingPlan.Operation.ROLLING ? 14 : 6;
        for (int i = 0; i < sparks; i++) {
            double angle = (i + random.nextDouble()) * 2 * Math.PI / sparks;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            double speed = .1 + .14 * random.nextDouble();
            world.addParticle(Pyrion.FORGE_SPARK.get(), hit.x + .32 * dx, hit.y, hit.z + .32 * dz,
                    speed * dx, .036 + .085 * random.nextDouble(), speed * dz);
        }
    }
}
