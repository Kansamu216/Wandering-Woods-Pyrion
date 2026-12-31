package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

final class DrivenTools {
    private static final int DIG_COST = 5;
    private static final int SEEK_COST = 25;
    private static final int WAVE_COST = 40;
    private static final Set<ServerPlayer> HARVESTING = new HashSet<>();
    private static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, GearCharge.DURABILITY, 8.5f, 3.5f, 16,
            () -> Ingredient.of(SteelGear.INGOT.get()));
    static final DeferredItem<SwordItem> SWORD = Pyrion.ITEMS.register("driven_sword", WaveSword::new);
    static final DeferredItem<PickaxeItem> PICKAXE = Pyrion.ITEMS.register("driven_pickaxe", EchoPick::new);
    static final DeferredItem<AxeItem> AXE = Pyrion.ITEMS.register("driven_axe", () ->
            new AxeItem(TIER, new Item.Properties().attributes(AxeItem.createAttributes(TIER, 5.5f, -3))));
    static final DeferredItem<ShovelItem> SHOVEL = Pyrion.ITEMS.register("driven_shovel", () ->
            new ShovelItem(TIER, new Item.Properties().attributes(ShovelItem.createAttributes(TIER, 1.5f, -3))));
    static final DeferredItem<HoeItem> HOE = Pyrion.ITEMS.register("driven_hoe", () ->
            new HoeItem(TIER, new Item.Properties().attributes(HoeItem.createAttributes(TIER, -2, -1))));

    static void register() {
        NeoForge.EVENT_BUS.addListener(DrivenTools::speed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DrivenTools::harvest);
        NeoForge.EVENT_BUS.addListener(DrivenTools::tooltip);
    }

    static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof TieredItem tool && tool.getTier() == TIER;
    }

    static boolean ready(ItemStack stack) {
        return GearCharge.stored(stack) >= (stack.is(SWORD.get()) ? WAVE_COST : DIG_COST);
    }

    private static boolean boosted(Player player, ItemStack tool, BlockState block) {
        return isTool(tool) && tool.getItem() instanceof DiggerItem && !player.isShiftKeyDown()
                && !player.isCreative() && !player.isSpectator() && tool.getDestroySpeed(block) > 1
                && tool.isCorrectToolForDrops(block) && ready(tool);
    }

    private static void speed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (boosted(player, player.getMainHandItem(), event.getState())) {
            event.setNewSpeed(event.getNewSpeed() * (InlayCore.AMPLIFY.active(player.getMainHandItem()) ? 3 : 2));
        }
    }

    // The drop event carries the pre-durability copy. Debit the live tool only after successful removal.
    private static void harvest(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || HARVESTING.contains(player)
                || !isTool(event.getTool())) return;
        ItemStack tool = player.getMainHandItem();
        if (tool.is(event.getTool().getItem()) && boosted(player, tool, event.getState())
                && event.getState().getDestroySpeed(event.getLevel(), event.getPos()) > 0) {
            if (!GearCharge.spend(tool, DIG_COST, event.getLevel().getGameTime())) return;
            if (tool.is(PICKAXE.get()) && GearCharge.stored(tool) >= SEEK_COST
                    && SampleVial.echoActive(player, event.getLevel().getGameTime())
                    && InlayCore.AMPLIFY.active(tool) && InlayCore.AMPLIFY.active(event.getTool())
                    && SpellPage.followOre(event.getLevel(), player, event.getPos(), event.getState())) {
                GearCharge.spend(tool, SEEK_COST, event.getLevel().getGameTime());
            }
            boolean chain = InlayCore.CHAIN.active(tool);
            if (ready(tool) && (chain || InlayCore.SPREAD.active(tool))) {
                HARVESTING.add(player);
                try {
                    harvestNearby(player, tool, event.getPos(), event.getState(), chain);
                } finally {
                    HARVESTING.remove(player);
                }
            }
            if (!ready(tool)) {
                PyrionSounds.depleted(player);
            } else if (PyrionSounds.ready(player, PyrionSounds.GEAR_DIG.get(), 7)) {
                event.getLevel().playSound(null, event.getPos(), PyrionSounds.GEAR_DIG.get(), SoundSource.PLAYERS, .38f, 1);
            }
        }
    }

    // Use the normal survival break path for each block, including protection events,
    // enchantments and durability. Charge only after confirming the block actually changed.
    private static void harvestNearby(ServerPlayer player, ItemStack tool, BlockPos origin, BlockState first, boolean chain) {
        var level = player.serverLevel();
        var frontier = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        visited.add(origin);
        if (chain) {
            for (var side : Direction.values()) frontier.add(origin.relative(side));
        } else {
            var axis = player.getNearestViewDirection().getAxis();
            int x = axis == Direction.Axis.X ? 0 : 1;
            int y = axis == Direction.Axis.Y ? 0 : 1;
            int z = axis == Direction.Axis.Z ? 0 : 1;
            for (var pos : BlockPos.betweenClosed(origin.offset(-x, -y, -z), origin.offset(x, y, z))) {
                frontier.add(pos.immutable());
            }
        }
        // Stone can take adjacent iron ore, but a soft center cannot skip an obsidian break.
        float maxHardness = chain ? Float.POSITIVE_INFINITY : 2 * first.getDestroySpeed(level, origin);
        int broken = 1;
        while (!frontier.isEmpty() && broken < 16 && player.getMainHandItem() == tool && ready(tool)) {
            var pos = frontier.removeFirst();
            if (!visited.add(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !player.mayBuild() || !level.mayInteract(player, pos)) continue;
            var state = level.getBlockState(pos);
            if (chain && !state.is(first.getBlock()) || state.hasBlockEntity()) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness <= 0 || hardness > maxHardness || !boosted(player, tool, state)
                    || !state.canHarvestBlock(level, pos, player)) continue;
            if (!player.gameMode.destroyBlock(pos) || level.getBlockState(pos).is(state.getBlock())) continue;
            GearCharge.spend(tool, DIG_COST, level.getGameTime());
            broken++;
            if (chain) for (var side : Direction.values()) frontier.add(pos.relative(side));
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        int resonance = CrownStone.resonance(stack);
        if (resonance > 0) event.getToolTip().add(Component.translatable("pyrion.steel.opening", resonance));
        if (!isTool(stack)) return;
        event.getToolTip().add(GearCharge.readout(stack));
        event.getToolTip().add(stack.is(SWORD.get()) ? Component.translatable("pyrion.tools.wave", WAVE_COST)
                : Component.translatable("pyrion.tools.dig", DIG_COST));
        GearModule.describe(stack, event.getToolTip());
        if (stack.is(PICKAXE.get()) && InlayCore.AMPLIFY.active(stack)) {
            event.getToolTip().add(Component.translatable("pyrion.echo.cost", SpellPage.SEEK_RADIUS, SEEK_COST));
        }
        event.getToolTip().add(Component.translatable("pyrion.armor.refill"));
    }

    private static final class EchoPick extends PickaxeItem {
        EchoPick() { super(TIER, new Properties().attributes(PickaxeItem.createAttributes(TIER, 1, -2.8f))); }

        @Override public InteractionResult useOn(UseOnContext context) {
            var player = context.getPlayer();
            var pick = context.getItemInHand();
            if (player == null || !player.isShiftKeyDown() || player.isSpectator() || !player.mayBuild()
                    || !InlayCore.AMPLIFY.active(pick) || player.getCooldowns().isOnCooldown(this)
                    || !context.getLevel().mayInteract(player, context.getClickedPos())) return InteractionResult.PASS;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (GearCharge.stored(pick) < SEEK_COST) {
                PyrionSounds.depleted(player);
                return InteractionResult.FAIL;
            }
            // Throttle empty searches as well, but only a visible answer costs liquid.
            player.getCooldowns().addCooldown(this, 30);
            if (!SpellPage.seek(level, context, true)) return InteractionResult.FAIL;
            GearCharge.spend(pick, SEEK_COST, level.getGameTime());
            level.playSound(null, context.getClickedPos(), PyrionSounds.UNFOLD.get(), SoundSource.PLAYERS, .55f, .85f);
            return InteractionResult.CONSUME;
        }
    }

    private static final class WaveSword extends SwordItem {
        WaveSword() { super(TIER, new Properties().attributes(SwordItem.createAttributes(TIER, 3, -2.3f))); }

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
                cast(server, player, stack);
                stack.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        private static void cast(ServerLevel level, Player player, ItemStack stack) {
            var start = player.getEyePosition();
            var delta = player.getLookAngle().scale(12);
            var end = level.clip(new ClipContext(start, start.add(delta), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
            var hit = ProjectileUtil.getEntityHitResult(player, start, end, player.getBoundingBox()
                    .expandTowards(delta).inflate(1), entity -> entity instanceof Enemy && entity.isAlive()
                    && entity.isPickable() && !player.isAlliedTo(entity), start.distanceToSqr(end));
            if (hit != null) {
                end = hit.getLocation();
                if (hit.getEntity() instanceof LivingEntity target
                        && target.hurt(level.damageSources().thrown(player, player), InlayCore.AMPLIFY.active(stack) ? 9 : 6)) {
                    InlayCore.strike(stack, player, target);
                }
            }
            var travel = end.subtract(start);
            level.sendParticles(Pyrion.WAVE.get(), start.x, start.y, start.z, 0, travel.x, travel.y, travel.z, 1);
            level.playSound(null, player.blockPosition(), PyrionSounds.GEAR_WAVE.get(), SoundSource.PLAYERS, .7f, 1);
        }
    }
}
