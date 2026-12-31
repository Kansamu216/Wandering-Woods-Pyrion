package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ResearchPersistenceGameTest {
    @GameTest(template = "kiln_test")
    public static void legacySingleSampleRoundTrip(GameTestHelper test) {
        var registries = test.getLevel().registryAccess();
        var desk = new ResearchTable.Top(test.absolutePos(new BlockPos(2, 2, 2)),
                Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        var sample = new ItemStack(Items.AMETHYST_SHARD);
        sample.set(DataComponents.CUSTOM_NAME, Component.literal("Old specimen"));
        var legacy = new CompoundTag();
        legacy.put("Sample", sample.save(registries));
        desk.loadWithComponents(legacy, registries);
        var saved = desk.saveWithoutMetadata(registries);
        test.assertTrue(saved.contains("Samples") && !saved.contains("Sample"), "Legacy slot not converted");
        desk.loadWithComponents(saved, registries);
        test.assertTrue(desk.pieces.size() == 1, "Lost or duplicated the old specimen");
        var piece = desk.pieces.getFirst();
        test.assertTrue(piece.x == 8 && piece.z == 8 && piece.facing == Direction.NORTH
                && ItemStack.matches(sample, piece.sample), "Legacy sample changed during migration");

        // An empty current list must win even if a stale legacy slot remains.
        desk.pieces.clear();
        var empty = desk.saveWithoutMetadata(registries);
        empty.put("Sample", sample.save(registries));
        desk.loadWithComponents(empty, registries);
        test.assertTrue(desk.pieces.isEmpty(), "Recovered an already removed sample");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void persistedGuideKeepsPrerequisites(GameTestHelper test) {
        var notes = new CompoundTag();
        notes.putBoolean("guide", true);
        notes.putBoolean("light", true);
        notes.putBoolean("glue", true);
        var journal = new CompoundTag();
        journal.put("alchemy_notes", notes);
        var persisted = new CompoundTag();
        persisted.put("pyrion:field_journal", journal);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        var known = WorkshopKnowledge.known(player);
        test.assertTrue(known.contains("glue") && known.contains("light") && !known.contains("guide")
                && FieldJournal.discoveries(player).contains("pending/guide"), "Partial guide progress changed");
        WorkshopKnowledge.learn(player, "echo");
        var restored = test.makeMockPlayer(GameType.SURVIVAL);
        restored.getPersistentData().put(Player.PERSISTED_NBT_TAG,
                player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy());
        test.assertTrue(WorkshopKnowledge.known(restored).contains("guide")
                && !FieldJournal.discoveries(restored).contains("pending/guide"), "Guide did not unlock after restore");
        test.assertFalse(WorkshopKnowledge.known(test.makeMockPlayer(GameType.SURVIVAL)).contains("guide"),
                "Research leaked to another player");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 175)
    public static void unloadedInfusionDebitsOnlyOnRetry(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(1, 2, 2));
        var state = Pyrion.RESEARCH_TABLE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        level.setBlockAndUpdate(pos.east(), state);
        var desk = (ResearchTable.Top) level.getBlockEntity(pos);
        var side = (ResearchTable.Top) level.getBlockEntity(pos.east());
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), 300), FluidAction.EXECUTE);
        desk.pieces.add(new ResearchPiece(desk, 4, 4, Direction.NORTH, new ItemStack(Pyrion.STEEL_PLATE.get())));
        desk.pieces.add(new ResearchPiece(desk, 12, 4, Direction.NORTH, new ItemStack(Pyrion.CRUCIBLE.get())));
        side.pieces.add(new ResearchPiece(side, 4, 4, Direction.NORTH, flask.getContainer()));
        side.pieces.add(new ResearchPiece(side, 12, 4, Direction.NORTH, new ItemStack(Pyrion.TIDE_PEARL.get())));
        ResearchSession.start(level, desk.pieces.getFirst(), player);
        test.runAfterDelay(21, () -> {
            var session = desk.pieces.getFirst().session;
            test.assertTrue(session != null && side.pieces.getFirst().session == session, "Infusion never linked");
            var saved = side.saveWithoutMetadata(level.registryAccess());
            side.onChunkUnloaded();
            test.assertTrue(desk.pieces.stream().allMatch(p -> p.session == null)
                    && side.pieces.stream().allMatch(p -> p.session == null), "Unload left a busy piece");
            side.loadWithComponents(saved, level.registryAccess());
        });
        // Wait past the original 66-tick finish before starting again.
        test.runAfterDelay(76, () -> {
            test.assertTrue(desk.pieces.size() == 2 && desk.pieces.getFirst().sample.is(Pyrion.STEEL_PLATE.get())
                    && side.pieces.size() == 2 && FieldFlask.amount(side.pieces.getFirst().sample) == 300
                    && ItemStack.matches(side.pieces.getLast().sample, new ItemStack(Pyrion.TIDE_PEARL.get())),
                    "Cancelled infusion charged materials or completed");
            ResearchSession.start(level, desk.pieces.getFirst(), player);
        });
        test.runAfterDelay(153, () -> {
            test.assertTrue(desk.pieces.size() == 2
                    && ItemStack.matches(desk.pieces.getFirst().sample, new ItemStack(Infusion.TIDE.plate.get()))
                    && desk.pieces.getLast().sample.is(Pyrion.CRUCIBLE.get())
                    && side.pieces.size() == 1 && FieldFlask.amount(side.pieces.getFirst().sample) == 50,
                    "Retry must consume one pearl and 250 mB for one plate");
            test.succeed();
        });
    }
}
