package dev.kansamu.pyrion.forge;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Handles the one-time starter handout for a Forge player. */
public final class PyrionForgeStarterItems {
    /** Kept in sync with the mainline loader so migrated saves do not receive a duplicate guide. */
    public static final String RECEIVED_JOURNAL_KEY = "pyrion_received_journal";

    private PyrionForgeStarterItems() {
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) {
            giveWorkshopGuide(player);
        }
    }

    static void giveWorkshopGuide(Player player) {
        var persistent = player.getPersistentData();
        var data = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        if (data.getBoolean(RECEIVED_JOURNAL_KEY)) {
            return;
        }

        ItemStack guide = new ItemStack(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get());
        if (!player.getInventory().contains(guide) && !player.addItem(guide)) {
            player.drop(guide, false);
        }

        data.putBoolean(RECEIVED_JOURNAL_KEY, true);
        persistent.put(Player.PERSISTED_NBT_TAG, data);
    }
}
