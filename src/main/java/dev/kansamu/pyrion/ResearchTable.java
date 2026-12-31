package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class ResearchTable extends BaseEntityBlock {
    private static final MapCodec<ResearchTable> CODEC = MapCodec.unit(ResearchTable::new);
    private static final VoxelShape SLAB = box(0, 13, 0, 16, 16, 16);

    ResearchTable() {
        super(Properties.of().strength(1.5f).sound(PyrionSounds.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false)
                .setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override protected MapCodec<ResearchTable> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Top(pos, state); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState();
        for (var side : Direction.Plane.HORIZONTAL) {
            var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), neighbor.is(this));
        }
        return state;
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                                LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side.getAxis().isHorizontal()
                ? state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), neighbor.is(this)) : state;
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        var rotated = state;
        for (var side : Direction.Plane.HORIZONTAL) {
            rotated = rotated.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotation.rotate(side)),
                    state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        }
        return rotated;
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(NORTH, state.getValue(SOUTH)).setValue(SOUTH, state.getValue(NORTH));
            case FRONT_BACK -> state.setValue(WEST, state.getValue(EAST)).setValue(EAST, state.getValue(WEST));
            case NONE -> state;
        };
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = SLAB;
        if (!state.getValue(NORTH)) shape = Shapes.or(shape, box(1, 10, 1, 15, 13, 4));
        if (!state.getValue(SOUTH)) shape = Shapes.or(shape, box(1, 10, 12, 15, 13, 15));
        if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 10, 1, 4, 13, 15));
        if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 10, 1, 15, 13, 15));
        if (!state.getValue(NORTH)) {
            if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 0, 1, 4, 11, 4));
            if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 0, 1, 15, 11, 4));
        }
        if (!state.getValue(SOUTH)) {
            if (!state.getValue(WEST)) shape = Shapes.or(shape, box(1, 0, 12, 4, 11, 15));
            if (!state.getValue(EAST)) shape = Shapes.or(shape, box(12, 0, 12, 15, 11, 15));
        }
        return shape;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(Pyrion.JOURNAL.get()) && level.getBlockEntity(pos) instanceof Top top) {
            if (level instanceof ServerLevel server) {
                WorkshopGuide.consult(player, ResearchSession.page(server, top, top.target(hit), player));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(asItem()) || player.isShiftKeyDown() || !player.mayBuild()
                || !(level.getBlockEntity(pos) instanceof Top top)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            var target = top.target(hit);
            if (target != null && ItemStack.isSameItemSameComponents(target.sample, stack)) {
                return ItemInteractionResult.SUCCESS;
            }
            var spot = top.spot(hit, stack, target);
            // A specimen aimed at its tool belongs beside it. Never trade the tool away by accident.
            var owner = target == null ? top : target.top;
            if ((target != null || spot == null) && owner.pairsWith(stack, target)) {
                spot = owner.beside(hit, stack);
                target = null;
            }
            if (spot == null) return ItemInteractionResult.FAIL;
            boolean returnToHand = target != null && !canStore(player, target.sample);
            if (returnToHand && (player.hasInfiniteMaterials() || stack.getCount() != 1)) {
                return ItemInteractionResult.FAIL;
            }
            var item = stack.consumeAndReturn(1, player);
            var piece = new ResearchPiece(spot.owner, spot.x, spot.z, player.getDirection(), item);
            if (target != null) {
                var previous = target.top.remove(target);
                if (returnToHand) player.setItemInHand(hand, previous);
                else player.getInventory().placeItemBackInInventory(previous);
            }
            spot.owner.pieces.add(piece);
            spot.owner.changed();
            if (item.is(Pyrion.REED_SPRING.get())) FieldJournal.observe(player, FieldStudy.RESONANCE);
            if (item.is(Pyrion.CRYSTAL.get())) FieldJournal.observe(player, FieldStudy.APPARITION);
            level.playSound(null, pos, item.is(Pyrion.CRUCIBLE.get()) ? AudioBank.get("book.placepot")
                    : ResearchSession.instrument(item) ? AudioBank.get("book.fix") : AudioBank.get("book.sample"),
                    SoundSource.BLOCKS, .45f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // Inventory returns can spill onto the ground. Check space before removing a piece cancels its study.
    private static boolean canStore(Player player, ItemStack sample) {
        var inventory = player.getInventory();
        int remaining = sample.getCount();
        int limit = inventory.getMaxStackSize(sample);
        for (var slot : inventory.items) {
            if (slot.isEmpty()) remaining -= limit;
            else if (ItemStack.isSameItemSameComponents(slot, sample)) remaining -= Math.max(0, limit - slot.getCount());
            if (remaining <= 0) return true;
        }
        var offhand = player.getOffhandItem();
        return ItemStack.isSameItemSameComponents(offhand, sample) && offhand.getCount() + remaining <= limit;
    }

    // Sneaking normally bypasses block use when either hand holds an item, including a shield.
    static void takeSample(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.mayBuild()
                || player.isSpectator() || event.getItemStack().is(Pyrion.RESEARCH_TABLE.get().asItem())) return;
        var level = event.getLevel();
        var pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof Top top)) return;
        var target = top.target(event.getHitVec());
        if (target == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!level.isClientSide) {
            if (!player.getMainHandItem().isEmpty() && !canStore(player, target.sample)) return;
            var sample = target.top.remove(target);
            if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, sample);
            else player.getInventory().placeItemBackInInventory(sample);
            level.playSound(null, pos, sample.is(Pyrion.CRUCIBLE.get()) ? AudioBank.get("book.recover")
                    : PyrionSounds.RESEARCH_LIFT.get(), SoundSource.BLOCKS, .4f, 1f);
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof Top top)) {
            return InteractionResult.PASS;
        }
        var piece = top.target(hit);
        boolean direct = piece != null;
        if (piece == null && hit.getDirection() == Direction.UP) piece = top.singleInstrument();
        if (piece == null && hit.getDirection() == Direction.UP && !top.pieces.isEmpty()) {
            // A clear spot on the desk, including the built-in quill, addresses the nearest loose specimen.
            piece = top.pieces.stream().filter(item -> item.session == null)
                    .min(java.util.Comparator.comparingDouble(item -> item.position().distanceToSqr(hit.getLocation())))
                    .orElse(null);
        }
        if (piece == null) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            if (piece.sample.is(Pyrion.RESEARCH_NOTE.get()) && piece.session == null) {
                if (ResearchNote.blank(piece.sample)) {
                    if (player instanceof ServerPlayer author) ResearchNoteMenu.write(author, piece);
                } else {
                    player.setItemInHand(InteractionHand.MAIN_HAND, piece.top.remove(piece));
                    level.playSound(null, pos, PyrionSounds.RESEARCH_LIFT.get(), SoundSource.BLOCKS, .4f, 1f);
                }
            } else if (piece.sample.is(Pyrion.FIELD_FLASK.get()) && piece.session == null
                    && server.getBlockEntity(piece.top.getBlockPos().below()) instanceof Tank tank) {
                FieldFlask.drawOnTable(player, piece, tank);
            } else {
                ResearchSession.start(server, piece, player);
                if (direct && piece.session == null && piece.sample.is(Pyrion.VIAL.get())) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, piece.top.remove(piece));
                    level.playSound(null, pos, PyrionSounds.RESEARCH_LIFT.get(), SoundSource.BLOCKS, .4f, 1f);
                    return InteractionResult.SUCCESS;
                }
                if (piece.session == null && top.singleInstrument() == null
                        && WorkshopKnowledge.study(player, new ItemStack(Pyrion.CRUCIBLE.get()), piece.sample)) {
                    if (WorkshopKnowledge.consumeSpecimen(piece.sample)) piece.top.remove(piece);
                    else piece.animate(ResearchPlan.Motion.INSCRIBE, 28, level.getGameTime());
                    level.playSound(null, pos, AudioBank.get("book.learn"), SoundSource.BLOCKS, .55f, 1f);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof Top top)) return;
        // An infusion may consume a neighbour on the same tabletop.
        for (var piece : List.copyOf(top.pieces)) {
            if (piece.session != null) piece.session.advance(level, piece);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Top top) {
            top.cancelAll();
            for (var piece : top.pieces) Block.popResource(level, pos, piece.sample);
            top.pieces.clear();
        }
        super.onRemove(state, level, pos, next, moving);
    }

    record Spot(Top owner, int x, int z) {}

    static final class Top extends BlockEntity {
        final List<ResearchPiece> pieces = new ArrayList<>();

        Top(BlockPos pos, BlockState state) { super(Pyrion.RESEARCH_TOP.get(), pos, state); }

        Top neighbor(int dx, int dz) {
            if (dx == 0 && dz == 0) return this;
            var pos = worldPosition.offset(dx, 0, dz);
            return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof Top other ? other : null;
        }

        ResearchPiece singleInstrument() {
            ResearchPiece tool = null;
            for (var piece : pieces) {
                if (!ResearchSession.instrument(piece.sample)) continue;
                if (tool != null) return null;
                tool = piece;
            }
            return tool;
        }

        private boolean pairsWith(ItemStack stack, ResearchPiece target) {
            boolean tool = ResearchSession.instrument(stack);
            for (var piece : pieces) {
                if (target != null && piece != target) continue;
                var instrument = tool ? stack : piece.sample;
                var sample = tool ? piece.sample : stack;
                if (ResearchSession.instrument(instrument) && WorkshopKnowledge.topic(instrument, sample) != null) return true;
            }
            return false;
        }

        private Spot beside(BlockHitResult hit, ItemStack stack) {
            // Try each quarter without disturbing an existing arrangement or an adjoining desk.
            Spot closest = null;
            double best = Double.POSITIVE_INFINITY;
            for (int x = 4; x <= 12; x += 8) {
                for (int z = 4; z <= 12; z += 8) {
                    var point = worldPosition.getCenter().add((x - 8) / 16.0, .5, (z - 8) / 16.0);
                    double distance = point.distanceToSqr(hit.getLocation());
                    if (distance >= best) continue;
                    var candidate = spot(new BlockHitResult(point, Direction.UP, worldPosition, false), stack, null);
                    if (candidate == null) continue;
                    best = distance;
                    closest = candidate;
                }
            }
            if (closest != null) return closest;
            // Prefer free space beyond a seam over nudging something the player has placed.
            boolean joined = false;
            for (var side : Direction.Plane.HORIZONTAL) {
                var other = neighbor(side.getStepX(), side.getStepZ());
                if (other == null) continue;
                joined = true;
                var candidate = other.spot(hit, stack, null);
                if (candidate != null) return candidate;
            }
            // One centred object otherwise blocks all four corners of a small starter table.
            if (joined || pieces.size() != 1 || pieces.getFirst().session != null || pieces.getFirst().radius != 4) return null;
            var first = pieces.getFirst();
            int x = first.x <= 8 ? 4 : 12;
            int z = first.z <= 8 ? 4 : 12;
            pieces.set(0, new ResearchPiece(this, x, z, first.facing, first.sample));
            return new Spot(this, 16 - x, z);
        }

        // A book can straddle a joint. Either half must pick up the same object.
        ResearchPiece target(BlockHitResult hit) {
            double x = (hit.getLocation().x - worldPosition.getX()) * 16;
            double z = (hit.getLocation().z - worldPosition.getZ()) * 16;
            for (int dx = x < 6 ? -1 : 0; dx <= (x >= 10 ? 1 : 0); dx++) {
                for (int dz = z < 6 ? -1 : 0; dz <= (z >= 10 ? 1 : 0); dz++) {
                    var owner = neighbor(dx, dz);
                    if (owner == null) continue;
                    for (var piece : owner.pieces) {
                        if (Math.abs(piece.x + dx * 16 - x) < piece.radius
                                && Math.abs(piece.z + dz * 16 - z) < piece.radius) return piece;
                    }
                }
            }
            return null;
        }

        Spot spot(BlockHitResult hit, ItemStack stack, ResearchPiece target) {
            if (target != null && target.top != this) return target.top.spot(hit, stack, target);
            int radius = ResearchPiece.radius(stack);
            int x = target == null ? (int) Math.round((hit.getLocation().x - worldPosition.getX()) * 16) : target.x;
            int z = target == null ? (int) Math.round((hit.getLocation().z - worldPosition.getZ()) * 16) : target.z;
            x = Math.clamp(x, neighbor(-1, 0) == null ? radius : 0, neighbor(1, 0) == null ? 16 - radius : 15);
            z = Math.clamp(z, neighbor(0, -1) == null ? radius : 0, neighbor(0, 1) == null ? 16 - radius : 15);
            int cornerX = x < radius ? -1 : x > 16 - radius ? 1 : 0;
            int cornerZ = z < radius ? -1 : z > 16 - radius ? 1 : 0;
            if (cornerX != 0 && cornerZ != 0 && neighbor(cornerX, cornerZ) == null) {
                z = Math.clamp(z, radius, 16 - radius);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var owner = neighbor(dx, dz);
                    if (owner == null) continue;
                    for (var piece : owner.pieces) {
                        if (piece == target) continue;
                        int gap = radius + piece.radius;
                        if (Math.abs(piece.x + dx * 16 - x) < gap && Math.abs(piece.z + dz * 16 - z) < gap) return null;
                    }
                }
            }
            return new Spot(this, x, z);
        }

        private void cancelAll() {
            for (var piece : pieces) if (piece.session != null) piece.session.cancel();
        }

        @Override public void onChunkUnloaded() {
            cancelAll();
            super.onChunkUnloaded();
        }

        @Override public void setRemoved() {
            cancelAll();
            super.setRemoved();
        }

        ItemStack remove(ResearchPiece piece) {
            if (piece.session != null) piece.session.cancel();
            if (!pieces.remove(piece)) return ItemStack.EMPTY;
            changed();
            return piece.sample;
        }

        ResearchPiece transmute(ResearchPiece piece, ItemStack result) {
            int index = pieces.indexOf(piece);
            var replacement = new ResearchPiece(this, piece.x, piece.z, piece.facing, result);
            pieces.set(index, replacement);
            changed();
            return replacement;
        }

        private void changed() {
            setChanged();
            sync();
        }

        void sync() {
            if (!isRemoved() && level != null && level.hasChunkAt(worldPosition)) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        private ListTag samples(HolderLookup.Provider registries, boolean client) {
            var list = new ListTag();
            for (var piece : pieces) list.add(piece.save(registries, client));
            return list;
        }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.put("Samples", samples(registries, false));
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            cancelAll();
            pieces.clear();
            if (!tag.contains("Samples")) {
                var old = ItemStack.parseOptional(registries, tag.getCompound("Sample"));
                if (!old.isEmpty()) pieces.add(new ResearchPiece(this, 8, 8, Direction.NORTH, old));
                return;
            }
            var list = tag.getList("Samples", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                var piece = ResearchPiece.read(this, list.getCompound(i), registries);
                if (piece != null) pieces.add(piece);
            }
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            var tag = new CompoundTag();
            tag.put("Samples", samples(registries, true));
            return tag;
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
