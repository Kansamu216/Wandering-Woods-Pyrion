package dev.kansamu.pyrion.forge.encounter;

import com.google.gson.JsonParser;
import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.guide.WorkshopGuideItem.Page;
import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeIllustratedJournalGameTests {
    private PyrionForgeIllustratedJournalGameTests() {}

    @GameTest(template = "empty", batch = "pyrion_illustrated_journal")
    public static void illustratedJournalRecordsBothHandsOnServer(GameTestHelper test) {
        for (var hand : InteractionHand.values()) {
            var player = test.makeMockPlayer();
            var stack = new ItemStack(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get());
            player.setItemInHand(hand, stack);
            test.assertTrue(!SurvivalProgressionRuntime.hasGuideOpened(player), "Unexpected prior read");
            var result = stack.getItem().use(test.getLevel(), player, hand);
            test.assertTrue(result.getResult().consumesAction() && result.getObject() == stack
                    && stack.getCount() == 1, "Guide use changed the stack in " + hand);
            test.assertTrue(SurvivalProgressionRuntime.hasGuideOpened(player)
                    && SurvivalProgressionRuntime.hasGuideReceived(player), "Missing guide progress for " + hand);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_illustrated_journal")
    public static void illustratedJournalMatchesAllChallengeSites(GameTestHelper test) {
        for (var site : ChallengeSite.values()) {
            Page page = Page.valueOf(site.name());
            test.assertTrue(site.seal.equals(page.seal), "Wrong trigger for " + site);
            test.assertTrue(site.center.equals(page.center), "Wrong arena for " + site);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_illustrated_journal")
    public static void illustratedJournalHasBothLanguages(GameTestHelper test) {
        for (String locale : List.of("zh_cn", "en_us")) {
            String path = "/assets/pyrion/lang/" + locale + ".json";
            try (var input = PyrionForgeIllustratedJournalGameTests.class.getResourceAsStream(path)) {
                test.assertTrue(input != null, "Missing " + path);
                var lang = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
                for (var page : Page.values()) {
                    for (String key : List.of(page.key, page.key + ".body")) {
                        test.assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), locale + " " + key);
                    }
                }
                for (String label : List.of("previous", "next", "seal", "center", "north")) {
                    test.assertTrue(lang.has("guide.pyrion.forge." + label), locale + " " + label);
                }
            } catch (IOException ex) {
                test.fail("Could not read " + path + " " + ex.getMessage());
            }
        }
        test.succeed();
    }
}
