package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.research.ResearchTableRuntime;
import dev.kansamu.pyrion.forge.research.ResearchTableMenu;
import dev.kansamu.pyrion.forge.research.ResearchTableMenuRegistry;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeResearchRuntimeGameTests {
    private PyrionForgeResearchRuntimeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_research_runtime")
    public static void researchTableStartsAdvancesAndAwardsRecipeResult(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos table = test.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(table, PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get().defaultBlockState());

        Player player = test.makeMockPlayer();
        player.setPos(table.getX() + .5D, table.getY() + 1.0D, table.getZ() + .5D);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
        player.getInventory().setItem(1, new ItemStack(Items.COPPER_INGOT));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, player.getInventory().getItem(0));

        test.assertTrue(ResearchTableRuntime.beginResearch(player, table),
                "research table did not start the RecipeManager research recipe");
        test.assertTrue(ResearchTableRuntime.hasActiveResearch(player),
                "research session was not persisted as active");
        test.assertTrue(player.getInventory().countItem(Items.COPPER_INGOT) == 0,
                "the consuming research cell was not consumed at start");

        int duration = ResearchTableRuntime.duration(level.getRecipeManager()
                .getAllRecipesFor(PyrionForgeRecipeRegistries.RESEARCH_TYPE.get()).stream()
                .filter(recipe -> recipe.getId().toString().equals("pyrion:research_probe"))
                .findFirst().orElseThrow());
        for (int tick = 0; tick < duration; tick++) {
            ResearchTableRuntime.tickResearch(player);
        }

        test.assertTrue(!ResearchTableRuntime.hasActiveResearch(player),
                "research session did not finish at the end of its beat timeline");
        test.assertTrue(ResearchTableRuntime.isCompleted(player,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "research_probe")),
                "completed research recipe was not persisted");
        test.assertTrue(player.getInventory().countItem(Items.IRON_NUGGET) == 1,
                "research result was not awarded to the player");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_research_runtime")
    public static void researchProgressSurvivesPersistentDataRoundTrip(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos table = test.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(table, PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get().defaultBlockState());

        Player player = test.makeMockPlayer();
        player.setPos(table.getX() + .5D, table.getY() + 1.0D, table.getZ() + .5D);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
        player.getInventory().setItem(1, new ItemStack(Items.COPPER_INGOT));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, player.getInventory().getItem(0));
        test.assertTrue(ResearchTableRuntime.beginResearch(player, table),
                "research table did not start before persistence check");
        ResearchTableRuntime.tickResearch(player);
        int before = ResearchTableRuntime.progress(player);
        CompoundTag saved = player.getPersistentData().copy();

        Player reloaded = test.makeMockPlayer();
        reloaded.setPos(player.position());
        reloaded.getPersistentData().merge(saved);
        test.assertTrue(ResearchTableRuntime.hasActiveResearch(reloaded),
                "active research was lost in persisted player data");
        test.assertTrue(ResearchTableRuntime.progress(reloaded) == before,
                "research progress changed during persisted player-data round trip");
        ResearchTableRuntime.tickResearch(reloaded);
        test.assertTrue(ResearchTableRuntime.progress(reloaded) == before + 1,
                "server did not resume research from restored progress");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_research_runtime")
    public static void researchTableRightClickUsesTheServerRuntimeHandler(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos table = test.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(table, PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get().defaultBlockState());

        Player player = test.makeMockPlayer();
        player.setPos(table.getX() + .5D, table.getY() + 1.0D, table.getZ() + .5D);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
        player.getInventory().setItem(1, new ItemStack(Items.COPPER_INGOT));
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getInventory().getItem(0));

        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(
                player,
                InteractionHand.MAIN_HAND,
                table,
                new BlockHitResult(Vec3.atCenterOf(table), Direction.UP, table, false));
        boolean canceled = MinecraftForge.EVENT_BUS.post(event);

        test.assertTrue(canceled, "research table right-click was not handled on the Forge event bus");
        test.assertTrue(ResearchTableRuntime.hasActiveResearch(player),
                "right-click event did not create a persisted research session");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_research_runtime")
    public static void researchTableMenuCarriesPositionAndValidity(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos table = test.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(table, PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get().defaultBlockState());

        Player player = test.makeMockPlayer();
        player.setPos(table.getX() + .5D, table.getY() + 1.0D, table.getZ() + .5D);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBlockPos(table);
        ResearchTableMenu menu = new ResearchTableMenu(0, player.getInventory(), buffer);

        test.assertTrue(ResearchTableMenuRegistry.RESEARCH_TABLE_MENU != null,
                "research table menu type was not registered");
        test.assertTrue(menu.getTablePos().equals(table), "research table menu lost its block position");
        test.assertTrue(menu.stillValid(player), "research table menu rejected a nearby player");
        level.removeBlock(table, false);
        test.assertTrue(!menu.stillValid(player), "research table menu remained valid after block removal");
        test.succeed();
    }
}
