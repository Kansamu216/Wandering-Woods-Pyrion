package dev.kansamu.pyrion.forge.client.entity;

import net.minecraft.resources.ResourceLocation;

/** Common-safe identifiers shared with the headless resource checks. */
public enum MainlineSkins {
    FAUNA("woodland_fauna", "woodland_fauna"),
    STAG("crown_stag", "silk_hare"),
    GOLEM("forge_golem", null),
    EEL("lossa_eel", "rift_eel"),
    MARLIN("lossa_marlin", "sunfin_marlin"),
    GUARD("lossa_guardian", "lossa_guard"),
    TRENCHJAW("trenchjaw", "trenchjaw");

    public final ResourceLocation id;
    private final String name;

    MainlineSkins(String id, String name) {
        this.id = new ResourceLocation("pyrion", id);
        this.name = name;
    }

    public ResourceLocation skin() {
        if (name == null) throw new IllegalStateException("Golem uses block sprites");
        return new ResourceLocation("pyrion", "textures/entity/" + name + ".png");
    }

    public ResourceLocation glow() {
        return new ResourceLocation("pyrion", "textures/entity/" + name + "_glow.png");
    }

    public static ResourceLocation finish(String key) {
        return new ResourceLocation("pyrion", "block/forge/" + key);
    }
}
