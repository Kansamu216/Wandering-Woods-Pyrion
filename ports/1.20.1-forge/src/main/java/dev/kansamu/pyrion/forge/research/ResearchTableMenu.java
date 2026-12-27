package dev.kansamu.pyrion.forge.research;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;

/** Position and progress protocol used by the research table screen. */
public final class ResearchTableMenu extends AbstractContainerMenu {
    private final Player player;
    private final BlockPos tablePos;
    private int clientActive;
    private int clientProgress;
    private int clientDuration = 1;

    public ResearchTableMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, data.readBlockPos());
    }

    private ResearchTableMenu(int containerId, Inventory inventory, BlockPos tablePos) {
        super(ResearchTableMenuRegistry.RESEARCH_TABLE_MENU, containerId);
        this.player = inventory.player;
        this.tablePos = tablePos.immutable();
        addDataSlots();
    }

    public static void open(Player player, BlockPos tablePos) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        BlockPos position = tablePos.immutable();
        SimpleMenuProvider provider = new SimpleMenuProvider(
                (containerId, inventory, ignoredPlayer) ->
                        new ResearchTableMenu(containerId, inventory, position),
                Component.literal("Research Table"));
        NetworkHooks.openScreen(serverPlayer, provider, buffer -> buffer.writeBlockPos(position));
    }

    public BlockPos getTablePos() {
        return tablePos;
    }

    public boolean isResearchActive() {
        return clientActive != 0;
    }

    public int getProgress() {
        return clientProgress;
    }

    public int getDuration() {
        return Math.max(1, clientDuration);
    }

    public Component getStatus() {
        if (isResearchActive()) {
            return Component.literal("Research in progress");
        }
        return Component.literal("Ready for a sample");
    }

    @Override
    public boolean stillValid(Player currentPlayer) {
        return currentPlayer.level().getBlockState(tablePos)
                        .is(dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get())
                && currentPlayer.distanceToSqr(tablePos.getX() + 0.5D, tablePos.getY() + 0.5D,
                        tablePos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player currentPlayer, int slotIndex) {
        return ItemStack.EMPTY;
    }

    private void addDataSlots() {
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return !player.level().isClientSide && ResearchTableRuntime.hasActiveResearch(player)
                        ? 1 : clientActive;
            }

            @Override
            public void set(int value) {
                clientActive = value;
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return !player.level().isClientSide ? ResearchTableRuntime.progress(player) : clientProgress;
            }

            @Override
            public void set(int value) {
                clientProgress = Math.max(0, value);
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return !player.level().isClientSide ? ResearchTableRuntime.activeDuration(player) : clientDuration;
            }

            @Override
            public void set(int value) {
                clientDuration = Math.max(1, value);
            }
        });
    }
}
