package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class StonewoodGameTest {
    @GameTest(template = "kiln_test")
    public static void stonewoodOnlyRollsOnce(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var wood = HorizonMaterials.STONEWOOD.get();
        var item = (BlockItem) wood.asItem();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var pick = new ItemStack(Items.IRON_PICKAXE);
        var silk = pick.copy();
        silk.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        var fortune = pick.copy();
        fortune.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
        var faces = Direction.values();
        for (var tool : List.of(pick, silk, fortune, ItemStack.EMPTY)) {
            var stack = naturalDrop(test, pos, tool);
            for (int i = 0; i < 32; i++) {
                boolean automatic = i % 2 == 0;
                var face = faces[i % faces.length];
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
                var context = automatic ? new DirectionalPlaceContext(level, pos, Direction.DOWN, stack, face)
                        : new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
                test.assertTrue(item.place(context).consumesAction() && stack.isEmpty(), "Could not place stonewood");
                var state = level.getBlockState(pos);
                test.assertTrue(state.is(wood) && state.getValue(RotatedPillarBlock.AXIS) == face.getAxis()
                        && state != wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, face.getAxis()),
                        "Placement lost its axis or restored the natural wood state");
                var drops = Block.getDrops(state, level, pos, null, automatic ? null : player, tool);
                test.assertTrue(drops.size() == 1 && ItemStack.matches(drops.getFirst(), new ItemStack(item)),
                        "Replaced stonewood produced extra drops with " + tool);
                stack = drops.getFirst();
                level.removeBlock(pos, false);
            }
        }
        level.setBlockAndUpdate(pos, wood.defaultBlockState());
        var placed = level.getBlockState(pos);
        test.assertTrue(placed.is(wood) && placed != wood.defaultBlockState()
                && Block.getDrops(placed, level, pos, null, null, pick).size() == 1,
                "Direct placement restored the natural roll");
        test.succeed();
    }

    // Use a fixed random stream so every tool sees the same natural blocks, including a successful heart roll.
    private static ItemStack naturalDrop(GameTestHelper test, BlockPos pos, ItemStack tool) {
        var level = test.getLevel();
        var wood = HorizonMaterials.STONEWOOD.get();
        var natural = wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        var table = level.getServer().reloadableRegistries().getLootTable(wood.getLootTable());
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, natural)
                .withParameter(LootContextParams.TOOL, tool)
                .create(LootContextParamSets.BLOCK);
        var random = RandomSource.create(42);
        var expected = RandomSource.create(42);
        var stack = ItemStack.EMPTY;
        for (int i = 0; i < 64; i++) {
            var drops = table.getRandomItems(params, random);
            boolean heart = expected.nextFloat() < .25f;
            test.assertTrue(drops.size() == (heart ? 2 : 1) && ItemStack.matches(drops.getFirst(), new ItemStack(wood)),
                    "Natural stonewood lost its block or changed the heart chance with " + tool);
            if (heart) {
                test.assertTrue(ItemStack.matches(drops.getLast(), new ItemStack(RegionalCraft.HEART.get())),
                        "Expected a single streak heart");
                stack = drops.getFirst();
            }
        }
        test.assertTrue(!stack.isEmpty(), "No natural heart roll");
        return stack;
    }
}
