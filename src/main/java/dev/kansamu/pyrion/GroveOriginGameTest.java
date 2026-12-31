package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GroveOriginGameTest {
    private static final String SILL = "pyrion:grove_sill";

    @GameTest(template = "tree_test")
    public static void legacySillSurvivesDeathAndReload(GameTestHelper test) {
        var level = test.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "OldGate");
        var original = new FakePlayer(level, profile);
        var sill = new BlockPos(-391, 72, 157);
        original.getPersistentData().putLong(SILL, sill.asLong());
        var loaded = new FakePlayer(level, profile);
        loaded.load(original.saveWithoutId(new CompoundTag()));
        test.assertTrue(sill.equals(GroveTravel.origin(loaded.getPersistentData(), level)), "Old gate unreadable");

        // Exercise NeoForge's clone event without entering another gate, which would overwrite the evidence.
        var respawned = new FakePlayer(level, profile);
        respawned.restoreFrom(loaded, false);
        var data = respawned.getPersistentData();
        test.assertTrue(!data.contains(SILL) && data.getCompound(Player.PERSISTED_NBT_TAG).getLong(SILL) == sill.asLong(),
                "Death lost the alpha.1 gate or failed to migrate it");
        var rejoined = new FakePlayer(level, profile);
        rejoined.load(respawned.saveWithoutId(new CompoundTag()));
        test.assertTrue(sill.equals(GroveTravel.origin(rejoined.getPersistentData(), level)), "Reload lost migrated gate");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void currentSillWinsAcrossPlayerClones(GameTestHelper test) {
        var level = test.getLevel();
        var a = new GameProfile(UUID.randomUUID(), "GateA");
        var b = new GameProfile(UUID.randomUUID(), "GateB");
        var left = new BlockPos(289, 81, -444);
        var right = new BlockPos(-762, 68, 21);
        var first = new FakePlayer(level, a);
        var second = new FakePlayer(level, b);
        GroveTravel.rememberOrigin(first.getPersistentData(), left);
        first.getPersistentData().putLong(SILL, right.asLong());
        second.getPersistentData().putLong(SILL, right.asLong());
        var cloneB = new FakePlayer(level, b);
        var cloneA = new FakePlayer(level, a);
        cloneB.restoreFrom(second, true);
        cloneA.restoreFrom(first, false);
        test.assertTrue(left.equals(GroveTravel.origin(cloneA.getPersistentData(), level))
                && right.equals(GroveTravel.origin(cloneB.getPersistentData(), level)),
                "Clone mixed personal gates or preferred a stale root key");
        GroveTravel.rememberOrigin(cloneB.getPersistentData(), right.east());
        test.assertTrue(left.equals(GroveTravel.origin(cloneA.getPersistentData(), level)),
                "Another player's entry overwrote the first gate");
        test.succeed();
    }
}
