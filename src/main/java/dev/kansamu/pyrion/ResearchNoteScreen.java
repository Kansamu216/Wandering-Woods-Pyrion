package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

final class ResearchNoteScreen extends AbstractContainerScreen<ResearchNoteMenu> {
    private static final int GOLD = 0xffffd384, INK = 0xff323930, RUSSET = 0xff7a4326;
    private static final int ROWS = 5;
    private final List<ItemStack> products = new ArrayList<>();
    private int selected;
    private Component description = Component.empty();

    ResearchNoteScreen(ResearchNoteMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 320;
        imageHeight = 180;
    }

    private boolean copying() {
        return menu.mode == ResearchNoteMenu.Mode.COPY && !menu.topics.isEmpty();
    }

    @Override protected void init() {
        super.init();
        if (!menu.topics.isEmpty()) select(selected);
        if (!copying()) {
            addRenderableWidget(new JournalButton(leftPos + 182, topPos + 136, 108,
                    Component.translatable("pyrion.note.close"), button -> onClose()));
            return;
        }
        int first = selected / ROWS * ROWS;
        for (int index = first; index < Math.min(first + ROWS, menu.topics.size()); index++) {
            addRenderableWidget(new TopicButton(index));
        }
        if (first > 0) addRenderableWidget(JournalButton.page(leftPos + 28, topPos + 137,
                false, true, button -> turn(-1)));
        if (first + ROWS < menu.topics.size()) addRenderableWidget(JournalButton.page(leftPos + 118, topPos + 137,
                true, true, button -> turn(1)));
        addRenderableWidget(new JournalButton(leftPos + 182, topPos + 136, 108, Component.translatable("pyrion.note.copy"),
                button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected)));
    }

    private void turn(int direction) {
        int first = (selected / ROWS + direction) * ROWS;
        if (first < 0 || first >= menu.topics.size()) return;
        selected = first;
        rebuildWidgets();
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (copying() && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
            turn(key == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private final class TopicButton extends Button {
        private final int index;
        private final ItemStack icon;

        TopicButton(int index) {
            super(leftPos + 22, topPos + 34 + index % ROWS * 20, 126, 18,
                    WorkshopKnowledge.title(menu.topics.get(index)), button -> select(index), DEFAULT_NARRATION);
            this.index = index;
            var key = menu.topics.get(index);
            Item item = switch (key) {
                case "glue" -> WorkshopMaterials.GLUE.get();
                case "thread" -> WorkshopMaterials.THREAD.get();
                default -> Alchemy.ESSENCES.stream().filter(essence -> key.equals(essence.key()))
                        .findFirst().orElseThrow().vial.get();
            };
            icon = new ItemStack(item);
        }

        @Override public void playDownSound(SoundManager manager) {
            manager.play(SimpleSoundInstance.forUI(PyrionSounds.GUIDE_PAGE.get(), 1.08f));
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            boolean chosen = selected == index;
            boolean focused = isHoveredOrFocused();
            if (chosen || focused) {
                int dye = chosen ? 0xffead5ac : 0xff446d5a;
                g.fill(x, y + 2, x + width, y + 16, dye);
                g.fill(x + 2, y + 1, x + width - 2, y + 17, dye);
                if (focused) g.fill(x + 2, y + 1, x + 4, y + 17, chosen ? 0xff94452e : 0xffffedbd);
            } else {
                g.hLine(x + 23, x + width - 4, y + 17, 0x605d9185);
            }
            g.renderItem(icon, x + 3, y + 1);
            JournalButton.label(g, font, getMessage(), x + 20, y + 5, width - 34, chosen ? 0xff293e35 : 0xfff9f3d9);
        }
    }

    private void select(int index) {
        selected = index;
        var key = menu.topics.get(index);
        products.clear();
        description = Component.empty();
        for (var essence : Alchemy.ESSENCES) {
            if (!essence.key().equals(key)) continue;
            var sample = new ItemStack(essence.vial.get());
            products.add(sample);
            if (essence.first != null) {
                description = WorkshopKnowledge.title(essence.first.key()).copy().append(" + ")
                        .append(WorkshopKnowledge.title(essence.second.key()));
            } else {
                description = Component.translatable("pyrion.essence." + key);
                addProduct(key, Pyrion.GLOW_VIAL.get());
                for (var region : Infusion.values()) addProduct(key, region.vial.get());
                for (var carrier : WorkshopMaterials.CARRIERS) {
                    addProduct(key, Alchemy.recipes().product(sample, new ItemStack(carrier), null));
                }
            }
            break;
        }
        for (var batch : WorkshopMaterials.batches()) {
            if (!key.equals(WorkshopKnowledge.required(batch.product()))) continue;
            if (products.isEmpty()) {
                description = batch.source().getDescription().copy().append(" + ").append(batch.receiver().getDescription());
            }
            products.add(new ItemStack(batch.product(), WorkshopMaterials.yieldCount(batch.product())));
        }
        for (var recipe : AdvancedBrewing.recipes()) {
            if (key.equals(recipe.key())) products.add(new ItemStack(recipe.product().get()));
        }
    }

    private void addProduct(String key, Item product) {
        if (key.equals(WorkshopKnowledge.required(product))) products.add(new ItemStack(product));
    }

    @Override protected void renderBg(GuiGraphics g, float tick, int x, int y) {
        Folio.edge(g, leftPos, topPos, imageWidth, imageHeight);
        g.fill(leftPos + 10, topPos + 10, leftPos + 159, topPos + 170, Folio.NIGHT);
        Folio.paper(g, leftPos + 162, topPos + 10, 148, 160);
        g.fill(leftPos + 160, topPos + 10, leftPos + 161, topPos + 170, Folio.SHADOW);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        JournalButton.label(g, font, title, 31, 18, 108, GOLD);
        if (!copying()) {
            int tint = switch (menu.mode) {
                case LEARNED -> 0xffa6dbaf;
                case PENDING -> 0xffffc283;
                case COPY -> 0xffc6dbd1;
            };
            Folio.cut(g, 66, 38, 38, 28, 4, 0xff233a36);
            g.renderItem(new ItemStack(Pyrion.RESEARCH_NOTE.get()), 77, 45);
            var message = switch (menu.mode) {
                case COPY -> "pyrion.note.empty";
                case LEARNED -> "pyrion.note.learned";
                case PENDING -> "pyrion.note.pending";
            };
            int end = centered(g, Component.translatable(message), 85, 74, 128, tint);
            int y = Math.max(106, end + 2);
            if (y + 12 <= 170 && menu.mode == ResearchNoteMenu.Mode.LEARNED) {
                for (int i = 0; i < 3; i++) g.fill(79 + i, y + 5 + i, 81 + i, y + 7 + i, tint);
                for (int i = 0; i < 7; i++) g.fill(82 + i, y + 8 - i, 84 + i, y + 10 - i, tint);
            } else if (y + 12 <= 170 && menu.mode == ResearchNoteMenu.Mode.PENDING) {
                g.renderOutline(82, y, 7, 8, tint);
                g.fill(80, y + 5, 91, y + 12, tint);
                g.fill(85, y + 7, 86, y + 10, Folio.NIGHT);
            }
        } else if (menu.topics.size() > ROWS) {
            var pages = (selected / ROWS + 1) + " / " + Math.ceilDiv(menu.topics.size(), ROWS);
            g.drawString(font, pages, 85 - font.width(pages) / 2, 142, GOLD, false);
        }
        if (menu.topics.isEmpty()) {
            g.renderItem(new ItemStack(Pyrion.RESEARCH_TABLE.get()), 228, 40);
            centered(g, Component.translatable("pyrion.note.blank"), 236, 68, 120, INK);
            return;
        }
        Folio.cut(g, 170, 15, 132, 21, 2, Folio.WASH[2]);
        JournalButton.label(g, font, WorkshopKnowledge.title(menu.topics.get(selected)), 172, 21, 128, Folio.BAND[2]);
        int y = 48;
        for (var product : products) {
            Folio.cut(g, 175, y - 1, 18, 18, 2, 0xffe7d9bb);
            g.renderItem(product, 176, y);
            g.renderItemDecorations(font, product, 176, y);
            var name = product.getHoverName();
            float scale = Math.min(1, 103f / font.width(name));
            g.pose().pushPose();
            g.pose().translate(196, y + 4, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, name, 0, 0, INK, false);
            g.pose().popPose();
            y += 18;
        }
        if (y + font.split(description, 120).size() * 11 <= 136) centered(g, description, 236, y + 1, 120, RUSSET);
    }

    private int centered(GuiGraphics g, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, width)) {
            g.drawString(font, line, x - font.width(line) / 2, y, color, false);
            y += 11;
        }
        return y;
    }
}
