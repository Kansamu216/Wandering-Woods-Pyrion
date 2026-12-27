package dev.kansamu.pyrion.forge;

import com.mojang.authlib.GameProfile;
import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeSurvivalHarvestGameTests {
    private static final String BATCH = "pyrion_survival_harvest";

    private PyrionForgeSurvivalHarvestGameTests() {
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalOreHarvestRequiresStoneAndRespectsSilkTouch(GameTestHelper test) {
        var player = miner(test);
        for (String id : List.of("pyrion_ore", "rich_pyrion_ore", "ring_iron_ore")) {
            Block ore = block(id);
            Item raw = id.equals("ring_iron_ore") ? PyrionForgeRegistries.RAW_RING_IRON.get()
                    : PyrionForgeRegistries.RAW_PYRION.get();
            var state = ore.defaultBlockState();
            test.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.is(BlockTags.NEEDS_STONE_TOOL),
                    id + " must require a stone pickaxe");
            test.assertTrue(state.is(Tags.Blocks.ORES) && new ItemStack(ore).is(Tags.Items.ORES)
                    && new ItemStack(raw).is(Tags.Items.RAW_MATERIALS), id + " missing Forge ore or raw tag");
            harvest(test, player, ore, new ItemStack(Items.WOODEN_PICKAXE), Items.AIR);
            harvest(test, player, ore, new ItemStack(Items.IRON_AXE), Items.AIR);
            harvest(test, player, ore, new ItemStack(Items.STONE_PICKAXE), raw);
            var silk = new ItemStack(Items.IRON_PICKAXE);
            silk.enchant(Enchantments.SILK_TOUCH, 1);
            harvest(test, player, ore, silk, ore.asItem());
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalPickaxeRecoversStorageAndFurnaces(GameTestHelper test) {
        var player = miner(test);
        for (String id : List.of("pyrion_block", "pyrion_tank", "kiln", "kiln_core", "steel_furnace")) {
            Block target = block(id);
            test.assertTrue(target.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE),
                    id + " missing from mineable/pickaxe");
            harvest(test, player, target, new ItemStack(Items.IRON_PICKAXE), target.asItem());
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalAxesRecoverWorkshopLogs(GameTestHelper test) {
        var player = miner(test);
        for (String wood : List.of("redheart", "jadevein", "bannerfig", "cloudcrown", "copperpine",
                "honeyplum", "silverwillow", "inkplume", "windplum", "snowcedar", "brinewood",
                "emberthorn", "tidewillow")) {
            Block log = block(wood + "_log");
            var state = log.defaultBlockState();
            test.assertTrue(state.is(BlockTags.LOGS_THAT_BURN) && state.is(BlockTags.MINEABLE_WITH_AXE)
                    && new ItemStack(log).is(ItemTags.LOGS), wood + " missing log or axe tags");
            harvest(test, player, log, new ItemStack(Items.WOODEN_AXE), log.asItem());
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivalSteelAndDrivenToolsHarvestAtTheirTier(GameTestHelper test) {
        var player = miner(test);
        for (Item item : List.of(PyrionForgeEquipmentRegistries.PYRION_STEEL_PICKAXE,
                PyrionForgeEquipmentRegistries.DRIVEN_PICKAXE)) {
            var pick = new ItemStack(item);
            test.assertTrue(pick.is(ItemTags.PICKAXES) && pick.is(Tags.Items.TOOLS), item + " missing pickaxe tags");
            harvest(test, player, Blocks.OBSIDIAN, pick, Items.OBSIDIAN);
            harvest(test, player, Blocks.ANCIENT_DEBRIS, pick, Items.ANCIENT_DEBRIS);
        }
        for (Item item : List.of(PyrionForgeEquipmentRegistries.PYRION_STEEL_AXE,
                PyrionForgeEquipmentRegistries.DRIVEN_AXE)) {
            var axe = new ItemStack(item);
            test.assertTrue(axe.is(ItemTags.AXES) && axe.is(Tags.Items.TOOLS), item + " missing axe tags");
            for (String id : List.of("cloudcrown_wood", "sky_root")) {
                Block wood = block(id);
                test.assertTrue(axe.getDestroySpeed(wood.defaultBlockState()) > 1.0F, item + " ineffective on " + id);
                harvest(test, player, wood, axe, wood.asItem());
            }
        }
        test.succeed();
    }

    private static Block block(String id) {
        return ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, id));
    }

    private static FakePlayer miner(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "HarvestTest"));
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(BlockPos.ZERO).above()));
        test.assertTrue(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "Expected survival mode");
        return player;
    }

    // Use the server break path because evaluating a loot table alone skips the harvest check.
    private static void harvest(GameTestHelper test, FakePlayer player, Block block, ItemStack tool, Item expected) {
        var level = test.getLevel();
        var pos = test.absolutePos(BlockPos.ZERO);
        test.assertTrue(block.asItem() != Items.AIR, block + " missing block item");
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        String context = block + " with " + tool;
        test.assertTrue(player.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), "Failed to break " + context);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos));
        boolean correct = expected == Items.AIR ? drops.isEmpty()
                : drops.size() == 1 && drops.get(0).getItem().is(expected) && drops.get(0).getItem().getCount() == 1;
        drops.forEach(ItemEntity::discard);
        test.assertTrue(correct, context + " expected " + expected + ", got " + drops);
    }
}
