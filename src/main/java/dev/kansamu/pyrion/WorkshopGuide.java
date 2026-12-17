package dev.kansamu.pyrion;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class WorkshopGuide extends Item {
    WorkshopGuide() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable("journal.pyrion.hint", Component.keybind("key.use")));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        consult(player, "");
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    static void consult(Player player, String page) {
        if (player instanceof ServerPlayer reader) {
            PacketDistributor.sendToPlayer(reader, Progress.read(reader, page));
        }
    }

    record Progress(int flags, long journal, String page, String exit, boolean structures,
                    List<String> discoveries) implements CustomPacketPayload {
        static final Type<Progress> TYPE = new Type<>(Pyrion.id("guide_progress"));
        static final StreamCodec<ByteBuf, Progress> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Progress::flags, ByteBufCodecs.VAR_LONG, Progress::journal,
                ByteBufCodecs.STRING_UTF8, Progress::page, ByteBufCodecs.STRING_UTF8, Progress::exit,
                ByteBufCodecs.BOOL, Progress::structures,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(128)), Progress::discoveries, Progress::new);
        private record Milestone(String id, String node) {}
        private static final List<Milestone> MILESTONES = List.of(
                new Milestone("steel", "steel"), new Milestone("root", "gate"),
                new Milestone("resin", "gather"), new Milestone("iron", "walk"),
                new Milestone("core", "drive"), new Milestone("tower", "upgrade"),
                new Milestone("stag", "stag"), new Milestone("flow", "enricher"),
                new Milestone("golem", "golem"), new Milestone("armor", "armor"),
                new Milestone("home", "home"));

        @Override public Type<Progress> type() { return TYPE; }

        static Progress read(ServerPlayer reader, String page) {
            reader.inventoryMenu.broadcastChanges();
            FieldJournal.reviewInventory(reader);
            int flags = 0;
            for (int i = 0; i < MILESTONES.size(); i++) {
                String id = MILESTONES.get(i).id();
                var holder = reader.serverLevel().getServer().getAdvancements().get(Pyrion.id("highwood/" + id));
                if (holder == null || !reader.getAdvancements().getOrStartProgress(holder).isDone()) continue;
                flags |= 1 << i;
                // Old saves can prove these results even after the relevant stacks have been used.
                switch (id) {
                    case "steel" -> FieldJournal.record(reader, FieldStudy.STEEL, FieldStudy.SAMPLE);
                    case "resin" -> FieldJournal.record(reader, FieldStudy.RESIN, FieldStudy.SAMPLE);
                    case "iron" -> FieldJournal.record(reader, FieldStudy.IRON, FieldStudy.SAMPLE);
                    case "core" -> FieldJournal.record(reader, FieldStudy.RESIN, FieldStudy.APPLICATION);
                    case "tower" -> FieldJournal.record(reader, FieldStudy.CROWN, FieldStudy.APPLICATION);
                    case "flow" -> FieldJournal.record(reader, FieldStudy.AIR, FieldStudy.APPLICATION);
                    case "armor" -> FieldJournal.record(reader, FieldStudy.GOLEM, FieldStudy.APPLICATION);
                }
            }
            String exit = "";
            if (reader.level().dimension() == GroveTravel.WOODS) {
                var landing = GroveLanding.get(reader.serverLevel());
                var gate = landing.exit() == null ? landing.anchor() : landing.exit();
                if (gate != null) exit = gate.toShortString();
            }
            boolean structures = reader.serverLevel().getServer().getWorldData().worldGenOptions().generateStructures();
            return new Progress(flags, FieldJournal.snapshot(reader), FieldJournal.openPage(reader, page), exit,
                    structures, FieldJournal.discoveries(reader));
        }

        boolean earned(String node) {
            for (int i = 0; i < MILESTONES.size(); i++) {
                if (MILESTONES.get(i).node().equals(node)) return (flags & (1 << i)) != 0;
            }
            return false;
        }

        boolean enteredWoods() {
            // Older worlds track arrival with highwood/root, whose original node is "gate".
            return earned("gate") || discoveries.contains("woods") || !exit.isEmpty();
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToClient(WorkshopReading.TYPE, WorkshopReading.CODEC, (reading, context) -> WorkshopHints.accept(reading));
        registrar.playToClient(Progress.TYPE, Progress.CODEC, (progress, context) -> PyrionClient.openGuide(progress));
        registrar.playToClient(PyrionCompass.Fix.TYPE, PyrionCompass.Fix.CODEC, (fix, context) -> CompassRenderer.accept(fix));
    }
}
