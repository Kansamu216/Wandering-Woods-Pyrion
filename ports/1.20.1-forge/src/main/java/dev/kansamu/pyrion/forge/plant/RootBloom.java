package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.VanillaGameEvent;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "pyrion")
public final class RootBloom extends BushBlock {
    private static final VoxelShape FLOWER = box(2, 0, 2, 14, 12, 14);
    private static final VoxelShape BUD = box(5, 0, 5, 11, 8, 11);

    RootBloom() {
        this(Properties.of().instabreak().noCollission().sound(SoundType.GRASS)
                .lightLevel(state -> state.getValue(OPEN) ? 12 : 4));
    }

    private RootBloom(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, true));
    }


    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? FLOWER : BUD;
    }

    @Override public void animateTick(BlockState state, net.minecraft.world.level.Level world, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) PlantBlocks.rest(world, pos, random);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void footstep(VanillaGameEvent event) {
        if (event.getVanillaEvent() != GameEvent.STEP || !(event.getCause() instanceof Player player)
                || player.isSteppingCarefully() || player.isSpectator() || !(event.getLevel() instanceof ServerLevel level)) return;
        var feet = BlockPos.containing(event.getEventPosition());
        var flower = PyrionForgeExtendedRegistries.ROOT_BLOOM.get();
        // Check section palettes first so ordinary walking costs no per-block search.
        var low = SectionPos.of(feet.offset(-3, -1, -3));
        var high = SectionPos.of(feet.offset(3, 1, 3));
        for (var section : BlockPos.betweenClosed(low.x(), low.y(), low.z(), high.x(), high.y(), high.z())) {
            var chunk = level.getChunkSource().getChunkNow(section.getX(), section.getZ());
            int y = SectionPos.sectionToBlockCoord(section.getY());
            if (chunk == null || level.isOutsideBuildHeight(y)) continue;
            var blocks = chunk.getSection(level.getSectionIndex(y));
            if (!blocks.maybeHas(state -> state.is(flower))) continue;
            int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
            for (var pos : BlockPos.betweenClosed(Math.max(feet.getX() - 3, x), Math.max(feet.getY() - 1, y),
                    Math.max(feet.getZ() - 3, z), Math.min(feet.getX() + 3, x + 15),
                    Math.min(feet.getY() + 1, y + 15), Math.min(feet.getZ() + 3, z + 15))) {
                if (feet.distSqr(pos) > 10 || chunk.getBlockState(pos) != flower.defaultBlockState()) continue;
                level.scheduleTick(pos.immutable(), flower, 1 + 2 * feet.distManhattan(pos));
            }
        }
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean folding = state.getValue(OPEN);
        level.setBlockAndUpdate(pos, state.cycle(OPEN));
        if (folding) level.scheduleTick(pos, this, 45 + random.nextInt(20));
    }
}
