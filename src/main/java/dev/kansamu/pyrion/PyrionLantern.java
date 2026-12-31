package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import top.theillusivec4.curios.api.CuriosApi;

final class PyrionLantern extends LanternBlock implements EntityBlock {
    static final int PLAIN = 0, GUIDE = 1, DREAM = 2, DOE = 3, TORTOISE = 4, BADGER = 5;
    static final IntegerProperty MEMORY = IntegerProperty.create("memory", PLAIN, BADGER);
    private static final VoxelShape RESTING = box(4, 0, 4, 12, 13, 12);
    private static final VoxelShape SUSPENDED = box(4, 3, 4, 12, 16, 12);

    PyrionLantern() {
        super(Properties.of().strength(1.5f).noOcclusion().lightLevel(state -> 15)
                .sound(PyrionSounds.WOOD).pushReaction(PushReaction.DESTROY));
        registerDefaultState(defaultBlockState().setValue(MEMORY, PLAIN));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MEMORY);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        int memory = state.getValue(MEMORY);
        var essence = Alchemy.Essence.of(stack);
        int next;
        ItemStack returned;
        if (memory != PLAIN && stack.is(Pyrion.VIAL.get())) {
            next = PLAIN;
            var stored = memory == GUIDE ? Alchemy.Essence.GUIDE : Alchemy.Essence.DREAM;
            returned = new ItemStack(stored.vial.get());
        } else if (memory == PLAIN && (essence == Alchemy.Essence.GUIDE || essence == Alchemy.Essence.DREAM)) {
            next = essence == Alchemy.Essence.GUIDE ? GUIDE : DREAM;
            returned = new ItemStack(Pyrion.VIAL.get());
        } else {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
        var inventory = player.getInventory();
        if ((stack.getCount() > 1 || player.hasInfiniteMaterials()) && inventory.getFreeSlot() < 0
                && inventory.getSlotWithRemainingSpace(returned) < 0) return ItemInteractionResult.FAIL;
        if (!level.isClientSide && level.setBlockAndUpdate(pos, state.setValue(MEMORY, next))) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, returned));
            if (next == DREAM) level.scheduleTick(pos, this, 10);
            level.playSound(null, pos, PyrionSounds.RESEARCH_BLOOM.get(), SoundSource.BLOCKS, .52f, 1.12f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static int silhouette(Mob visitor) {
        if (visitor.getType() == WoodlandFauna.DOE.get()) return DOE;
        if (visitor.getType() == WoodlandFauna.TORTOISE.get()) return TORTOISE;
        if (visitor.getType() == WoodlandFauna.BADGER.get()) return BADGER;
        return PLAIN;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int memory = state.getValue(MEMORY);
        if (memory < DREAM) return;
        if (level.isDay() && level.hasNearbyAlivePlayer(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 48)) {
            var center = pos.getCenter();
            var visitors = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(4, 2, 4),
                    mob -> mob.isAlive() && silhouette(mob) != PLAIN);
            var nearest = visitors.stream().min(java.util.Comparator.comparingDouble(mob -> mob.distanceToSqr(center)));
            if (nearest.isPresent() && silhouette(nearest.get()) != memory) {
                level.setBlock(pos, state.setValue(MEMORY, silhouette(nearest.get())), Block.UPDATE_CLIENTS);
            }
        }
        level.scheduleTick(pos, this, 40);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(HANGING) ? SUSPENDED : RESTING;
    }

    static int carriedLight(Player player) {
        if (!player.isAlive() || player.isSpectator()) return 0;
        var item = Pyrion.LANTERN.get().asItem();
        if (player.isHolding(item)) return 10;
        // A plucked light survives the first trip underground. Hanging it restores the full glow.
        if (player.isHolding(WorkshopTrees.TASSEL.get().asItem())) return 6;
        return CuriosApi.getCuriosInventory(player).filter(slots -> slots.isEquipped(item)).isPresent() ? 5 : 0;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Light(pos, state); }

    static final class Light extends BlockEntity {
        Light(BlockPos pos, BlockState state) { super(Pyrion.LANTERN_LIGHT.get(), pos, state); }
    }
}
