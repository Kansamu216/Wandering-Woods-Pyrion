package dev.kansamu.pyrion.verification;

import dev.kansamu.pyrion.common.audio.AudioEvents;
import dev.kansamu.pyrion.common.content.WorkshopParts;
import dev.kansamu.pyrion.common.math.MathSupport;
import dev.kansamu.pyrion.common.motion.AxleMotion;
import dev.kansamu.pyrion.common.state.ChargeRules;
import dev.kansamu.pyrion.common.state.ChargeState;
import dev.kansamu.pyrion.common.world.RegionMap;
import dev.kansamu.pyrion.common.world.WindeyeShape;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small deterministic verification entry point for the first shared slice.
 *
 * <p>This deliberately avoids a Minecraft world and can run in an offline
 * Gradle build after Java compilation.</p>
 */
public final class PortingVerification {
    public static void main(String[] args) {
        verifyAxleMotion();
        verifyWindeyeShape();
        verifyWorkshopParts();
        verifyChargeRules();
        verifyRegionMap();
        verifyAudioEvents();
        System.out.println("Pyrion 1.20.1 porting verification passed");
    }

    private static void verifyAxleMotion() {
        AxleMotion rest = AxleMotion.REST;
        require(rest.rpm(100) == 0, "resting axle must have zero rpm");

        AxleMotion starting = rest.change(0, 60, false);
        require(starting.targetRpm() == 60, "axle target rpm was not recorded");
        require(starting.rpm(6) > 0 && starting.rpm(6) < 60, "rpm ramp must be smooth");
        require(starting.angleAt(12) > 0, "axle angle must advance during the ramp");

        AxleMotion stopped = starting.change(20, 60, true);
        require(stopped.targetRpm() == 0, "blocked axle must stop");
        require(stopped.angleAt(20) == stopped.degrees(), "blocked axle must preserve its stop angle");
    }

    private static void verifyWindeyeShape() {
        WindeyeShape shape = new WindeyeShape(5, 1, 1, 2);
        require(!shape.blocks.isEmpty(), "windeye shape must contain blocks");
        require(!shape.passage.isEmpty(), "windeye shape must contain a passage");
        require(shape.blocks.keySet().stream().noneMatch(shape.passage::contains),
                "windeye blocks must not close the passage");
    }

    private static void verifyWorkshopParts() {
        require(WorkshopParts.BELL.length == 6, "bell part count changed");
        require(WorkshopParts.RAM.length == 20, "ram part count changed");
        require(WorkshopParts.HAMMER.length == 17, "hammer part count changed");
        for (WorkshopParts.Part part : WorkshopParts.HAMMER) {
            require(part.x() <= part.maxX() && part.y() <= part.maxY() && part.z() <= part.maxZ(),
                    "workshop part has inverted bounds");
        }
    }

    private static void verifyChargeRules() {
        ChargeState initial = new ChargeState(0, 100, false, ChargeState.NO_PULSE);
        ChargeState filled = ChargeRules.refill(initial, 40);
        require(filled.amount() == 40, "refill amount is wrong");

        ChargeState spent = ChargeRules.spend(filled, 25, 120);
        require(spent.amount() == 15 && spent.lastPulse() == 120, "spend transition is wrong");
        require(ChargeRules.spend(spent, 20, 121).equals(spent),
                "overspending must leave state unchanged");

        ChargeState reinforced = ChargeRules.reinforce(spent, 600);
        require(reinforced.reinforced() && reinforced.capacity() == 600,
                "reinforced capacity is wrong");
    }

    private static void verifyRegionMap() {
        require(MathSupport.fade(10, 0, 10) == 1, "fade upper endpoint changed");
        require(MathSupport.fade(0, 0, 10) == 0, "fade lower endpoint changed");
        require(MathSupport.fade(5, 0, 10) == .5, "fade midpoint changed");
        require(MathSupport.fade(-5, 0, 10) == 0, "fade must clamp below its interval");
        require(MathSupport.fade(15, 0, 10) == 1, "fade must clamp above its interval");

        require(RegionMap.at(RegionMap.WEST - 1, RegionMap.NORTH) == RegionMap.Region.OUTER,
                "west boundary must remain outside");
        require(RegionMap.at(RegionMap.EAST, RegionMap.NORTH) == RegionMap.Region.OUTER,
                "east boundary must remain outside");
        require(RegionMap.at(RegionMap.WEST, RegionMap.SOUTH) == RegionMap.Region.OUTER,
                "south boundary must remain outside");
        require(RegionMap.at(RegionMap.WEST, RegionMap.NORTH) == RegionMap.Region.ELAN,
                "northwest inclusive corner changed");

        require(RegionMap.at(-500, 0) == RegionMap.Region.VEYRA, "Veyra probe changed");
        require(RegionMap.at(-1000, 1000) == RegionMap.Region.SOVA, "Sova probe changed");
        require(RegionMap.at(0, 1000) == RegionMap.Region.LOSSA, "Lossa probe changed");
        require(RegionMap.at(-1000, 2000) == RegionMap.Region.CANYON, "Canyon probe changed");
        require(RegionMap.at(-2560, -256) == RegionMap.Region.ELAN, "Elan probe changed");

        requireClose(RegionMap.outer(-2559, -255), 1, "outer distance changed");
        requireClose(RegionMap.interior(-500, 0), 0, "interior boundary changed");
        requireClose(RegionMap.forestWest(0), -500, "forest west anchor changed");
        requireClose(RegionMap.forestSouth(0), 768.7497321370669, "forest south anchor changed");
        requireClose(RegionMap.snowline(0), 339, "snowline anchor changed");
        requireClose(RegionMap.thermal(-1000, 2000), 108.89648972176087, "thermal anchor changed");
        requireClose(RegionMap.shore(0, 1000), 231.25026786293313, "shore anchor changed");
    }

    private static void verifyAudioEvents() {
        List<String> resourceKeys = new ArrayList<>();
        Pattern topLevelObject = Pattern.compile("^  \"([^\"]+)\":\\s*\\{\\s*$");
        try (InputStream stream = PortingVerification.class.getResourceAsStream(
                "/assets/pyrion/sounds.json")) {
            if (stream == null) {
                throw new AssertionError("audio resource manifest is missing");
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher matcher = topLevelObject.matcher(line);
                    if (matcher.matches()) {
                        resourceKeys.add(matcher.group(1));
                    }
                }
            }
        } catch (IOException exception) {
            throw new AssertionError("could not read audio resource manifest", exception);
        }

        try {
            AudioEvents.verifyResourceKeys(resourceKeys);
        } catch (IllegalArgumentException exception) {
            throw new AssertionError(exception.getMessage(), exception);
        }
        require(resourceKeys.size() == AudioEvents.EXPECTED_COUNT,
                "audio resource key count changed");
        System.out.println("AudioEvents verified: "
                + AudioEvents.IDS.size() + " IDs, "
                + resourceKeys.size() + " resource keys");
    }

    private static void requireClose(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > 1.0e-9) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private PortingVerification() {
    }
}
