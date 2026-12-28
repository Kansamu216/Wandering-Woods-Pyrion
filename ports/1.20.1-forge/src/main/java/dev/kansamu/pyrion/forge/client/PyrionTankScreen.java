package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.TankMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Procedural tank screen with no texture dependency. */
public final class PyrionTankScreen extends AbstractContainerScreen<TankMenu> {
    public PyrionTankScreen(TankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 196;
        imageHeight = 104;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, 0xE0121A1D);
        graphics.fill(left, top, left + imageWidth, top + 2, 0xFF9EC9BE);
        graphics.fill(left, top + imageHeight - 2, left + imageWidth, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left, top, left + 2, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left + imageWidth - 2, top, left + imageWidth, top + imageHeight, 0xFF9EC9BE);
        graphics.fill(left + 12, top + 40, left + imageWidth - 12, top + 41, 0xFF385C5A);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 12, 10, 0xFFF0E7C7, false);
        BlockPos position = menu.getTankPos();
        graphics.drawString(font, Component.translatable("screen.pyrion.tank.position",
                position.getX(), position.getY(), position.getZ()), 12, 28, 0xFFB6C9C4, false);
        if (minecraft.level == null || !(minecraft.level.getBlockEntity(position)
                instanceof dev.kansamu.pyrion.forge.TankBlockEntity tank)) return;
        int amount = tank.fluidAmount();
        boolean water = "minecraft:water".equals(tank.fluidId());
        var label = Component.translatable(amount == 0 ? "screen.pyrion.tank.empty"
                : water ? "block.minecraft.water" : "screen.pyrion.tank.pyrion");
        graphics.drawString(font, label, 12, 50, 0xFFB6C9C4, false);
        String reading = amount + " / " + tank.fluidCapacity() + " mB";
        graphics.drawString(font, reading, imageWidth - 12 - font.width(reading), 50, 0xFFF0E7C7, false);
        graphics.fill(12, 66, imageWidth - 12, 80, 0xFF253F42);
        graphics.fill(12, 66, 12 + (imageWidth - 24) * amount / tank.fluidCapacity(), 80,
                water ? 0xFF66B5E9 : 0xFFFFAD51);
        for (int i = 1; i < 4; i++) {
            int mark = 12 + i * (imageWidth - 24) / 4;
            graphics.fill(mark, 66, mark + 1, 80, 0xB0101C23);
        }
    }
}
