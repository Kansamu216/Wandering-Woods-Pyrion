package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Runtime checks for the Forge data tags and block loot-table closure. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeResourceClosureGameTests {
    private static final String[] BLOCK_TAGS = {
            "climbable", "dirt", "leaves", "logs", "logs_that_burn",
            "mineable/axe", "mineable/hoe", "mineable/pickaxe", "mineable/shovel",
            "needs_stone_tool", "planks", "saplings"
    };
    private static final String[] ITEM_TAGS = {
            "axes", "chest_armor", "enchantable/bow", "enchantable/crossbow",
            "enchantable/durability", "enchantable/sharp_weapon", "foot_armor",
            "head_armor", "hoes", "leaves", "leg_armor", "logs_that_burn",
            "pickaxes", "planks", "saplings", "shovels", "swords"
    };
    private static final String[] COMMON_TAGS = {
            "gems/pyrion", "ingots/pyrion_steel", "ores/pyrion",
            "plates", "plates/copper", "plates/iron",
            "raw_materials/pyrion", "tools/bow", "tools/crossbow",
            "tools/shield", "tools/spear"
    };
    private static final String[] CURIOS_TAGS = {"belt", "bracelet", "necklace"};
    private static final String[] DAMAGE_TYPE_TAGS = {"bypasses_cooldown", "bypasses_shield"};
    private static final String[] ENTITY_LOOT_TABLES = {
            "crown_stag", "forge_golem", "lossa_guard", "rift_eel", "sunfin_marlin", "trenchjaw"
    };

    private PyrionForgeResourceClosureGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_resource_closure")
    public static void migratedTagsLoadAndContainRegisteredContent(GameTestHelper test) {
        for (String path : BLOCK_TAGS) {
            assertTagPresent(test, BuiltInRegistries.BLOCK, Registries.BLOCK, path);
        }
        for (String path : ITEM_TAGS) {
            assertTagPresent(test, BuiltInRegistries.ITEM, Registries.ITEM, path);
        }
        for (String path : COMMON_TAGS) {
            assertTagPresent(test, BuiltInRegistries.ITEM, Registries.ITEM, path, "c");
        }
        assertTagPresent(test, BuiltInRegistries.BLOCK, Registries.BLOCK, "ores/pyrion", "c");
        assertTagPresent(test, BuiltInRegistries.FLUID, Registries.FLUID, "pyrion", "c");
        for (String path : CURIOS_TAGS) {
            assertTagPresent(test, BuiltInRegistries.ITEM, Registries.ITEM, path, "curios");
        }
        Registry<DamageType> damageTypes =
                test.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for (String path : DAMAGE_TYPE_TAGS) {
            assertTagPresent(test, damageTypes, Registries.DAMAGE_TYPE, path);
        }

        assertTagContains(test, BuiltInRegistries.BLOCK, Registries.BLOCK,
                "ores/pyrion", "pyrion_ore", "c");
        assertTagContains(test, BuiltInRegistries.ITEM, Registries.ITEM,
                "plates/iron", "iron_plate", "c");
        assertTagContains(test, BuiltInRegistries.ITEM, Registries.ITEM,
                "belt", "feather_belt", "curios");
        assertTagContains(test, BuiltInRegistries.BLOCK, Registries.BLOCK,
                "mineable/pickaxe", "pyrion_ore");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_resource_closure")
    public static void registeredBlocksHaveResolvedLootTables(GameTestHelper test) {
        int checked = 0;
        for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
            ResourceLocation blockId = entry.getKey().location();
            if (!PyrionIds.MOD_ID.equals(blockId.getNamespace())) {
                continue;
            }

            Block block = entry.getValue();
            ResourceLocation lootId = block.getLootTable();
            if ("minecraft:empty".equals(lootId.toString())) {
                continue;
            }

            LootTable table = test.getLevel().getServer().getLootData().getLootTable(lootId);
            test.assertTrue(table != LootTable.EMPTY,
                    blockId + " has no resolved loot table at " + lootId);
            checked++;
        }

        test.assertTrue(checked > 0, "no registered Pyrion block exposed a loot table");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_resource_closure")
    public static void registeredBossLootTablesResolve(GameTestHelper test) {
        for (String entityPath : ENTITY_LOOT_TABLES) {
            ResourceLocation lootId = id(PyrionIds.MOD_ID, "entities/" + entityPath);
            LootTable table = test.getLevel().getServer().getLootData().getLootTable(lootId);
            test.assertTrue(table != LootTable.EMPTY,
                    "missing boss loot table at " + lootId);
        }
        test.succeed();
    }

    private static <T> void assertTagPresent(
            GameTestHelper test,
            Registry<T> registry,
            ResourceKey<? extends Registry<T>> registryKey,
            String path) {
        assertTagPresent(test, registry, registryKey, path, "minecraft");
    }

    private static <T> void assertTagPresent(
            GameTestHelper test,
            Registry<T> registry,
            ResourceKey<? extends Registry<T>> registryKey,
            String path,
            String namespace) {
        TagKey<T> tag = TagKey.create(registryKey, id(namespace, path));
        test.assertTrue(registry.getTag(tag).isPresent(), "missing tag " + tag);
        test.assertTrue(registry.getTag(tag).get().size() > 0, "empty tag " + tag);
    }

    private static <T> void assertTagContains(
            GameTestHelper test,
            Registry<T> registry,
            ResourceKey<? extends Registry<T>> registryKey,
            String path,
            String value) {
        assertTagContains(test, registry, registryKey, path, value, "minecraft");
    }

    private static <T> void assertTagContains(
            GameTestHelper test,
            Registry<T> registry,
            ResourceKey<? extends Registry<T>> registryKey,
            String path,
            String value,
            String namespace) {
        TagKey<T> tag = TagKey.create(registryKey, id(namespace, path));
        T entry = registry.get(id(PyrionIds.MOD_ID, value));
        test.assertTrue(entry != null, "missing registered entry " + PyrionIds.MOD_ID + ":" + value);
        test.assertTrue(registry.getTag(tag)
                        .map(holders -> holders.contains(registry.wrapAsHolder(entry)))
                        .orElse(false),
                value + " is missing from " + tag);
    }

    private static ResourceLocation id(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }
}
