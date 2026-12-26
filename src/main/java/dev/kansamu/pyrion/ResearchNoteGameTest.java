package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ResearchNoteGameTest {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static FakePlayer player(GameTestHelper test, String name) {
        // FakePlayer drops open requests. Run the real menu provider installed by the table or item.
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> writer) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
    }

    private static void read(GameTestHelper test, FakePlayer reader, ItemStack book, ResearchNoteMenu.Mode mode) {
        var original = book.copy();
        var topic = ResearchNote.topic(book);
        boolean recorded = WorkshopKnowledge.known(reader).contains(topic) || FieldJournal.notes(reader).getBoolean(topic);
        reader.setItemInHand(HAND, book);
        book.use(test.getLevel(), reader, HAND);
        test.assertTrue(reader.containerMenu instanceof ResearchNoteMenu menu && menu.mode == mode
                && menu.topics.equals(List.of(ResearchNote.topic(original))) && !menu.clickMenuButton(reader, 0),
                "Reading opened the wrong topic or allowed copying");
        test.assertTrue(recorded ? ItemStack.matches(original, reader.getMainHandItem()) : reader.getMainHandItem().isEmpty(),
                "Spend one sheet on first registration, including pending topics");
        reader.closeContainer();
        reader.setItemInHand(HAND, ItemStack.EMPTY);
    }

    @GameTest(template = "kiln_test")
    public static void copyOneTopicAtTheDesk(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var hit = new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false);
        level.setBlockAndUpdate(pos, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        var table = (ResearchTable.Top) level.getBlockEntity(pos);
        var state = level.getBlockState(pos);
        var author = player(test, "NoteAuthor");
        var second = player(test, "NoteSecond");
        author.setPos(pos.north().getBottomCenter());
        second.setPos(pos.south().getBottomCenter());
        WorkshopKnowledge.learn(author, "light");
        WorkshopKnowledge.learn(author, "echo");
        WorkshopKnowledge.learn(second, "light");

        var supplies = CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), new ItemStack(AlchemyMaterials.INK.get())));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, supplies, level).orElseThrow();
        var blank = recipe.value().assemble(supplies, level.registryAccess());
        test.assertTrue(ResearchNote.blank(blank), "One sheet and one portion of ink must make a single blank note");
        author.setItemInHand(HAND, blank);
        state.useItemOn(author.getMainHandItem(), level, author, HAND, hit);
        test.assertTrue(author.getMainHandItem().isEmpty() && table.pieces.size() == 1
                && ResearchNote.blank(table.pieces.getFirst().sample), "Placing a blank note lost or duplicated it");
        state.useWithoutItem(level, author, hit);
        state.useWithoutItem(level, second, hit);
        var menu = (ResearchNoteMenu) author.containerMenu;
        var competing = (ResearchNoteMenu) second.containerMenu;
        test.assertTrue(Set.copyOf(menu.topics).equals(Set.of("echo", "light"))
                && competing.topics.equals(List.of("light")), "Shared table exposed another player's research");

        int echo = menu.topics.indexOf("echo");
        int light = menu.topics.indexOf("light");
        test.assertTrue(!menu.clickMenuButton(author, -1) && !menu.clickMenuButton(author, menu.topics.size())
                && !menu.clickMenuButton(second, light), "Invalid selection or another player's click was accepted");
        FieldJournal.notes(author).remove("light");
        test.assertTrue(!menu.clickMenuButton(author, light), "An obsolete topic was copied");
        WorkshopKnowledge.learn(author, "light");
        author.setPos(pos.north(12).getBottomCenter());
        test.assertTrue(!menu.clickMenuButton(author, echo) && ResearchNote.blank(table.pieces.getFirst().sample),
                "Distant author wrote on the desk");
        author.setPos(pos.north().getBottomCenter());
        test.assertTrue(menu.clickMenuButton(author, echo) && !menu.clickMenuButton(author, light)
                && !competing.clickMenuButton(second, 0), "A second submission overwrote a finished note");
        test.assertTrue(table.pieces.size() == 1 && ResearchNote.topic(table.pieces.getFirst().sample).equals("echo")
                && WorkshopKnowledge.known(author).equals(Set.of("light", "echo")), "Copying altered the author's work");

        state.useWithoutItem(level, author, hit);
        var book = author.getMainHandItem();
        test.assertTrue(table.pieces.isEmpty() && book.is(Pyrion.RESEARCH_NOTE.get()) && book.getCount() == 1,
                "Could not retrieve a single finished note");
        author.setItemInHand(HAND, ItemStack.EMPTY);
        var reader = player(test, "NoteReader");
        read(test, reader, book, ResearchNoteMenu.Mode.LEARNED);
        test.assertTrue(WorkshopKnowledge.known(reader).equals(Set.of("echo"))
                && WorkshopKnowledge.known(second).equals(Set.of("light")), "Copy taught additional topics or a bystander");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void pendingGuideSurvivesSaveAndRespawn(GameTestHelper test) {
        var book = ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "guide");
        var reader = player(test, "GuideReader");
        var otherCopy = book.copy();
        read(test, reader, book, ResearchNoteMenu.Mode.PENDING);
        test.assertTrue(book.isEmpty(), "A pending note could be passed to a second reader");
        read(test, reader, otherCopy, ResearchNoteMenu.Mode.PENDING);
        test.assertTrue(!otherCopy.isEmpty(), "A duplicate pending topic spent another note");
        test.assertTrue(WorkshopKnowledge.known(reader).isEmpty() && FieldJournal.notes(reader).getBoolean("guide"),
                "Reading bypassed prerequisites or discarded the pending topic");
        WorkshopKnowledge.learn(reader, "light");
        test.assertTrue(WorkshopKnowledge.known(reader).equals(Set.of("light")), "Only one prerequisite activated guide");

        var restored = new FakePlayer(test.getLevel(), reader.getGameProfile());
        restored.load(reader.saveWithoutId(new CompoundTag()));
        var respawned = new FakePlayer(test.getLevel(), reader.getGameProfile());
        respawned.restoreFrom(restored, false);
        test.assertTrue(WorkshopKnowledge.known(respawned).equals(Set.of("light"))
                && FieldJournal.notes(respawned).getBoolean("guide"), "Save or respawn lost pending research");
        WorkshopKnowledge.learn(respawned, "echo");
        var complete = Set.of("light", "echo", "guide");
        test.assertTrue(WorkshopKnowledge.known(respawned).equals(complete), "Guide required a second reading");

        var next = player(test, "GuideNext");
        WorkshopKnowledge.learn(next, "light");
        WorkshopKnowledge.learn(next, "echo");
        test.assertTrue(!WorkshopKnowledge.known(next).contains("guide"), "A pending topic leaked to another player");
        read(test, next, otherCopy.copy(), ResearchNoteMenu.Mode.LEARNED);
        read(test, next, otherCopy, ResearchNoteMenu.Mode.LEARNED);
        test.assertTrue(!otherCopy.isEmpty() && WorkshopKnowledge.known(next).equals(complete), "A known topic spent a second note");
        test.succeed();
    }
}
