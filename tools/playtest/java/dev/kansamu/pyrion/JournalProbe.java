package dev.kansamu.pyrion;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Isolated client. Exercise ordinary controls over fresh and synthetic reading snapshots. */
final class JournalProbe {
    private static int age, sceneTicks;
    static void scene(Minecraft mc, Path output) {
        if (age >= 95 && (mc.screen == null || mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) {
            tour(mc, null, output, age++ - 95);
            return;
        }
        if (age != 72 || mc.screen == null) return;
        if (++sceneTicks == 45) {
            shot(mc, output, "ponder");
            mc.screen.onClose();
            require(mc.screen instanceof WorkshopGuideScreen, "Ponder return");
            System.out.println("JOURNAL_PONDER_RETURN_OK");
        }
    }
    private static void shot(Minecraft mc, Path output, String id) {
        Screenshot.grab(output.toFile(), "journal-" + id + ".png", mc.getMainRenderTarget(),
                msg -> System.out.println("JOURNAL_CAPTURE " + msg.getString()));
    }
    private static void require(boolean ok, String label) {
        if (!ok) throw new IllegalStateException("Journal check failed " + label);
    }
    private static EditBox field(WorkshopGuideScreen guide) {
        return guide.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
    }
    private static void button(WorkshopGuideScreen guide, String id) {
        var label = Component.translatable(id).getString();
        var b = guide.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(x -> x.visible && x.getMessage().getString().equals(label)).findFirst().orElseThrow();
        guide.mouseClicked(b.getX()+5, b.getY()+5, 0);
        guide.mouseReleased(b.getX()+5, b.getY()+5, 0);
    }
    private static final List<String> LOCALES = List.of("zh_cn", "en_us", "fr_fr", "ja_jp", "zh_tw");
    private static void show(Minecraft mc, String page) {
        mc.setScreen(new WorkshopGuideScreen(new WorkshopGuide.Progress(0, 0, page, "12, 70, 18", true,
                List.of("woods","lossa","forest_wood","seal_guard","assembly_table","study","frame","jade","gate","glue","steel"))));
    }
    private static Component cue;
    static void hud(net.minecraft.client.gui.GuiGraphics gui) {
        if (cue != null) new BossRibbon(gui, 12).hint(cue, 1f, 48);
    }
    private static void tour(Minecraft mc, WorkshopGuideScreen screen, Path out, int tick) {
        int i = tick / 104;
        if (i >= LOCALES.size()) {
            System.out.println("JOURNAL_CONTROLS_OK");
            mc.setScreen(null);
            PlaytestDriver.finish(mc);
            return;
        }
        String lang = LOCALES.get(i);
        String prefix = lang+"-";
        switch (tick % 104) {
            case 0 -> {
                if(i!=0) {
                    mc.getLanguageManager().setSelected(lang);
                    mc.options.languageCode = lang;
                    mc.reloadResourcePacks();
                }
            }
            case 4 -> {
                require(mc.getLanguageManager().getSelected().equals(lang), "language "+lang);
                System.out.println("JOURNAL_LOCALE " + lang + " " + Component.translatable("manual.pyrion.seal_eel").getString());
                show(mc, "gate");
            }
            case 12 -> {shot(mc,out,prefix+"gate");show(mc,"lossa");}
            case 20 -> {shot(mc,out,prefix+"lossa");show(mc,"outfitting");}
            case 28 -> {
                shot(mc,out,prefix+"gear");
                screen.mouseScrolled(screen.width*.35,screen.height*.5,0,-1);
            }
            case 37 -> {shot(mc,out,prefix+"gear2");show(mc, "seal_eel");}
            case 45 -> {
                shot(mc,out,prefix+"eel");
                mc.setScreen(new WorkshopGuideScreen(new WorkshopGuide.Progress(0,0,"","",true,List.of("lossa","woods","seal_guard"))));
            }
            case 52 -> {
                shot(mc,out,prefix+"leads");
                var search=field(screen);
                require(search.visible, "search input "+lang);
                search.setValue("zztest-missing");
            }
            case 59 -> {shot(mc,out,prefix+"empty");show(mc,"trail_elan");}
            case 69 -> {
                shot(mc,out,prefix+"elan");
                mc.setScreen(null);
                cue = Component.translatable("pyrion.stag.channel",
                    Component.translatable(Pyrion.RESONANT_FRUIT.get().getDescriptionId()).withColor(0xffac75));
            }
            case 76 -> {
                shot(mc,out,prefix+"stag");
                cue = Component.translatable("pyrion.lossa_guard.tide").withColor(0x9af2ff);
            }
            case 83 -> {
                shot(mc,out,prefix+"guard");
                cue = Component.translatable("pyrion.lossa_eel.charge").withColor(0xd7c2ff);
            }
            case 90 -> {
                shot(mc,out,prefix+"charge");
                cue = null;
                var tip = Component.translatable("pyrion.rain_cache.overflow");
                var book = Pyrion.JOURNAL.get().getDefaultInstance();
                WorkshopHints.accept(new WorkshopReading(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(book.getItem()),
                        mc.level.dimension().location(), mc.player.blockPosition(), tip));
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player) {
                    @Override public void render(net.minecraft.client.gui.GuiGraphics gui, int x, int y, float partial) {
                        super.render(gui, 0, 0, partial);
                        gui.renderTooltip(font, book, leftPos + 16, topPos + 148);
                    }
                });
            }
            case 97 -> {
                shot(mc,out,prefix+"overflow");
                WorkshopHints.clear();
                show(mc,"gate");
            }
        }
    }
    static void step(Minecraft mc, WorkshopGuideScreen guide, Path output) {
        var input = field(guide);
        if (age >= 95) {
            tour(mc,guide,output,age++ - 95);
            return;
        }
        switch (++age) {
            // The cover runs on wall time and may still be opening during catch-up ticks.
            case 1 -> { guide.mouseClicked(1, 1, 0); guide.mouseReleased(1, 1, 0); }
            case 6 -> {
                require(input.visible, "fresh opening");
                shot(mc, output, "start");
                button(guide, "manual.pyrion.ore");
            }
            case 12 -> {
                require(!input.visible, "ore article");
                shot(mc, output, "ore");
                guide.keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0);
                require(input.visible, "back to index");
                mc.setScreen(new WorkshopGuideScreen(new WorkshopGuide.Progress(0,0,"","12, 70, 18",true,
                        List.of("woods","lossa","forest_wood","seal_guard"))));
            }
            case 18 -> {
                require(input.visible, "progress change");
                shot(mc, output, "coast");
                guide.mouseClicked(input.getX()+3,input.getY()+3,0);
                for (char c : Component.translatable("manual.pyrion.seal_eel").getString().toCharArray()) guide.charTyped(c, 0);
                require(input.getValue().equals(Component.translatable("manual.pyrion.seal_eel").getString()), "typing");
            }
            case 24 -> {
                shot(mc, output, "search");
                guide.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
                require(!input.visible, "search jump");
            }
            case 32 -> {
                shot(mc, output, "eel");
                guide.mouseClicked(1,1,1);
                require(input.visible && input.getValue().equals(Component.translatable("manual.pyrion.seal_eel").getString()), "keep search");
                guide.mouseClicked(1,1,1);
                require(input.getValue().isEmpty(), "clear search");
                button(guide,"journal.pyrion.bookmark.exploration");
            }
            case 38 -> {
                require(!input.visible, "atlas");
                shot(mc, output, "atlas");
                button(guide,"journal.pyrion.shelf.woods");
            }
            case 42 -> {
                shot(mc, output, "woods");
                button(guide,"journal.pyrion.shelf.paths");
                button(guide,"manual.pyrion.trail_elan");
            }
            case 47 -> {
                shot(mc, output, "elan");
                guide.mouseClicked(1,1,1);
                button(guide, "journal.pyrion.shelf.gates");
                button(guide, "manual.pyrion.gate");
            }
            case 53 -> {
                shot(mc, output, "gate");
                if (!Pyrion.withCreate()) {
                    guide.handlePonder(false);
                    for (int n = 0; n < 12; n++) guide.handlePonder(true);
                    require(mc.screen == guide, "standalone");
                    System.out.println("JOURNAL_STANDALONE_OK");
                } else {
                    JournalPonderProbe.checkScenes();
                    var key = JournalPonder.hint().getString();
                    require(guide.children().stream().anyMatch(c -> c instanceof Button b && b.visible
                            && b.getMessage().getString().equals(key)), "Ponder hint " + key);
                    guide.handlePonder(false);
                    for (int n = 0; n < 8; n++) guide.handlePonder(true);
                    require(mc.screen == guide, "short press");
                    guide.handlePonder(false);
                    System.out.println("JOURNAL_PONDER_HINT " + key);
                }
            }
            case 72 -> {
                if (Pyrion.withCreate()) {
                    guide.handlePonder(false);
                    for (int n = 0; n < 10; n++) guide.handlePonder(true);
                    require(mc.screen != null && mc.screen.getClass().getSuperclass().getSimpleName().equals("PonderUI"), "hold to Ponder");
                }
            }
            case 78 -> {
                shot(mc, output, "back");
                require(!Pyrion.withCreate() || sceneTicks == 45, "returned from scene");
                guide.keyPressed(GLFW.GLFW_KEY_BACKSPACE,0,0);
                button(guide,"journal.pyrion.shelf.tide");
                button(guide,"journal.pyrion.front.index");
                require(input.visible, "index button");
                mc.setScreen(new WorkshopGuideScreen(new WorkshopGuide.Progress(0,0,"study","",true,List.of("study","jade","frame"))));
            }
            case 85 -> {
                require(!input.visible, "explicit research page");
                shot(mc, output, "research");
            }

        }
    }
}
