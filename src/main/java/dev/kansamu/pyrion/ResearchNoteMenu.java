package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

final class ResearchNoteMenu extends AbstractContainerMenu {
    enum Mode { COPY, LEARNED, PENDING }

    final Mode mode;
    final List<String> topics;
    private final Player owner;
    private final ResearchPiece piece;

    static void write(ServerPlayer author, ResearchPiece piece) {
        var topics = WorkshopKnowledge.known(author).stream().filter(WorkshopKnowledge::valid).sorted().toList();
        open(author, Mode.COPY, topics, piece);
    }

    static void read(ServerPlayer reader, String key, boolean learned) {
        open(reader, learned ? Mode.LEARNED : Mode.PENDING, List.of(key), null);
    }

    private static void open(ServerPlayer player, Mode mode, List<String> topics, ResearchPiece piece) {
        player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                new ResearchNoteMenu(id, inventory, mode, topics, piece), Pyrion.RESEARCH_NOTE.get().getDescription()), buffer -> {
            buffer.writeEnum(mode);
            buffer.writeCollection(topics, FriendlyByteBuf::writeUtf);
        });
    }

    ResearchNoteMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readEnum(Mode.class), buffer.readList(FriendlyByteBuf::readUtf), null);
    }

    ResearchNoteMenu(int id, Inventory inventory, Mode mode, List<String> topics, ResearchPiece piece) {
        super(Pyrion.RESEARCH_NOTE_MENU.get(), id);
        owner = inventory.player;
        this.mode = mode;
        this.topics = List.copyOf(topics);
        this.piece = piece;
    }

    @Override public boolean stillValid(Player player) {
        if (player != owner || !player.isAlive() || player.isSpectator()) return false;
        var level = player.level();
        if (level.isClientSide || mode != Mode.COPY) return true;
        if (piece == null || !player.mayBuild() || piece.session != null || !ResearchNote.blank(piece.sample)) return false;
        var top = piece.top;
        var pos = top.getBlockPos();
        // Bind to the original sheet. Picking it up or another author finishing invalidates this menu.
        return level == top.getLevel() && !top.isRemoved() && player.canInteractWithBlock(pos, 1)
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == top && top.pieces.contains(piece);
    }

    @Override public boolean clickMenuButton(Player player, int index) {
        if (player.level().isClientSide || mode != Mode.COPY || index < 0 || index >= topics.size()
                || !stillValid(player)) return false;
        var key = topics.get(index);
        if (!WorkshopKnowledge.valid(key) || !WorkshopKnowledge.known(player).contains(key)) return false;

        var written = piece.top.transmute(piece, ResearchNote.inscribe(piece.sample, key));
        written.animate(ResearchPlan.Motion.INSCRIBE, 28, player.level().getGameTime());
        player.level().playSound(null, piece.top.getBlockPos(), PyrionSounds.QUILL.get(), SoundSource.BLOCKS, .55f, 1f);
        player.closeContainer();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
