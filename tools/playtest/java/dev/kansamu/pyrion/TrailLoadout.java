package dev.kansamu.pyrion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import static dev.kansamu.pyrion.TrailBag.*;

/** Optional test fixture. No resupply between encounters, no vials and no enchantments. */
final class TrailLoadout {
    static final String MODE = System.getProperty("pyrion.trailGear", "steel");
    static final boolean ISSUED = !MODE.equals("steel");
    private static final boolean RED = MODE.equals("reinforced");
    private static final int CAPACITY = RED ? 1500 : 1000;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private static Item item(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> SteelGear.DRIVEN_HELMET.get();
            case CHEST -> SteelGear.DRIVEN_CHEST.get();
            case LEGS -> SteelGear.DRIVEN_LEGS.get();
            case FEET -> SteelGear.DRIVEN_BOOTS.get();
            case MAINHAND -> DrivenTools.SWORD.get();
            case OFFHAND -> PyrionShield.DRIVEN.get();
            default -> throw new IllegalArgumentException(slot.name());
        };
    }

    private static int encounter = -1;
    private static double attack;

    static void issue(ServerPlayer player) {
        // Client ATTACK_DAMAGE can remain at the base value. Observe actual sword swings server-side.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) -> {
                    if (encounter < 0 || attack != 0 || !(event.getEntity() instanceof ServerPlayer user)
                            || !user.getMainHandItem().is(DrivenTools.SWORD.get())) return;
                    attack = user.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    String boss = switch (encounter) {
                        case 0 -> "STAG";
                        case 1 -> "FORGE";
                        default -> LossaTrials.at(TrailClient.SEALS[encounter]).name();
                    };
                    log("BLADE boss=" + boss + " gear=" + MODE + " attack=" + attack);
                });
        var tank = new FluidTank(SLOTS.length * CAPACITY);
        tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), tank.getCapacity()));
        for (var slot : SLOTS) {
            var piece = new ItemStack(item(slot));
            if (slot == EquipmentSlot.HEAD) piece = GearModule.with(piece, new ItemStack(InlayCore.TIDE.get()));
            if (RED) piece = GearCharge.reinforce(piece);
            GearCharge.refill(piece, tank);
            check(GearCharge.stored(piece) == CAPACITY, "underfilled " + slot);
            if (slot == EquipmentSlot.MAINHAND) player.getInventory().setItem(0, piece);
            else player.setItemSlot(slot, piece);
        }
        log("ISSUED gear=" + MODE + " pieces=6 each=" + CAPACITY + " module=tide");
    }

    static void audit(ServerPlayer player, int trial, boolean after) {
        if (!ISSUED) return;
        if (after) {
            check(encounter == trial && attack == (RED ? 8.5 : 7.5), "wrong server attack " + attack);
            encounter = -1;
        } else {
            encounter = trial;
            attack = 0;
        }
        var fuel = new java.util.StringJoiner(",");
        for (var slot : SLOTS) {
            var piece = slot == EquipmentSlot.MAINHAND ? player.getInventory().getItem(0) : player.getItemBySlot(slot);
            check(piece.is(item(slot)) && !piece.isEnchanted() && GearCharge.reinforced(piece) == RED
                    && GearCharge.capacity(piece) == CAPACITY, "wrong gear " + slot + " " + piece);
            fuel.add(Integer.toString(GearCharge.stored(piece)));
        }
        var helm = player.getItemBySlot(EquipmentSlot.HEAD);
        check(InlayCore.TIDE.active(helm), "missing tide core");
        int armor = player.getArmorValue();
        double toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        check(armor == (RED ? 22 : 20) && toughness == (RED ? 16 : 12), "wrong armor stats " + armor + "/" + toughness);
        if (trial >= 2 && after) check(GearCharge.stored(helm) < CAPACITY && player.getAirSupply() > 0, "no air");
        log("LOADOUT trial=" + trial + " gear=" + MODE + " after=" + after + " armor=" + armor
                + " toughness=" + toughness + " fuel=" + fuel + " swordWear=" + player.getInventory().getItem(0).getDamageValue()
                + " air=" + player.getAirSupply());
    }
}
