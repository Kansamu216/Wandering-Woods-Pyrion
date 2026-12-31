package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The shelf and kettle store the physical samples seen in the world. Neither ticks while idle. */
final class Apothecary extends BaseEntityBlock {
    static final int BREW_TIME = 80;
    static final int DOSE = 125;
    static final int WATER = 250;
    static final int BUCKET_WATER = 3 * WATER;
    static final int CAPACITY = 1000;
    private static final VoxelShape FRONT = box(0, 0, 4, 16, 16, 12);
    private static final VoxelShape SIDE = box(4, 0, 0, 12, 16, 16);
    private static final VoxelShape BELLY = Shapes.or(box(3, 0, 3, 13, 3.25, 13),
            box(2, 3.25, 2, 14, 10.5, 14), box(4, 4.25, 1, 12, 9.25, 15),
            box(1, 4.25, 4, 15, 9.25, 12), box(2.5, 10.5, 2.5, 13.5, 12.5, 13.5));
    private static final VoxelShape POT_X = Shapes.or(BELLY, box(0, 8.5, 6, 16, 12.5, 10));
    private static final VoxelShape POT_Z = Shapes.or(BELLY, box(6, 8.5, 0, 10, 12.5, 16));
    private final boolean rack;

    Apothecary(boolean rack) {
        super(Properties.of().strength(1.5f).sound(rack ? PyrionSounds.WOOD : PyrionSounds.BRONZE)
                .noOcclusion().pushReaction(PushReaction.BLOCK));
        this.rack = rack;
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<Apothecary> codec() { return MapCodec.unit(() -> new Apothecary(rack)); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Contents(pos, state); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        var facing = state.getValue(HORIZONTAL_FACING);
        boolean acrossX = facing.getAxis() == Direction.Axis.Z;
        return rack ? (acrossX ? FRONT : SIDE) : (acrossX ? POT_X : POT_Z);
    }

    static int shelfSlot(BlockState state, BlockHitResult hit) {
        var local = hit.getLocation().subtract(hit.getBlockPos().getCenter());
        var across = state.getValue(HORIZONTAL_FACING).getCounterClockWise();
        double offset = across.getStepX() * local.x + across.getStepZ() * local.z;
        return (local.y < 0 ? 0 : 3) + (offset < -.14 ? 0 : offset > .14 ? 2 : 1);
    }

    // Keep the original vial and specimen indices so existing kettles and hoppers still work.
    static final int RECEIVER = 0, SOURCE = 1, CRYSTAL = 2, TOOL = 3;
    static final int BASE = 4, NOTE = 5;
    private static final int EXTRA_SOURCE = 6, EXTRA_RECEIVER = 7;
    static final int STEEP_TIME = BREW_TIME / 2;

    private static int ingredientSlot(Contents pot, ItemStack stack) {
        if (pot.mechanical()) {
            if (stack.is(Pyrion.RESEARCH_NOTE.get())) return NOTE;
            if (AdvancedBrewing.isBase(stack)) return BASE;
        }
        if (stack.is(Pyrion.CRYSTAL.get())) return CRYSTAL;
        if (Alchemy.Tool.of(stack) != null) return TOOL;
        var recipes = Alchemy.recipes();
        if (WorkshopMaterials.receiver(recipes.materialIngredient(stack))) return RECEIVER;
        return pot.accepts(SOURCE, stack) ? SOURCE : RECEIVER;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        return place(stack, state, level, pos, player, hand, hit);
    }

    static ItemInteractionResult place(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                       Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!player.mayBuild() || !(level.getBlockEntity(pos) instanceof Contents contents)) return ItemInteractionResult.FAIL;
        boolean rack = state.is(Pyrion.VIAL_RACK.get());
        if (!rack) {
            if (stack.is(Pyrion.JOURNAL.get())) {
                if (!level.isClientSide) WorkshopGuide.consult(player, contents.journalPage());
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            var potion = stack.get(DataComponents.POTION_CONTENTS);
            int water = stack.is(Items.WATER_BUCKET) ? (contents.mechanical() ? CAPACITY : BUCKET_WATER) :
                    stack.is(Items.POTION) && potion != null && potion.is(Potions.WATER) ? WATER : 0;
            if (water > 0) {
                if (contents.water + water > (contents.mechanical() ? CAPACITY : BUCKET_WATER)) {
                    // FAIL still lets vanilla pour the rejected bucket or drink the water bottle.
                    return contents.mechanical() ? ItemInteractionResult.FAIL : ItemInteractionResult.CONSUME_PARTIAL;
                }
                if (!level.isClientSide) {
                    var container = stack.is(Items.WATER_BUCKET) ? Items.BUCKET : Items.GLASS_BOTTLE;
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(container)));
                    contents.water += water;
                    contents.ingredientsChanged(contents.mechanical() ? null : player);
                    level.playSound(null, pos, AudioBank.get("brew.water"), SoundSource.BLOCKS, .48f, 1f);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            if (contents.mechanical() && stack.is(Pyrion.FIELD_FLASK.get())) {
                if (!level.isClientSide && !FluidUtil.tryFluidTransfer(contents.pyrionPort,
                        new FieldFlask.Reservoir(stack), DOSE, true).isEmpty()) {
                    level.playSound(null, pos, AudioBank.get("brew.reagent"), SoundSource.BLOCKS, .48f, 1f);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        int slot;
        if (rack) {
            slot = shelfSlot(state, hit);
            if (!(stack.is(Pyrion.VIAL.get()) || stack.getItem() instanceof SampleVial)
                    || !contents.items.get(slot).isEmpty()) return ItemInteractionResult.FAIL;
        } else {
            slot = ingredientSlot(contents, stack);
            if (!contents.accepts(slot, stack)) return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            contents.insert(slot, stack.consumeAndReturn(1, player), rack ? null : player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                          BlockHitResult hit) {
        return lift(state, level, pos, player, hit);
    }

    static InteractionResult lift(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty()
                || !(level.getBlockEntity(pos) instanceof Contents contents)) return InteractionResult.PASS;
        boolean rack = state.is(Pyrion.VIAL_RACK.get());
        int slot = rack ? shelfSlot(state, hit) : contents.takeSlot(player.isShiftKeyDown());
        if (slot < 0 || contents.items.get(slot).isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!rack && !contents.ready() && !player.isShiftKeyDown() && contents.hasIngredients()) {
                contents.begin(player);
                return InteractionResult.CONSUME;
            }
            boolean product = !rack && contents.ready() && slot == RECEIVER;
            var sample = rack ? contents.items.set(slot, ItemStack.EMPTY) : contents.take(slot);
            player.setItemInHand(InteractionHand.MAIN_HAND, sample);
            FieldJournal.receive(player, sample);
            contents.changed();
            level.playSound(null, pos, product ? AudioBank.get("brew.decant") : PyrionSounds.RESEARCH_LIFT.get(),
                    SoundSource.BLOCKS, .46f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                             BlockPos changed, boolean moving) {
        if (!rack && !level.isClientSide && changed.equals(pos.below())
                && level.getBlockEntity(pos) instanceof Contents pot && pot.due != 0 && !pot.heated()) {
            pot.cancelManual();
            pot.changed();
        }
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (rack || !(level.getBlockEntity(pos) instanceof Contents contents)) return;
        if (contents.due == 0) return;
        long remaining = contents.due - level.getGameTime();
        if (remaining > 0) {
            // A previous batch can leave an earlier scheduled tick at this position.
            level.scheduleTick(pos, this, (int) Math.min(remaining, BREW_TIME));
            return;
        }
        contents.due = 0;
        if (!contents.manualBatch()) {
            contents.cancelManual();
            contents.changed();
            return;
        }
        if (contents.progress < STEEP_TIME) {
            contents.progress = STEEP_TIME;
            contents.playToolSound();
            contents.startManual();
        } else {
            contents.finish();
        }
        contents.changed();
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Contents contents) {
            for (var stack : contents.items) if (!stack.isEmpty()) Block.popResource(level, pos, stack);
            contents.items.clear();
        }
        super.onRemove(state, level, pos, next, moving);
    }

    static final class Contents extends WorkshopMachine {
        final NonNullList<ItemStack> items;
        long due;
        int water;
        int pyrion;
        private final Inlet waterPort = new Inlet(true);
        private final Inlet pyrionPort = new Inlet(false);

        private boolean output;
        private String approvedNode = "";
        private String selectedProduct = "";
        private int portions;

        Contents(BlockPos pos, BlockState state) {
            super(Pyrion.APOTHECARY.get(), pos, state);
            items = NonNullList.withSize(state.is(Pyrion.VIAL_RACK.get()) ? 6 : 8, ItemStack.EMPTY);
        }

        boolean ready() { return output; }

        boolean mechanical() { return getBlockState().is(Pyrion.MECHANICAL_POT.get()); }

        Alchemy.Tool tool() { return Alchemy.Tool.of(items.get(TOOL)); }

        private AdvancedBrewing.Recipe advanced() {
            if (!mechanical() || items.get(BASE).isEmpty() || items.get(SOURCE).isEmpty() || items.get(RECEIVER).isEmpty()) {
                return null;
            }
            return AdvancedBrewing.find(items.get(SOURCE), items.get(RECEIVER), items.get(BASE));
        }

        int dose() {
            var recipe = advanced();
            return recipe == null ? DOSE : recipe.dose();
        }

        Item product() {
            if (!items.get(BASE).isEmpty()) {
                var recipe = advanced();
                return recipe == null ? null : recipe.product().get().asItem();
            }
            return Alchemy.recipes().product(items.get(SOURCE), items.get(RECEIVER), tool());
        }

        boolean hasIngredients() {
            return !items.get(CRYSTAL).isEmpty() || !items.get(SOURCE).isEmpty()
                    || !items.get(RECEIVER).isEmpty() || !items.get(BASE).isEmpty();
        }

        String journalPage() {
            var result = ready() ? items.get(RECEIVER).getItem() : product();
            var material = WorkshopMaterials.key(result);
            if (material != null) return FieldJournal.topicPage(material);
            var node = WorkshopKnowledge.required(result);
            if (node != null) return FieldJournal.topicPage(node);
            if (!ready()) {
                for (var batch : WorkshopMaterials.batches()) {
                    if (items.get(SOURCE).is(batch.source())) return FieldJournal.topicPage(batch.key());
                }
                var essence = Alchemy.recipes().extract(items.get(SOURCE), tool());
                if (essence != null) return FieldJournal.topicPage(essence.key());
                if (tool() != null && items.get(SOURCE).isEmpty()) return FieldJournal.topicPage(tool().example().key());
            }
            return mechanical() ? "kettle" : "desk";
        }

        String pendingResearch() {
            if (output || getBlockState().is(Pyrion.VIAL_RACK.get())) return null;
            var required = WorkshopKnowledge.required(product());
            if (required == null || approvedNode.equals(required) || required.equals(ResearchNote.topic(items.get(NOTE)))) return null;
            return required;
        }

        private boolean selected(Item result, String topic) {
            return (selectedProduct.isEmpty() || selectedProduct.equals(BuiltInRegistries.ITEM.getKey(result).toString()))
                    && (topic == null || topic.equals(WorkshopKnowledge.required(result)));
        }

        private boolean hasStage() {
            if (output || items.get(SOURCE).isEmpty()) return false;
            var result = product();
            if (result == null) return false;
            var note = items.get(NOTE);
            if (!note.isEmpty()) return selected(result, ResearchNote.topic(note));
            return selected(result, null) && pendingResearch() == null;
        }

        private void begin(Player player) {
            if (due != 0 || output || player.isSpectator() || product() == null) return;
            if (!mechanical() && (!heated() || completePortions() == 0)) return;
            var required = pendingResearch();
            if (required != null) {
                if (!items.get(NOTE).isEmpty() || !WorkshopKnowledge.known(player).contains(required)) return;
                approvedNode = required;
            }
            if (mechanical()) {
                startCycle();
            } else {
                portions = completePortions();
                startManual();
                if (due > 0) level.playSound(null, worldPosition, AudioBank.get("brew.mix"),
                        SoundSource.BLOCKS, .48f, 1f);
            }
            changed();
        }

        boolean accepts(int slot, ItemStack stack) {
            if (output || due != 0 || stack.isEmpty() || slot < 0 || slot > NOTE) return false;
            var existing = items.get(slot);
            if (!existing.isEmpty()) {
                return !mechanical() && slot <= CRYSTAL && existing.getCount() < Math.min(3, existing.getMaxStackSize())
                        && ItemStack.isSameItemSameComponents(existing, stack);
            }
            if (slot == CRYSTAL) return !mechanical() && stack.is(Pyrion.CRYSTAL.get());
            var source = slot == SOURCE ? stack : items.get(SOURCE);
            var receiver = slot == RECEIVER ? stack : items.get(RECEIVER);
            var base = slot == BASE ? stack : items.get(BASE);
            var tool = slot == TOOL ? Alchemy.Tool.of(stack) : tool();
            if (slot == TOOL && (tool == null || !source.isEmpty() && !receiver.isEmpty())) return false;
            var note = slot == NOTE ? stack : items.get(NOTE);
            var topic = note.isEmpty() ? null : ResearchNote.topic(note);
            if (slot == NOTE && (!mechanical() || progress != 0 || !WorkshopKnowledge.valid(topic))) return false;

            // An empty slot is a wildcard only if some permitted recipe can still fill it.
            if (mechanical()) {
                for (var recipe : AdvancedBrewing.recipes()) {
                    if (recipe.matches(source, receiver, base) && selected(recipe.product().get().asItem(), topic)) return true;
                }
            }
            return base.isEmpty() && Alchemy.recipes().canComplete(source, receiver, tool, result -> selected(result, topic));
        }

        int takeSlot(boolean sneaking) {
            if (sneaking && !items.get(NOTE).isEmpty()) return NOTE;
            if (output) return RECEIVER;
            if (!items.get(CRYSTAL).isEmpty()) return CRYSTAL;
            if (!items.get(BASE).isEmpty()) return BASE;
            if (!items.get(RECEIVER).isEmpty()) return RECEIVER;
            if (!items.get(SOURCE).isEmpty()) return SOURCE;
            if (!items.get(TOOL).isEmpty()) return TOOL;
            return NOTE;
        }

        private void cancelManual() {
            due = 0;
            portions = 0;
            progress = 0;
            approvedNode = "";
        }

        ItemStack take(int slot) {
            if (slot == NOTE) {
                selectedProduct = "";
                approvedNode = "";
                progress = 0;
                publish(BREW_TIME, 0);
                return items.set(NOTE, ItemStack.EMPTY);
            }
            if (output) {
                // Finish draining returns before exposing unspent manual ingredients again.
                var returned = items.set(SOURCE, ItemStack.EMPTY);
                var result = items.set(RECEIVER, returned);
                output = !returned.isEmpty();
                if (!output) {
                    items.set(SOURCE, items.set(EXTRA_SOURCE, ItemStack.EMPTY));
                    items.set(RECEIVER, items.set(EXTRA_RECEIVER, ItemStack.EMPTY));
                }
                return result;
            }
            cancelManual();
            if (mechanical()) publish(BREW_TIME, 0);
            return items.set(slot, ItemStack.EMPTY);
        }

        boolean heated() {
            var below = worldPosition.below();
            var state = level.getBlockState(below);
            return state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                    || level.getFluidState(below).is(net.minecraft.tags.FluidTags.LAVA)
                    || (state.is(BlockTags.CAMPFIRES) || state.getBlock() instanceof net.minecraft.world.level.block.AbstractFurnaceBlock)
                    && state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
        }

        boolean manualSupplies() {
            return water >= WATER && items.get(CRYSTAL).is(Pyrion.CRYSTAL.get());
        }

        private int completePortions() {
            int count = Math.min(3, Math.min(water / WATER, items.get(CRYSTAL).getCount()));
            count = Math.min(count, items.get(SOURCE).getCount());
            if (!items.get(SOURCE).is(Items.INK_SAC)) count = Math.min(count, items.get(RECEIVER).getCount());
            return count;
        }

        boolean manualBatch() {
            return !mechanical() && portions > 0 && completePortions() >= portions
                    && items.get(CRYSTAL).is(Pyrion.CRYSTAL.get()) && heated() && hasStage();
        }

        private void insert(int slot, ItemStack item, Player player) {
            var existing = items.get(slot);
            if (existing.isEmpty()) items.set(slot, item);
            else existing.grow(item.getCount());
            if (slot == NOTE) approvedNode = "";
            ingredientsChanged(player);
            boolean rack = getBlockState().is(Pyrion.VIAL_RACK.get());
            if (player != null || rack) {
                var sound = rack ? PyrionSounds.RESEARCH_PLACE.get() : switch (slot) {
                    case CRYSTAL -> AudioBank.get("brew.addcrystal");
                    case TOOL -> AudioBank.get("book.fix");
                    case NOTE -> AudioBank.get("book.page");
                    default -> item.getItem() instanceof SampleVial ? AudioBank.get("brew.reagent")
                            : AudioBank.get("book.sample");
                };
                level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, .48f, 1f);
            }
        }

        void startManual() {
            if (due != 0 || !manualBatch()) return;
            int delay = progress < STEEP_TIME ? STEEP_TIME : BREW_TIME - STEEP_TIME;
            due = level.getGameTime() + delay;
            level.scheduleTick(worldPosition, getBlockState().getBlock(), delay);
        }

        private void startCycle() {
            if (!mechanical() || !hasStage()) return;
            if (!items.get(NOTE).isEmpty()) selectedProduct = BuiltInRegistries.ITEM.getKey(product()).toString();
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }

        private void ingredientsChanged(Player player) {
            if (mechanical()) {
                if (player != null && items.get(NOTE).isEmpty()) begin(player);
                else startCycle();
            }
            changed();
        }

        private void playToolSound() {
            var tool = tool();
            if (tool == null) return;
            var sound = switch (tool) {
                case ROOT -> AudioBank.get("brew.rootmesh");
                case PRISM -> AudioBank.get("brew.prism");
                case STILL -> AudioBank.get("brew.steam");
            };
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, .44f, 1f);
        }

        private SoundEvent finishSound(ItemStack products) {
            var essence = Alchemy.Essence.of(products);
            if (essence == null) return products.getItem() instanceof SampleVial
                    ? AudioBank.get("brew.seal") : AudioBank.get("brew.extract");
            return switch (essence) {
                case EMBER -> AudioBank.get("brew.warm");
                case GUIDE -> AudioBank.get("brew.guide");
                case BUBBLE -> AudioBank.get("brew.bubble");
                case DREAM -> AudioBank.get("brew.dream");
                default -> tool() == Alchemy.Tool.STILL ? AudioBank.get("brew.drip") : AudioBank.get("brew.extract");
            };
        }

        private void finish() {
            var result = product();
            if (result == null) return;
            int count = mechanical() ? 1 : portions;
            int bottles = WorkshopMaterials.returnedVials(items.get(SOURCE).getItem(), items.get(RECEIVER).getItem(), result);
            water -= WATER * count;
            if (mechanical()) pyrion -= dose();
            else items.get(CRYSTAL).shrink(count);
            approvedNode = "";
            portions = 0;
            items.set(BASE, ItemStack.EMPTY);
            items.get(SOURCE).shrink(count);
            if (!items.get(RECEIVER).isEmpty()) items.get(RECEIVER).shrink(count);
            var returns = bottles == 0 ? ItemStack.EMPTY : new ItemStack(Pyrion.VIAL.get(), bottles * count);
            var products = new ItemStack(result, WorkshopMaterials.yieldCount(result) * count);
            items.set(EXTRA_SOURCE, items.set(SOURCE, returns));
            items.set(EXTRA_RECEIVER, items.set(RECEIVER, products));
            output = true;
            progress = 0;
            level.playSound(null, worldPosition, finishSound(products), SoundSource.BLOCKS, .58f, 1f);
        }

        void mix() {
            if (!hasStage()) return;
            int cost = dose();
            var front = getBlockState().getValue(HORIZONTAL_FACING);
            if (water < WATER) pull(WorkshopFrame.portNeighbor(this, MechanicalBrewPot.WATER_CELL,
                    front.getClockWise()), front.getClockWise(), waterPort, WATER - water);
            if (pyrion < cost) pull(WorkshopFrame.rearNeighbor(this), front.getOpposite(), pyrionPort, cost - pyrion);
            boolean running = water >= WATER && pyrion >= cost
                    && MechanicalDrive.input(this, MechanicalDrive.loadFor(getBlockState())).running();
            if (running && advance(1, BREW_TIME)) {
                finish();
                publish(BREW_TIME, 0);
                return;
            }
            // Let the last pour finish and avoid replaying the cue when power resumes.
            if (running && progress == STEEP_TIME / 2) {
                level.playSound(null, worldPosition, AudioBank.get("brew.mix"), SoundSource.BLOCKS, .48f, 1f);
            }
            if (running && progress == STEEP_TIME + 5) playToolSound();
            if (!hasStage()) {
                publish(BREW_TIME, 0);
                return;
            }
            publish(BREW_TIME, running ? 1 : 0);
            level.scheduleTick(worldPosition, getBlockState().getBlock(), running ? 1 : 5);
        }

        private void pull(BlockPos pos, Direction side, Inlet inlet, int missing) {
            if (pos == null) return;
            if (inlet.waterOnly && level.getFluidState(pos).isSourceOfType(Fluids.WATER)) {
                inlet.fill(new FluidStack(Fluids.WATER, missing), FluidAction.EXECUTE);
                return;
            }
            var source = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.getOpposite());
            if (source != null) FluidUtil.tryFluidTransfer(inlet, source, inlet.dose(missing), true);
        }

        private boolean available() {
            return !isRemoved() && level != null && level.isLoaded(worldPosition)
                    && level.getBlockEntity(worldPosition) == this;
        }

        IFluidHandler inlet(WorkshopFace face) {
            return face == WorkshopFace.WATER_IN ? waterPort : pyrionPort;
        }
        private final class Inlet implements IFluidHandler {
            private final boolean waterOnly;
            Inlet(boolean waterOnly) { this.waterOnly = waterOnly; }

            private int amount() { return waterOnly ? water : pyrion; }
            private FluidStack dose(int quantity) {
                return new FluidStack(waterOnly ? Fluids.WATER : Pyrion.SOURCE.get(), quantity);
            }
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int index) {
                return index == 0 && available() && amount() > 0 ? dose(amount()) : FluidStack.EMPTY;
            }
            @Override public int getTankCapacity(int index) { return index == 0 ? CAPACITY : 0; }
            @Override public boolean isFluidValid(int index, FluidStack stack) {
                return index == 0 && FluidStack.isSameFluidSameComponents(stack, dose(1));
            }
            @Override public int fill(FluidStack resource, FluidAction action) {
                if (!available() || !isFluidValid(0, resource)) return 0;
                int accepted = Math.min(resource.getAmount(), CAPACITY - amount());
                if (action.execute() && accepted > 0 && !level.isClientSide) {
                    if (waterOnly) water += accepted;
                    else pyrion += accepted;
                    changed();
                }
                return accepted;
            }
            @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        }

        IItemHandler port(WorkshopFace face, Direction side) {
            return new Port(face, side);
        }
        private final class Port implements IItemHandler {
            private final WorkshopFace face;
            private final Direction side;
            private final Direction facing = getBlockState().getValue(HORIZONTAL_FACING);

            private boolean connected() {
                if (!available() || getBlockState().getValue(HORIZONTAL_FACING) != facing) return false;
                if (side == null) return true;
                var frame = Pyrion.MECHANICAL_POT.get();
                int cell = side == Direction.UP ? MechanicalBrewPot.HOPPER : MechanicalBrewPot.WATER_CELL;
                return WorkshopFrame.machine(level, frame.location(worldPosition, facing, cell)) == Contents.this;
            }

            Port(WorkshopFace face, Direction side) {
                this.face = face;
                this.side = side;
            }

            @Override public int getSlots() { return face == WorkshopFace.PRODUCT ? 1 : 3; }
            @Override public int getSlotLimit(int slot) {
                return slot == RECEIVER && output && face != WorkshopFace.FEED ? items.getFirst().getMaxStackSize() : 1;
            }

            @Override public ItemStack getStackInSlot(int slot) {
                if (!connected() || slot < 0 || slot >= getSlots()) return ItemStack.EMPTY;
                if (face == WorkshopFace.PRODUCT && !output || face == WorkshopFace.FEED && output) return ItemStack.EMPTY;
                if (output && slot != RECEIVER) return ItemStack.EMPTY;
                return items.get(slot == 2 ? BASE : slot);
            }

            @Override public boolean isItemValid(int slot, ItemStack stack) {
                if (face == WorkshopFace.PRODUCT || slot < 0 || slot >= getSlots() || stack.isEmpty()) return false;
                if (AdvancedBrewing.isBase(stack)) return slot == 2 || slot == (side == Direction.UP ? SOURCE : RECEIVER);
                if (slot == 2) return false;
                if (slot == SOURCE && (side == null || side == Direction.UP)
                        && AdvancedBrewing.find(stack, ItemStack.EMPTY, ItemStack.EMPTY) != null) return true;
                if (slot == RECEIVER && side != Direction.UP
                        && AdvancedBrewing.find(ItemStack.EMPTY, stack, ItemStack.EMPTY) != null) return true;
                // The original six brews also accept both ingredients through a single hopper.
                if (slot == RECEIVER) return stack.is(Pyrion.VIAL.get()) || side != Direction.UP && Alchemy.receiver(stack);
                return slot == SOURCE && (side == null || side == Direction.UP || SampleVial.from(stack) != null)
                        && Alchemy.recipes().source(stack);
            }

            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!connected() || !isItemValid(slot, stack)) return stack;
                int target = AdvancedBrewing.isBase(stack) ? BASE : slot;
                if (!accepts(target, stack)) return stack;
                if (!simulate && !level.isClientSide) insert(target, stack.copyWithCount(1), null);
                return stack.copyWithCount(stack.getCount() - 1);
            }

            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (!connected() || face == WorkshopFace.FEED || slot != RECEIVER || amount <= 0 || !output) return ItemStack.EMPTY;
                var stack = items.getFirst();
                if (simulate || level.isClientSide) return stack.copyWithCount(Math.min(amount, stack.getCount()));
                var result = amount < stack.getCount() ? stack.split(amount) : take(RECEIVER);
                changed();
                return result;
            }
        }

        void changed() {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
            tag.putLong("Due", due);
            tag.putBoolean("Output", output);
            tag.putInt("Water", water);
            tag.putInt("Pyrion", pyrion);
            tag.putInt("Stirred", progress);
            tag.putInt("Portions", portions);
            if (!selectedProduct.isEmpty()) tag.putString("SelectedProduct", selectedProduct);
            if (!approvedNode.isEmpty()) tag.putString("ApprovedResearch", approvedNode);
        }

        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items.clear();
            ContainerHelper.loadAllItems(tag, items, registries);
            due = tag.getLong("Due");
            output = tag.contains("Output") ? tag.getBoolean("Output")
                    : items.size() == 8 && items.getFirst().getItem() instanceof SampleVial;
            output &= !items.getFirst().isEmpty();
            water = Math.clamp(tag.getInt("Water"), 0, CAPACITY);
            pyrion = Math.clamp(tag.getInt("Pyrion"), 0, CAPACITY);
            progress = Math.clamp(tag.getInt("Stirred"), 0, BREW_TIME - 1);
            approvedNode = tag.getString("ApprovedResearch");
            portions = Math.clamp(tag.getInt("Portions"), 0, 3);
            selectedProduct = tag.getString("SelectedProduct");
            if (!mechanical() && !output && portions == 0) cancelManual();
        }

        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            var tag = saveWithoutMetadata(registries);
            tag.put("Clock", super.getUpdateTag(registries));
            return tag;
        }

        @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
            loadAdditional(tag, registries);
            super.handleUpdateTag(tag.getCompound("Clock"), registries);
        }
    }
}
