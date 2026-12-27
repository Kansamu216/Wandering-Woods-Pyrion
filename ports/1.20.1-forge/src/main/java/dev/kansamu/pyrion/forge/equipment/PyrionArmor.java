package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;

/**
 * Small Forge-side armor class shared by the steel and driven sets.
 *
 * <p>The 1.20.1 port keeps the armor behavior deliberately compact. The
 * driven set has its own material values and durability, so it can already be
 * used as a meaningful survival upgrade while the later powered-armor
 * abilities remain platform work for a subsequent slice.</p>
 */
public final class PyrionArmor extends ArmorItem {
    public PyrionArmor(ArmorMaterial material, Type type) {
        super(material, type, new Properties().durability(material.getDurabilityForType(type)));
    }
}
