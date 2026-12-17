package dev.kansamu.pyrion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

final class DrivenTools {
    private static final int DIG_COST = 5;
    private static final int WAVE_COST = 40;
    private static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1600, 7.5f, 2.5f, 14,
            () -> Ingredient.of(SteelGear.INGOT.get()));
    static final DeferredItem<SwordItem> SWORD = Pyrion.ITEMS.register("driven_sword", WaveSword::new);
    static final DeferredItem<PickaxeItem> PICKAXE = Pyrion.ITEMS.register("driven_pickaxe", EchoPick::new);
    static final DeferredItem<AxeItem> AXE = Pyrion.ITEMS.register("driven_axe", () ->
            new AxeItem(TIER, new Item.Properties().attributes(AxeItem.createAttributes(TIER, 6, -3.1f))));
    static final DeferredItem<ShovelItem> SHOVEL = Pyrion.ITEMS.register("driven_shovel", () ->
            new ShovelItem(TIER, new Item.Properties().attributes(ShovelItem.createAttributes(TIER, 1.5f, -3))));
    static final DeferredItem<HoeItem> HOE = Pyrion.ITEMS.register("driven_hoe", () ->
            new HoeItem(TIER, new Item.Properties().attributes(HoeItem.createAttributes(TIER, -2, -1))));

    static void register() {
        NeoForge.EVENT_BUS.addListener(DrivenTools::speed);
        NeoForge.EVENT_BUS.addListener(DrivenTools::harvest);
        NeoForge.EVENT_BUS.addListener(DrivenTools::tooltip);
    }

    static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof TieredItem tool && tool.getTier() == TIER;
    }

    static boolean ready(ItemStack stack) {
        return GearCharge.stored(stack) >= GearCharge.cost(stack, stack.is(SWORD.get()) ? WAVE_COST : DIG_COST);
    }

    private static boolean boosted(Player player, ItemStack tool, BlockState block) {
        return isTool(tool) && tool.getItem() instanceof DiggerItem && !player.isShiftKeyDown()
                && !player.isCreative() && !player.isSpectator() && tool.getDestroySpeed(block) > 1
                && tool.isCorrectToolForDrops(block) && ready(tool);
    }

    private static void speed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (boosted(player, player.getMainHandItem(), event.getState())) {
            event.setNewSpeed(event.getNewSpeed() * 2);
        }
    }

    // The drop event carries the pre-durability copy. Debit the live tool only after successful removal.
    private static void harvest(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player) || !isTool(event.getTool())) return;
        ItemStack tool = player.getMainHandItem();
        if (tool.is(event.getTool().getItem()) && boosted(player, tool, event.getState())
                && event.getState().getDestroySpeed(event.getLevel(), event.getPos()) > 0) {
            if (!GearCharge.spend(tool, DIG_COST, event.getLevel().getGameTime())) return;
            if (!ready(tool)) {
                PyrionSounds.depleted(player);
            } else if (PyrionSounds.ready(player, PyrionSounds.GEAR_DIG.get(), 7)) {
                event.getLevel().playSound(null, event.getPos(), PyrionSounds.GEAR_DIG.get(), SoundSource.PLAYERS, .38f, 1);
            }
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!isTool(stack)) return;
        event.getToolTip().add(GearCharge.readout(stack));
        event.getToolTip().add(stack.is(SWORD.get()) ? Component.translatable("pyrion.tools.wave", GearCharge.cost(stack, WAVE_COST))
                : Component.translatable("pyrion.tools.dig", GearCharge.cost(stack, DIG_COST)));
        GearModule.describe(stack, event.getToolTip());
        event.getToolTip().add(Component.translatable("pyrion.armor.refill"));
    }

    private static final class EchoPick extends PickaxeItem {
        EchoPick() { super(TIER, new Properties().attributes(PickaxeItem.createAttributes(TIER, 1, -2.8f))); }

        @Override public InteractionResult useOn(UseOnContext context) {
            var player = context.getPlayer();
            var pick = context.getItemInHand();
            if (player == null || !player.isShiftKeyDown() || player.isSpectator() || !player.mayBuild()
                    || !Infusion.ECHO.active(pick) || player.getCooldowns().isOnCooldown(this)
                    || !context.getLevel().mayInteract(player, context.getClickedPos())) return InteractionResult.PASS;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (GearCharge.stored(pick) < 25) {
                PyrionSounds.depleted(player);
                return InteractionResult.FAIL;
            }
            // Throttle empty searches as well, but only a visible answer costs liquid.
            player.getCooldowns().addCooldown(this, 30);
            if (!SpellPage.seek(level, context, true)) return InteractionResult.FAIL;
            GearCharge.spend(pick, 25, level.getGameTime());
            level.playSound(null, context.getClickedPos(), PyrionSounds.UNFOLD.get(), SoundSource.PLAYERS, .55f, .85f);
            return InteractionResult.CONSUME;
        }
    }

    private static final class WaveSword extends SwordItem {
        WaveSword() { super(TIER, new Properties().attributes(SwordItem.createAttributes(TIER, 3, -2.4f))); }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                    || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(stack);
            if (!ready(stack)) {
                if (!level.isClientSide) {
                    PyrionSounds.depleted(player);
                }
                return InteractionResultHolder.fail(stack);
            }
            if (level instanceof ServerLevel server && GearCharge.spend(stack, WAVE_COST, server.getGameTime())) {
                player.getCooldowns().addCooldown(this, 24);
                cast(server, player);
                stack.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        private static void cast(ServerLevel level, Player player) {
            var start = player.getEyePosition();
            var delta = player.getLookAngle().scale(12);
            var end = level.clip(new ClipContext(start, start.add(delta), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
            var hit = ProjectileUtil.getEntityHitResult(player, start, end, player.getBoundingBox()
                    .expandTowards(delta).inflate(1), entity -> entity instanceof Enemy && entity.isAlive()
                    && entity.isPickable() && !player.isAlliedTo(entity), start.distanceToSqr(end));
            if (hit != null) {
                end = hit.getLocation();
                hit.getEntity().hurt(level.damageSources().thrown(player, player), 6);
            }
            var travel = end.subtract(start);
            level.sendParticles(Pyrion.WAVE.get(), start.x, start.y, start.z, 0, travel.x, travel.y, travel.z, 1);
            level.playSound(null, player.blockPosition(), PyrionSounds.GEAR_WAVE.get(), SoundSource.PLAYERS, .7f, 1);
        }
    }
}
