package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeStarterItemsGameTests {
    private PyrionForgeStarterItemsGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_starter_items")
    public static void workshopGuideIsGrantedOnceOnPlayerLogin(GameTestHelper test) {
        Player player = test.makeMockPlayer();

        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        test.assertTrue(
                player.getInventory().countItem(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get()) == 1,
                "first login did not grant exactly one workshop guide");
        test.assertTrue(
                player.getPersistentData()
                        .getCompound(Player.PERSISTED_NBT_TAG)
                        .getBoolean(PyrionForgeStarterItems.RECEIVED_JOURNAL_KEY),
                "first login did not persist the starter-guide marker");

        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        test.assertTrue(
                player.getInventory().countItem(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get()) == 1,
                "subsequent login duplicated the workshop guide");
        test.succeed();
    }
}
