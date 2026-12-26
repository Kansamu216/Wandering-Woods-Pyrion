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
    static void step(Minecraft mc, WorkshopGuideScreen guide, Path output) {
        var input = field(guide);
        switch (++age) {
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
                for (char c : "回雷".toCharArray()) guide.charTyped(c, 0);
                require(input.getValue().equals("回雷"), "typing");
            }
            case 24 -> {
                shot(mc, output, "search");
                guide.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
                require(!input.visible, "search jump");
            }
            case 32 -> {
                shot(mc, output, "eel");
                guide.mouseClicked(1,1,1);
                require(input.visible && input.getValue().equals("回雷"), "keep search");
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
            case 96 -> {
                System.out.println("JOURNAL_CONTROLS_OK");
                mc.setScreen(null);
                PlaytestDriver.finish(mc);
            }
        }
    }
}
