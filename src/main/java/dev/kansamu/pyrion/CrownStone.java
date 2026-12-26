package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

@EventBusSubscriber(modid = Pyrion.ID)
public final class CrownStone extends Block {
    static final BlockPos SITE = new BlockPos(-104, 82, 232);
    static final BlockPos FORGE = new BlockPos(-104, -38, 246);
    static final BlockPos FLOOR_CENTER = FORGE.north(14);
    private static final int FORGE_RADIUS = 26;
    private static final int FORGE_HEIGHT = 14;
    static final AABB FORGE_AREA = new AABB(FLOOR_CENTER).inflate(FORGE_RADIUS, FORGE_HEIGHT, FORGE_RADIUS);
    static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    static final AABB AREA = new AABB(SITE).inflate(28, 12, 28);

    CrownStone() {
        super(Properties.ofFullCopy(Blocks.STONE).strength(-1, 3600000).noLootTable()
                .lightLevel(s -> s.getValue(ACTIVE) ? 15 : 8));
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    static boolean within(int x, int z, int radius) {
        int dx = x - SITE.getX(), dz = z - SITE.getZ();
        return (long)dx * dx + (long)dz * dz <= radius * radius;
    }

    static boolean inside(BlockPos pos) {
        return Math.abs(pos.getY() - SITE.getY()) <= 11 && within(pos.getX(), pos.getZ(), 25);
    }

    static boolean inForge(BlockPos pos) {
        return Math.abs(pos.getY() - FLOOR_CENTER.getY()) <= FORGE_HEIGHT && within(pos.getX(), pos.getZ(), FORGE_RADIUS);
    }

    static boolean guarded(LevelAccessor level, BlockPos pos) {
        if (level instanceof ServerLevel sea && sea.dimension() == GroveTravel.WOODS && LossaTrials.guarded(sea, pos)) return true;
        if (level instanceof ServerLevel forge && forge.dimension() == GroveTravel.WOODS && inForge(pos) && forge.isLoaded(FORGE)) {
            var seal = forge.getBlockState(FORGE);
            return seal.is(Pyrion.FORGE_SEAL.get()) && seal.getValue(ACTIVE);
        }
        if (!(level instanceof ServerLevel world) || world.dimension() != GroveTravel.WOODS || !inside(pos)
                || !world.isLoaded(SITE)) return false;
        return world.getBlockState(SITE).is(Pyrion.CROWN_STONE.get()) && world.getBlockState(SITE).getValue(ACTIVE);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        boolean forge = this == Pyrion.FORGE_SEAL.get();
        if (!pos.equals(forge ? FORGE : SITE) || level.dimension() != GroveTravel.WOODS || player.isShiftKeyDown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel world) {
            if (stack.is(Pyrion.TOTEM.get())) FieldJournal.observe(player, forge ? FieldStudy.GOLEM : FieldStudy.CROWN);
            String result = stack.is(Pyrion.TOTEM.get()) ? start(world, pos, forge) : "hint";
            if (!result.equals("start")) {
                WorkshopReading.note(player, Pyrion.TOTEM.get(), pos, Component.translatable((forge ? "pyrion.golem." : "pyrion.stag.") + result));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    static String challenge(ServerLevel world) { return start(world, SITE, false); }

    private static boolean occupied(ServerLevel world, boolean forge) {
        return forge ? !world.getEntitiesOfClass(ForgeGolem.class, FORGE_AREA).isEmpty()
                : !world.getEntitiesOfClass(CrownStag.class, AREA).isEmpty();
    }

    static String start(ServerLevel world, BlockPos site, boolean forge) {
        var stone = forge ? Pyrion.FORGE_SEAL.get() : Pyrion.CROWN_STONE.get();
        if (!site.equals(forge ? FORGE : SITE) || world.dimension() != GroveTravel.WOODS || !world.getBlockState(site).is(stone)) return "blocked";
        if (world.getDifficulty() == Difficulty.PEACEFUL) return "peaceful";
        if (guarded(world, site) || occupied(world, forge)) return "active";
        if (world.getBlockTicks().hasScheduledTick(site, stone)) return "rest";
        var boss = forge ? WoodlandFauna.GOLEM.get().create(world) : WoodlandFauna.STAG.get().create(world);
        if (boss == null) return "blocked";
        var spawn = forge ? FLOOR_CENTER : SITE.north(7);
        boss.moveTo(spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5, 0, 0);
        if (!world.noCollision(boss) || !world.getBlockState(spawn.below()).isSolidRender(world, spawn.below())) return "blocked";
        boss.finalizeSpawn(world, world.getCurrentDifficultyAt(spawn), MobSpawnType.TRIGGERED, null);
        boss.setPersistenceRequired();
        HuntTrophies.enterChallenge(boss);
        if (boss instanceof ForgeGolem golem) golem.awaken();
        if (!world.addFreshEntity(boss)) return "blocked";
        if (!forge) CrownGlade.clearOvergrowth(world);
        world.setBlockAndUpdate(site, stone.defaultBlockState().setValue(ACTIVE, true));
        world.scheduleTick(site, stone, 40);
        return "start";
    }

    static void releaseForge(ServerLevel world) {
        if (guarded(world, FORGE)) world.setBlockAndUpdate(FORGE, Pyrion.FORGE_SEAL.get().defaultBlockState());
    }

    static void finish(ServerLevel world) {
        if (guarded(world, SITE)) world.setBlockAndUpdate(SITE, Pyrion.CROWN_STONE.get().defaultBlockState());
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean forge = this == Pyrion.FORGE_SEAL.get();
        if (!pos.equals(forge ? FORGE : SITE) || !state.getValue(ACTIVE)) return;
        var center = forge ? FLOOR_CENTER : SITE;
        int radius = forge ? FORGE_RADIUS : 25;
        boolean loaded = level.isPositionEntityTicking(center.offset(-radius, 0, -radius))
                && level.isPositionEntityTicking(center.offset(radius, 0, radius))
                && level.isPositionEntityTicking(center.offset(-radius, 0, radius))
                && level.isPositionEntityTicking(center.offset(radius, 0, -radius));
        if (loaded && !occupied(level, forge)) {
            if (forge) releaseForge(level);
            else finish(level);
        } else level.scheduleTick(pos, this, 40);
    }

    // Only a direct melee follow-up can resonate. No scaling of incoming boss damage by gear.
    static int resonance(net.minecraft.world.item.ItemStack piece) {
        if (piece.is(SteelGear.SWORD.get()) || piece.is(DrivenTools.SWORD.get())) return 35;
        if (piece.is(HuntingGear.DRIVEN_SPEAR.get())) return 30;
        if (piece.is(HuntingGear.SPEAR.get())) return 20;
        return piece.getItem() instanceof net.minecraft.world.item.ArmorItem armor && SteelGear.isSteelArmor(armor) ? 5 : 0;
    }

    static boolean opening(net.minecraft.world.entity.LivingEntity boss) {
        return switch (boss) {
            case CrownStag stag -> stag.move() == StagMove.STAGGER;
            case ForgeGolem golem -> golem.move().exposed();
            case LossaGuardian guardian -> guardian.counterOpen() || guardian.move() == LossaGuardian.Move.BROKEN
                    || guardian.behavior instanceof LossaEel eel && eel.interrupted();
            default -> false;
        };
    }

    @SubscribeEvent public static void healthGate(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (event.getSource().getDirectEntity() instanceof Player player
                && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                && opening(event.getEntity())) {
            int bonus = resonance(player.getMainHandItem());
            for (var item : player.getArmorSlots()) bonus += resonance(item);
            if (bonus > 0) event.setNewDamage(event.getNewDamage() * (1 + bonus * .01f));
        }
        float limit = switch (event.getEntity()) {
            case CrownStag stag -> stag.damageLimit();
            case ForgeGolem golem -> golem.damageLimit();
            case LossaGuardian guardian -> guardian.damageLimit();
            default -> Float.MAX_VALUE;
        };
        if (event.getNewDamage() > limit) event.setNewDamage(limit);
    }

    @SubscribeEvent public static void breaking(BlockEvent.BreakEvent event) {
        if (guarded(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent public static void placing(BlockEvent.EntityPlaceEvent event) {
        if (guarded(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent public static void bucket(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof BucketItem && (guarded(event.getLevel(), event.getPos())
                || event.getFace() != null && guarded(event.getLevel(), event.getPos().relative(event.getFace())))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension() == GroveTravel.WOODS) {
            event.getAffectedBlocks().removeIf(pos -> guarded(event.getLevel(), pos));
        }
    }
}
