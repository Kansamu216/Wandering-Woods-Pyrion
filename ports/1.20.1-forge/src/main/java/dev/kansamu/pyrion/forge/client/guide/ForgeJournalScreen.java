package dev.kansamu.pyrion.forge.client.guide;

import dev.kansamu.pyrion.common.world.RegionMap;
import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.guide.WorkshopGuideItem.Page;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.lwjgl.glfw.GLFW;

final class ForgeJournalScreen extends Screen {
    private static final ResourceLocation BOOK = new ResourceLocation(PyrionIds.MOD_ID, "textures/gui/field_journal.png");
    private static final ResourceLocation SKETCHES = new ResourceLocation(PyrionIds.MOD_ID, "textures/gui/journal_sketches.png");
    private static final Page[] PAGES = Page.values();
    private static final int GOLD = 0xffffd384, MINT = 0xffa9e6bb, INK = 0xff40291e, RUSSET = 0xff82492a;
    private int index, bookWidth, bookHeight, top;
    private Button previous, next;

    ForgeJournalScreen() {
        super(Component.translatable("item.pyrion.workshop_guide"));
    }

    @Override
    protected void init() {
        bookWidth = Math.min(480, width - 8);
        bookHeight = Math.min(270, height - 32);
        top = (height - bookHeight - 24) / 2;
        int y = top + bookHeight + 2;
        previous = addRenderableWidget(Button.builder(Component.translatable("guide.pyrion.forge.previous"), b -> turn(-1))
                .bounds(width / 2 - 122, y, 76, 20).build());
        next = addRenderableWidget(Button.builder(Component.translatable("guide.pyrion.forge.next"), b -> turn(1))
                .bounds(width / 2 + 46, y, 76, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 38, y, 76, 20).build());
        turn(0);
    }

    private void turn(int delta) {
        index = Math.max(0, Math.min(PAGES.length - 1, index + delta));
        previous.active = index > 0;
        next.active = index < PAGES.length - 1;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turn(-1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turn(1);
            case GLFW.GLFW_KEY_HOME -> turn(-PAGES.length);
            case GLFW.GLFW_KEY_END -> turn(PAGES.length);
            default -> { return super.keyPressed(key, scan, modifiers); }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (amount != 0) turn(amount > 0 ? -1 : 1);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        renderBackground(g);
        int mid = width / 2;
        g.blit(BOOK, mid - bookWidth / 2, top, bookWidth, bookHeight, 0f, 0f, 320, 180, 320, 180);
        Page page = PAGES[index];
        int left = mid - bookWidth / 4, right = mid + bookWidth / 4;
        int textX = mid + 15, textWidth = bookWidth / 2 - 32;
        g.drawCenteredString(font, title, left, top + 23, GOLD);
        illustrate(g, page, left, top + bookHeight / 2);
        Component heading = Component.translatable(page.key);
        g.drawString(font, heading, right - font.width(heading) / 2, top + 23, RUSSET, false);
        g.fill(textX, top + 37, textX + textWidth, top + 38, 0x8082492a);
        int y = top + 45;
        boolean chinese = "zh_cn".equals(minecraft.getLanguageManager().getSelected());
        for (var line : font.split(page.body(chinese), textWidth)) {
            g.drawString(font, line, textX, y, INK, false);
            y += font.lineHeight + 2;
        }
        String number = (index + 1) + " / " + PAGES.length;
        g.drawString(font, number, right - font.width(number) / 2, top + bookHeight - 31, RUSSET, false);
        super.render(g, mouseX, mouseY, tick);
    }

    private void illustrate(GuiGraphics g, Page page, int x, int y) {
        if (page.seal != null) {
            ItemLike target = switch (page) {
                case STAG -> PyrionForgeExtendedRegistries.CROWN_STONE.get();
                case GOLEM -> PyrionForgeExtendedRegistries.FORGE_SEAL.get();
                default -> PyrionForgeContentCoverageRegistries.LOSSA_CACHE.get();
            };
            g.renderItem(new ItemStack(PyrionForgeExtendedRegistries.PYRION_TOTEM.get()), x - 20, y - 53);
            g.renderItem(new ItemStack(target), x + 4, y - 53);
            position(g, "seal", page.seal, x, y - 25);
            position(g, "center", page.center, x, y + 12);
        } else if (page == Page.MELTING || page == Page.STEEL) {
            boolean melting = page == Page.MELTING;
            var machine = melting ? dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.KILN_CORE
                    : dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE;
            g.renderItem(new ItemStack(machine), x - 8, y - 30);
            g.renderItem(new ItemStack(melting ? dev.kansamu.pyrion.forge.PyrionForgeRegistries.PYRION_CRYSTAL.get()
                    : net.minecraft.world.item.Items.IRON_INGOT), x - 28, y - 6);
            g.renderItem(new ItemStack(net.minecraft.world.item.Items.COAL), x + 12, y - 6);
            g.renderItem(new ItemStack(melting ? dev.kansamu.pyrion.forge.PyrionForgeRegistries.TANK.get().asItem()
                    : dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT), x - 8, y + 18);
        } else if (page == Page.FRAME) {
            // Front elevation. The two feet are unrestricted, unlike the posts above them.
            for (int i = 0; i < 4; i++) {
                g.renderItem(new ItemStack(PyrionForgeContentCoverageRegistries.JADEVEIN_LOG.get()), x - 32 + i * 16, y - 40);
            }
            for (int i = 0; i < 3; i++) {
                var post = new ItemStack(PyrionForgeContentCoverageRegistries.REDHEART_LOG.get());
                g.renderItem(post, x - 32, y - 24 + i * 16);
                g.renderItem(post, x + 16, y - 24 + i * 16);
            }
            g.renderItem(new ItemStack(PyrionForgeExtendedRegistries.GROVE_SILL.get()), x - 16, y + 24);
            g.renderItem(new ItemStack(PyrionForgeContentCoverageRegistries.JADEVEIN_PLANKS.get()), x, y + 24);
        } else if (page.waypoint != null) {
            for (var strip : ATLAS) {
                g.fill(x + strip.left, y + strip.top, x + strip.right, y + strip.top + 2, strip.color);
            }
            int dx = (page.waypoint.getX() - RegionMap.WEST) * 96 / RegionMap.SIDE - 48;
            int dz = (page.waypoint.getZ() - RegionMap.NORTH) * 96 / RegionMap.SIDE - 48;
            g.fill(x + dx - 5, y + dz - 5, x + dx + 5, y + dz + 5, INK);
            g.fill(x + dx - 3, y + dz - 3, x + dx + 3, y + dz + 3, GOLD);
            g.drawCenteredString(font, Component.translatable("guide.pyrion.forge.north"), x, y - 60, MINT);
        } else {
            int sketch = switch (page) {
                case START -> 2;
                case SUPPLIES -> 1;
                case RESEARCH -> 3;
                case TRIALS -> 7;
                default -> 5;
            };
            g.blit(SKETCHES, x - 48, y - 44, 96, 88, sketch * 48f, 0f, 48, 44, 576, 44);
        }
    }

    private record Strip(int left, int right, int top, int color) {}
    private static final java.util.List<Strip> ATLAS = atlas();

    // Sample the same north-up atlas as worldgen once, merging adjacent cells per row.
    private static java.util.List<Strip> atlas() {
        var strips = new java.util.ArrayList<Strip>();
        for (int row = 0; row < 48; row++) {
            int z = RegionMap.NORTH + (2 * row + 1) * RegionMap.SIDE / 96;
            for (int start = 0; start < 48;) {
                var region = RegionMap.at(RegionMap.WEST + (2 * start + 1) * RegionMap.SIDE / 96, z);
                int end = start + 1;
                while (end < 48 && RegionMap.at(RegionMap.WEST + (2 * end + 1) * RegionMap.SIDE / 96, z) == region) end++;
                strips.add(new Strip(start * 2 - 48, end * 2 - 48, row * 2 - 48, switch (region) {
                    case VEYRA -> 0xff275548;
                    case ELAN -> 0xff749c67;
                    case SOVA -> 0xffa4cada;
                    case CANYON -> 0xffb06541;
                    case LOSSA, OUTER -> 0xff407b9d;
                }));
                start = end;
            }
        }
        return strips;
    }

    private void position(GuiGraphics g, String label, BlockPos pos, int x, int y) {
        g.drawCenteredString(font, Component.translatable("guide.pyrion.forge." + label), x, y, MINT);
        g.drawCenteredString(font, pos.toShortString(), x, y + 13, GOLD);
    }
}
