package dev.kansamu.pyrion.forge.regional;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.research.ResearchTableRuntime;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** RegionalCraft.FLUX, one mechanical batch. Preserve the separate base slot and ward gate. */
public final class RegionalFluxRecipe {
    public static final String KNOWLEDGE = "ward";
    public static final int PYRION = 250;
    public static final int WATER = 250;
    public static final int TICKS = 80;
    private static final ResourceLocation CINDER = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "research/study_cinder");

    private RegionalFluxRecipe() {}

    static boolean known(Player player) {
        // Infusion.CINDER.essence() is WARD. Forge records completed studies by recipe id.
        CompoundTag journal = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound("pyrion:field_journal");
        return journal.getCompound("alchemy_notes").getBoolean(KNOWLEDGE)
                || ResearchTableRuntime.isCompleted(player, CINDER);
    }

    static int slot(ItemStack input) {
        if (input.isEmpty()) return -1;
        if (input.is(PyrionForgeContentCoverageRegistries.STREAK_POWDER.get())) return 0;
        if (input.is(PyrionForgeRegistries.SULFUR_CRYSTAL.get())) return 1;
        return input.is(Items.SAND) ? 2 : -1;
    }

    public static boolean matches(ItemStack source, ItemStack receiver, ItemStack base) {
        return slot(source) == 0 && slot(receiver) == 1 && slot(base) == 2;
    }

    static ItemStack result() {
        return new ItemStack(PyrionForgeContentCoverageRegistries.STREAK_FLUX.get());
    }
}
