package dev.kansamu.pyrion;

import net.createmod.ponder.enums.PonderKeybinds;
import net.minecraft.network.chat.Component;

/** Only resolved for pages with a Create scene. Use Ponder's configured key, including rebinding. */
final class JournalPonder {
    private JournalPonder() {}
    static boolean held() { return PonderKeybinds.PONDER.isDown(); }
    static Component hint() {
        return Component.translatable("journal.pyrion.ponder_hold", PonderKeybinds.PONDER.message());
    }
}
