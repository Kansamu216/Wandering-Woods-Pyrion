package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

/** Run in a separate batch since the route surveys also use these five fixed arenas. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class DynamicFightSurvey {
    private static final String BATCH = "pyrion_dynamic_fights";
    private static final int TIMEOUT = 9700; // Eight minutes of combat plus spawn and cleanup.
    private static final int CHASE_TICKS = 2400;
    private static final boolean MISS_GUARD = "1".equals(System.getenv("PYRION_FIGHT_MISS_GUARD"));
    private static final boolean MISS_EEL = "1".equals(System.getenv("PYRION_FIGHT_MISS_EEL"));
    // Legacy armor comparisons keep the land fights and both weapons unchanged.
    private static final boolean FULL = "1".equals(System.getenv("PYRION_FIGHT_FULL"));
    private static final boolean REINFORCED = "1".equals(System.getenv("PYRION_FIGHT_REINFORCED"));
    private static final boolean DRIVEN = "1".equals(System.getenv("PYRION_FIGHT_DRIVEN"));

    // Delay follows the visible cue. Chase is an optional negative control, never a passing clear.
    private static final int LAG = Integer.parseInt(System.getenv().getOrDefault("PYRION_EVADE_DELAY", "0"));
    private static final boolean ENCHANTED = "1".equals(System.getenv("PYRION_FIGHT_ENCHANTED"));
    private static final boolean HABIT = "1".equals(System.getenv("PYRION_FIGHT_HABIT"));
    private static final boolean RIGID = HABIT && "1".equals(System.getenv("PYRION_FIGHT_RIGID"));
    private static final boolean BRACE = "1".equals(System.getenv("PYRION_FIGHT_BRACE"));
    private static final int BRACE_PERIOD = 32;
    private static final int HABIT_PERIOD = 16;
    private static final boolean CHASE = "1".equals(System.getenv("PYRION_FIGHT_CHASE"));

    @GameTest(template = "root_walk_test", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void stag(GameTestHelper test) { new Fight(test, CrownStone.SITE).prepare(); }

    @GameTest(template = "root_walk_test", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void forge(GameTestHelper test) { new Fight(test, CrownStone.FORGE).prepare(); }

    @GameTest(template = "root_walk_test", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void duet(GameTestHelper test) { new Fight(test, LossaTrials.MARLIN.cache).prepare(); }

    @GameTest(template = "root_walk_test", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void guard(GameTestHelper test) { new Fight(test, LossaTrials.GUARD.cache).prepare(); }

    @GameTest(template = "root_walk_test", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void eel(GameTestHelper test) { new Fight(test, LossaTrials.EEL.cache).prepare(); }

    // The level ticks ServerPlayer. Supply the missing connection tick for hunger, movement,
    // cooldowns and item use. FakePlayer skips tick() and rejects incoming damage.
    private static final class Fighter extends ServerPlayer {
        final Fight encounter;
        int wounds, shockHits, reboundHits;
        float bossLoss;
        float taken, blockingLoss, floodLoss, missedShockLoss, missedReboundLoss;
        int blockingWounds;
        boolean trackingMiss;
        float lowest = 20;
        // Attribute actual HP loss to the input in effect when damage landed.
        boolean repeating;
        int habitWounds;
        float habitTaken;

        Fighter(ServerLevel level, CommonListenerCookie cookie, Fight fight) {
            super(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            encounter = fight;
            connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    this, cookie) {
                @Override public void send(Packet<?> packet, PacketSendListener listener) {}
            };
            setGameMode(GameType.SURVIVAL);
            boolean diving = fight.site != null && !fight.enchanted;
            if (fight.driven) {
                var helmet = GearModule.with(new ItemStack(SteelGear.DRIVEN_HELMET.get()), new ItemStack(InlayCore.TIDE.get()));
                setItemSlot(EquipmentSlot.HEAD, helmet);
                setItemSlot(EquipmentSlot.CHEST, new ItemStack(SteelGear.DRIVEN_CHEST.get()));
                setItemSlot(EquipmentSlot.LEGS, new ItemStack(SteelGear.DRIVEN_LEGS.get()));
                setItemSlot(EquipmentSlot.FEET, new ItemStack(SteelGear.DRIVEN_BOOTS.get()));
                if (FULL) {
                    setItemInHand(MAIN_HAND, new ItemStack(DrivenTools.SWORD.get()));
                    setItemInHand(OFF_HAND, new ItemStack(PyrionShield.DRIVEN.get()));
                }
                int capacity = REINFORCED ? 1500 : 1000;
                var fuel = new FluidTank((FULL ? 6 : 4) * capacity);
                fuel.setFluid(new FluidStack(Pyrion.SOURCE.get(), fuel.getCapacity()));
                for (var slot : EquipmentSlot.values()) {
                    if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR
                            && !(FULL && (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND))) continue;
                    if (REINFORCED) setItemSlot(slot, GearCharge.reinforce(getItemBySlot(slot)));
                    var piece = getItemBySlot(slot);
                    GearCharge.refill(piece, fuel);
                    fight.test.assertTrue(GearCharge.reinforced(piece) == REINFORCED
                            && GearCharge.capacity(piece) == capacity && GearCharge.stored(piece) == capacity,
                            "Invalid initial charge or reinforcement " + fight.name + " " + slot + " " + piece);
                    if (GearCharge.reinforced(piece)) fight.reinforcedPieces++;
                }
                fight.test.assertTrue(fuel.getFluidAmount() == 0 && InlayCore.TIDE.active(getItemBySlot(EquipmentSlot.HEAD)),
                        "Incomplete fill or missing Tide core " + fight.name);
                fight.initialFuel = capacity;
            } else {
                setItemSlot(EquipmentSlot.HEAD, new ItemStack(diving ? SteelGear.HELMET.get() : Items.DIAMOND_HELMET));
                setItemSlot(EquipmentSlot.CHEST, new ItemStack(diving ? SteelGear.CHEST.get() : Items.DIAMOND_CHESTPLATE));
                setItemSlot(EquipmentSlot.LEGS, new ItemStack(diving ? SteelGear.LEGS.get() : Items.DIAMOND_LEGGINGS));
                setItemSlot(EquipmentSlot.FEET, new ItemStack(diving ? SteelGear.BOOTS.get() : Items.DIAMOND_BOOTS));
            }
            if (!FULL) {
                if (!fight.chase) setItemInHand(OFF_HAND, new ItemStack(PyrionShield.STEEL.get()));
                getInventory().setItem(0, new ItemStack(diving ? SteelGear.SWORD.get() : Items.DIAMOND_SWORD));
            }
            if (fight.enchanted) {
                var enchant = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                for (var piece : getArmorSlots()) {
                    piece.enchant(enchant.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
                    piece.enchant(enchant.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 3);
                }
                getInventory().getItem(0).enchant(enchant.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            }
            getInventory().setItem(1, new ItemStack(Items.COOKED_BEEF, 8));
            getInventory().setItem(2, new ItemStack(Pyrion.TOTEM.get()));
        }

        @Override public void tick() {
            super.tick();
            doTick();
        }

        @Override public Vec3 getKnownMovement() { return getDeltaMovement(); }

        @Override public boolean hurt(DamageSource source, float amount) {
            boolean blocking = isBlocking() && getUsedItemHand() == OFF_HAND;
            var strike = action(source.getEntity());
            boolean fromBoss = source.getEntity() != null && source.getEntity() == encounter.boss;
            float before = getHealth();
            boolean landed = super.hurt(source, amount);
            float loss = before - getHealth();
            if (loss > 0) {
                wounds++;
                if (fromBoss) bossLoss += loss;
                if (fromBoss && strike == Move.FLOOD) floodLoss += loss;
                if (blocking) {
                    blockingWounds++;
                    blockingLoss += loss;
                }
                if (strike == Move.SHOCK) {
                    shockHits++;
                    if (trackingMiss && fromBoss) missedShockLoss += loss;
                }
                if (strike == Move.REBOUND) {
                    reboundHits++;
                    if (trackingMiss && fromBoss) missedReboundLoss += loss;
                }
                taken += loss;
                if (repeating) {
                    habitWounds++;
                    habitTaken += loss;
                }
                lowest = Math.min(lowest, getHealth());
                System.out.println("DYNAMIC hurt " + getScoreboardName() + " playerTick=" + tickCount
                        + " source=" + source.getMsgId() + " move=" + strikeName(source.getEntity())
                        + " loss=" + loss + " hp=" + getHealth() + (encounter.brace ? " blocking=" + blocking + " fromBoss=" + fromBoss : "")
                        + (trackingMiss ? " missedCycle=true" : "") + (encounter.habit ? " repeating=" + repeating : ""));
            }
            return landed;
        }

        void use(InteractionHand hand) {
            var stack = getItemInHand(hand);
            var result = stack.use(level(), this, hand);
            if (result.getObject() != stack) setItemInHand(hand, result.getObject());
        }

        void steer(Vec3 point, boolean circle) {
            steer(point, circle, isInWater() ? 1.6 : 2.45);
        }

        void steer(Vec3 point, boolean circle, double stop) {
            Vec3 delta = point.subtract(getBoundingBox().getCenter());
            lookAt(Anchor.EYES, point);
            boolean swim = isInWater();
            double distance = swim ? delta.length() : delta.horizontalDistance();
            float pace = isUsingItem() ? .2f : 1;
            boolean advance = distance > stop;
            setSprinting(advance && !isUsingItem() && getFoodData().getFoodLevel() > 6);
            zza = advance ? pace : 0;
            xxa = circle && distance < 3.6 ? pace : 0;
            setJumping(swim ? delta.y > .5 : horizontalCollision && advance);
        }
    }

    private static String strikeName(Entity entity) {
        if (entity instanceof LossaGuardian guardian && LossaDance.paired(guardian.move())) {
            var cue = LossaDance.beat(guardian.move(), guardian.elapsed(0));
            if (cue == LossaDance.TURN) return "TURN";
            if (cue == LossaDance.TURN_AGAIN) return "TURN_AGAIN";
            if (cue == LossaDance.CUT) return "CUT";
            if (cue == LossaDance.SWELL) return "SWELL";
            if (cue == LossaDance.RETURN) return "RETURN";
        }
        return String.valueOf(action(entity));
    }

    private static Enum<?> action(Entity entity) {
        return switch (entity) {
            case CrownStag stag -> stag.move();
            case ForgeGolem golem -> golem.move();
            case LossaGuardian guardian -> guardian.move();
            case null, default -> null;
        };
    }

    enum Strategy { NORMAL, CIRCLE, BRACE, MISS, CHASE }

    static void control(GameTestHelper test, LossaTrials site, Strategy strategy) {
        new Fight(test, site.cache, strategy).prepare();
    }

    private static final class Fight {
        final boolean habit, rigid;
        final Strategy strategy;
        private LossaSeals originalRoute;
        final GameTestHelper test;
        final ServerLevel level;
        final BlockPos seal;
        final LossaTrials site;
        final String name;
        final boolean missEel, missGuard, chase, driven, enchanted, brace;
        final Set<Enum<?>> moves = new LinkedHashSet<>();
        final Set<UUID> existingItems = new LinkedHashSet<>();
        final AABB area;
        final ChunkPos center;
        Fighter player;
        LivingEntity boss;
        LossaGuardian partner;
        BlockState original;
        Vec3 lastPosition;
        int ticks, swings, misses, hits, counters, doses, minAir = 300;
        int initialFuel, reinforcedPieces, armor, helmetFuel, swordFuel, shieldFuel, breathingTicks;
        double toughness, attackDamage;
        int ruptureTicks, followUps, valves, breachedCores, partnerSwings;
        int shocks, rebounds, floods, evasions, cleanSwims, initialWounds;
        int charges, skippedCharge = -1;
        int shieldTicks, blockingTicks, closeBlockingTicks, blockingRun, longestBlock, braceSwings;
        int habitTicks, habitSwings, habitHits, habitStrafes;
        int lastHabitSwing = -1, consecutiveBeats;
        int tideCalls, skippedCore = -1, coreBreaks;
        float coreDamage;
        boolean skippedFlood;
        boolean skippedShock, skippedRebound;
        Vec3 swimStart;
        Enum<?> lastMove;
        double travel;

        Fight(GameTestHelper test, BlockPos seal) {
            this(test, seal, Strategy.NORMAL);
        }

        Fight(GameTestHelper test, BlockPos seal, Strategy strategy) {
            this.strategy = strategy;
            habit = HABIT || strategy == Strategy.CIRCLE;
            rigid = RIGID || strategy == Strategy.CIRCLE;
            NaturalWorld.enable(test);
            this.test = test;
            level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
            this.seal = seal;
            site = LossaTrials.at(seal);
            brace = (BRACE || strategy == Strategy.BRACE) && (seal.equals(CrownStone.SITE) || site == LossaTrials.GUARD);
            missEel = (MISS_EEL || strategy == Strategy.MISS) && site == LossaTrials.EEL;
            missGuard = (MISS_GUARD || strategy == Strategy.MISS) && site == LossaTrials.GUARD;
            boolean control = missEel || missGuard;
            chase = (CHASE || strategy == Strategy.CHASE) && !control;
            enchanted = ENCHANTED && !control;
            driven = FULL || (site != null && DRIVEN && !control && !enchanted);
            center = new ChunkPos(site != null ? site.center : CrownStone.SITE);
            name = site != null ? site.name() : seal.equals(CrownStone.SITE) ? "STAG" : "FORGE";
            area = site != null ? new AABB(site.center).inflate(32)
                    : seal.equals(CrownStone.SITE) ? CrownStone.AREA : CrownStone.FORGE_AREA;
        }

        void prepare() {
            level.getChunkSource().addRegionTicket(TicketType.FORCED, center, 4, new ChunkPos(seal));
            original = level.getBlockState(seal);
            // Dynamic trials share a dimension with the first-clear survey. Restore
            // the route alongside the cache so batch ordering cannot unlock the finale.
            if (site != null) {
                var registry = level.registryAccess();
                var snapshot = LossaSeals.visit(level).save(new net.minecraft.nbt.CompoundTag(), registry);
                originalRoute = LossaSeals.load(snapshot, registry);
            }
            var profile = new GameProfile(UUID.randomUUID(), "Trial" + name);
            player = new Fighter(level, CommonListenerCookie.createInitial(profile, false), this);
            player.setPos(site == null ? seal.north(2).getBottomCenter() : seal.above().getCenter());
            if (seal.equals(CrownStone.SITE)) player.getInventory().setItem(4, new ItemStack(Pyrion.RESONANT_FRUIT.get()));
            if (site != null && !driven) player.getInventory().setItem(3, new ItemStack(Infusion.TIDE.vial.get(), 12));
            level.addNewPlayer(player);
            // Let the normal 60-tick spawn protection and any previous seal cooldown expire.
            test.runAfterDelay(70, this::step);
        }

        void summon() {
            test.assertTrue(!CrownStone.guarded(level, seal) && original == level.getBlockState(seal),
                    "Arena already active or changed " + name);
            armor = player.getArmorValue();
            toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            attackDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (FULL) {
                test.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(SteelGear.DRIVEN_HELMET.get())
                        && player.getItemBySlot(EquipmentSlot.CHEST).is(SteelGear.DRIVEN_CHEST.get())
                        && player.getItemBySlot(EquipmentSlot.LEGS).is(SteelGear.DRIVEN_LEGS.get())
                        && player.getItemBySlot(EquipmentSlot.FEET).is(SteelGear.DRIVEN_BOOTS.get())
                        && player.getMainHandItem().is(DrivenTools.SWORD.get())
                        && player.getOffhandItem().is(PyrionShield.DRIVEN.get())
                        && reinforcedPieces == (REINFORCED ? 6 : 0) && toughness == (REINFORCED ? 16 : 12)
                        && attackDamage == (REINFORCED ? 8.5 : 7.5) && player.getInventory().getItem(3).isEmpty(),
                        "Invalid full loadout " + name + " armor=" + armor + " toughness=" + toughness + " attack=" + attackDamage);
            }
            if (driven) {
                for (var piece : player.getArmorSlots()) {
                    test.assertTrue(GearCharge.stored(piece) > 0, "Uncharged " + piece);
                }
            }
            test.assertTrue(player.tickCount >= 60 && !player.isCreative() && !player.isSpectator()
                    && !player.getAbilities().invulnerable && armor == (driven && REINFORCED ? 22 : site != null && !driven && !enchanted ? 18 : 20),
                    "Invalid survival setup " + name + " armor=" + armor);
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(item -> existingItems.add(item.getUUID()));
            player.getInventory().selected = 2;
            var hit = new BlockHitResult(seal.getCenter(), Direction.UP, seal, false);
            // Isolate mechanics from campaign order. LossaTrialSurvey covers the locked totem and both unlocks.
            if (site == LossaTrials.MARLIN) test.assertTrue(site.start(level), "Cannot start isolated duet");
            else original.useItemOn(player.getMainHandItem(), level, player, MAIN_HAND, hit);
            player.getInventory().selected = 0;
            if (site != null) {
                boss = (LossaGuardian)level.getEntity(site.guardianId(0));
                if (site.duo()) partner = (LossaGuardian)level.getEntity(site.guardianId(1));
            } else if (seal.equals(CrownStone.SITE)) {
                boss = level.getEntitiesOfClass(CrownStag.class, area).getFirst();
            } else {
                boss = level.getEntitiesOfClass(ForgeGolem.class, area).getFirst();
            }
            test.assertTrue(boss != null && boss.getHealth() == boss.getMaxHealth()
                    && CrownStone.guarded(level, seal) && (site != LossaTrials.MARLIN || partner != null),
                    "Failed to start " + name + " seal=" + level.getBlockState(seal) + " boss=" + boss
                            + " guarded=" + CrownStone.guarded(level, seal) + " at=" + player.position());
            lastPosition = player.position();
            // Keep random forge combos repeatable while the encounter chooses and resolves each move.
            if (boss instanceof ForgeGolem) boss.getRandom().setSeed(20261222L);
        }

        void step() {
            boolean finished = true;
            try {
                if (boss == null) summon();
                record();
                if (brace && (!player.isAlive() || boss.isDeadOrDying() || ticks >= TIMEOUT - 100)) {
                    String result = boss.isDeadOrDying() ? "kill" : !player.isAlive() ? "death" : "timeout";
                    System.out.println("DYNAMIC brace " + summary() + " result=" + result
                            + " period=" + BRACE_PERIOD + " braceSwings=" + braceSwings
                            + " shieldTicks=" + shieldTicks + " blockingTicks=" + blockingTicks
                            + " closeBlockingTicks=" + closeBlockingTicks + " longestBlock=" + longestBlock
                            + " bossLoss=" + player.bossLoss + " blockingWounds=" + player.blockingWounds + " blockingLoss=" + player.blockingLoss);
                    test.assertTrue(evasions == 0 && closeBlockingTicks > 0 && longestBlock >= 10 && braceSwings > 0
                            && (boss.isDeadOrDying() || !boss.isRemoved()), "Incomplete shield trial " + summary());
                    if (boss.isDeadOrDying()) test.assertTrue(site == null ? counters > 0 : coreBreaks > 0,
                            "Brace bypassed counter " + summary());
                    test.succeed();
                    return;
                }
                if (habit && (!player.isAlive() || boss.isDeadOrDying() || ticks >= TIMEOUT - 100)) {
                    boolean killed = boss.isDeadOrDying() && (partner == null || partner.isDeadOrDying());
                    String result = killed ? "kill" : !player.isAlive() ? "death" : "timeout";
                    System.out.println("DYNAMIC habit " + summary() + " result=" + result
                            + " killed=" + killed + " died=" + !player.isAlive()
                            + " targetId=" + player.getId() + " bossId=" + boss.getId()
                            + (partner == null ? "" : " partnerId=" + partner.getId())
                            + " consecutiveBeats=" + consecutiveBeats
                            + " period=" + HABIT_PERIOD + " habitTicks=" + habitTicks + " strafeTicks=" + habitStrafes
                            + " habitSwings=" + habitSwings + " habitHits=" + habitHits
                            + " habitWounds=" + player.habitWounds + " habitTaken=" + player.habitTaken
                            + " rigid=" + rigid + " pressure=" + Boolean.getBoolean("pyrion.pressure"));
                    test.assertTrue(habitTicks > 0 && (killed || !boss.isRemoved() && !boss.isDeadOrDying()),
                            "Incomplete habit encounter " + summary());
                    test.succeed();
                    return;
                }
                if ((missEel || missGuard) && (!player.isAlive() || boss.isDeadOrDying() || ticks >= TIMEOUT - 100)) {
                    String result = boss.isDeadOrDying() ? "kill" : !player.isAlive() ? "death" : "timeout";
                    if (missGuard) {
                        System.out.println("DYNAMIC miss-guard " + summary() + " result=" + result);
                        test.assertTrue(skippedCore > 0 && skippedFlood && floods > 0,
                                "Expected the deliberately missed core to trigger FLOOD " + summary());
                        if (boss.isDeadOrDying()) verify();
                        else test.assertTrue(!player.isAlive(), "Guard did not finish " + summary());
                    } else {
                        System.out.println("DYNAMIC miss-eel " + summary() + " result=" + result);
                        // A lethal discharge can end the encounter before the rebound starts.
                        test.assertTrue(skippedCharge > 0 && skippedShock && (skippedRebound
                                || !player.isAlive() && player.missedShockLoss > 0 && move() == Move.SHOCK),
                                "Incomplete missed charge " + summary());
                    }
                    test.succeed();
                    return;
                }
                if (chase && (!player.isAlive() || boss.isDeadOrDying() || ticks >= CHASE_TICKS)) {
                    String result = boss.isDeadOrDying() ? "kill" : !player.isAlive() ? "death" : "timeout";
                    System.out.println("DYNAMIC control " + summary() + " result=" + result);
                    test.assertTrue(!boss.isDeadOrDying() && !boss.isRemoved() && (partner == null || !partner.isDeadOrDying()),
                            "Chase must leave the encounter alive " + summary());
                    test.assertTrue(hits > 0 && ticks > 40 && partnerSwings == 0 && valves == 0, summary());
                    test.succeed();
                    return;
                }
                test.assertTrue(player.isAlive() && ticks < TIMEOUT - 100 && !boss.isRemoved(), summary());
                if (boss.isDeadOrDying()) {
                    verify();
                    System.out.println("DYNAMIC win " + summary());
                    test.succeed();
                    return;
                }
                act();
                ticks++;
                test.runAfterDelay(1, this::step);
                finished = false;
            } finally {
                if (finished) cleanup();
            }
        }

        Enum<?> move() {
            return action(boss);
        }

        void record() {
            moves.add(move());
            if (move() == Move.RUPTURE) ruptureTicks++;
            travel += player.position().distanceTo(lastPosition);
            lastPosition = player.position();
            minAir = Math.min(minAir, player.getAirSupply());
            if (brace) {
                // Opening parry frames count as using the shield, not sustained vanilla blocking.
                boolean raised = player.isUsingItem() && player.getUsedItemHand() == OFF_HAND
                        && player.getUseItem().getItem() instanceof PyrionShield;
                if (raised) shieldTicks++;
                if (raised && player.isBlocking()) {
                    blockingTicks++;
                    longestBlock = Math.max(longestBlock, ++blockingRun);
                    if (player.distanceToSqr(boss) <= 16) closeBlockingTicks++;
                } else blockingRun = 0;
            }
            // Death drops inventory before the result is logged. Keep the last living sample.
            if (FULL && player.isAlive()) {
                helmetFuel = GearCharge.stored(player.getItemBySlot(EquipmentSlot.HEAD));
                swordFuel = GearCharge.stored(player.getInventory().getItem(0));
                shieldFuel = GearCharge.stored(player.getOffhandItem());
                if (player.isUnderWater() && player.hasEffect(MobEffects.WATER_BREATHING)) breathingTicks++;
            }
            if (lastMove != move()) {
                if (lastMove == WardenMove.INFUSE && move() == WardenMove.VALVE_BREAK) {
                    valves++;
                    counters++;
                    System.out.println("DYNAMIC counter " + name + " t=" + ticks + " INFUSE->VALVE_BREAK");
                }
                if (lastMove==StagMove.RENEW && move()==StagMove.STAGGER) counters++;
                if (move() == Move.CHARGE) {
                    charges++;
                    player.trackingMiss = false;
                }
                if (move() == Move.SHOCK) {
                    shocks++;
                    if (charges == skippedCharge && lastMove == Move.CHARGE) skippedShock = true;
                }
                if (move() == Move.REBOUND) {
                    rebounds++;
                    if (charges == skippedCharge && lastMove == Move.SHOCK) skippedRebound = true;
                }
                if (move() == Move.TIDECALL) tideCalls++;
                if (move() == Move.FLOOD) {
                    floods++;
                    if (lastMove == Move.TIDECALL && tideCalls == skippedCore) skippedFlood = true;
                }
                lastMove = move();
            }
            if (ticks % 400 == 0) System.out.println("DYNAMIC progress " + summary() + " pos=" + player.position()
                    + " target=" + boss.position());
        }

        Entity target() {
            // Keep slot 0 even when the two dancers cross. Never chase a mark or a weak part.
            if (chase) return boss;
            if (partner != null) {
                var first = (LossaGuardian)boss;
                if (first.marked() >= 0) return first.marked() == 0 ? partner : first;
                return player.distanceToSqr(partner) < player.distanceToSqr(first) ? partner : first;
            }
            if (site == LossaTrials.EEL) {
                var eel = (LossaEel)((LossaGuardian)boss).behavior;
                // Swim to a lit node during the tell, even if the snout is closer.
                boolean charging = move() == Move.CHARGE;
                Entity closest = charging ? null : boss;
                for (int i = 0; i < eel.links.length; i++) {
                    if (!(charging ? eel.activeNode(i) : LossaEel.node(i))) continue;
                    var link = eel.links[i];
                    if (closest == null || player.distanceToSqr(link) < player.distanceToSqr(closest)) closest = link;
                }
                return closest == null ? boss : closest;
            }
            return boss;
        }

        // Swim out of the plane after the tell locks, then turn back for melee.
        // Keep normal swim acceleration, drag, collisions and knockback during the escape.
        Vec3 escape() {
            if (brace || chase || rigid || !(boss instanceof LossaGuardian guardian)) return null;
            int age = (int)guardian.elapsed(0);
            if (partner != null) {
                var cue = LossaDance.beat(guardian.move(), age);
                var here = player.getBoundingBox().getCenter();
                if (cue != null) {
                    if (age < cue.warning() + 3 + LAG) return null;
                    var normal = guardian.bladePoint(1);
                    var origin = guardian.bladePoint(0);
                    if (normal.lengthSqr() < .5) return null;
                    double gap = here.subtract(origin).dot(normal);
                    double side = Math.abs(gap) > .45 ? Math.signum(gap) : origin.y > site.center.getY() ? -1 : 1;
                    return here.add(normal.scale(side * Math.max(0, 3.9 - Math.abs(gap))));
                }
                for (var dancer : new LossaGuardian[]{guardian, partner}) {
                    int elapsed = (int)dancer.elapsed(0);
                    if (dancer.move() != Move.TAIL_SWEEP || elapsed < LossaDuet.WIND + LAG || elapsed >= LossaDuet.END) continue;
                    var from = dancer.getBoundingBox().getCenter();
                    if (here.distanceToSqr(from) < 49) {
                        double sign = here.y >= from.y ? 1 : -1;
                        return new Vec3(here.x, from.y + sign * 4.4, here.z);
                    }
                }
                return null;
            }
            if (site == LossaTrials.GUARD && (guardian.move() == Move.SHELL && age >= 23 + LAG
                    || guardian.move() == Move.WAVE && age >= LAG && age < (guardian.doubleWave() ? 26 : 8))) {
                return guardian.getBoundingBox().getCenter().add(0, -4.2, 0);
            }
            if (!habit && site == LossaTrials.EEL && guardian.move() == Move.FAN
                    && age >= 5 + LAG && age < LossaEel.FAN.end()) {
                var here = player.getBoundingBox().getCenter();
                var head = guardian.getBoundingBox().getCenter();
                var distance = here.subtract(head).horizontalDistance();
                if (distance > LossaEel.FAN_REACH + 1) return null;
                double level = head.y + guardian.bladePoint(0).y * distance;
                boolean up = level - 4 < site.bottom + 2 || level + 4 < site.top - 1 && here.y >= level;
                return here.add(0, up ? Math.max(0, level + 4 - here.y) : Math.min(0, level - 4 - here.y), 0);
            }
            if (site == LossaTrials.EEL && guardian.move() == Move.AIM && age >= LossaEel.LOCK + LAG) {
                var across = LossaDuet.across(guardian.position().subtract(player.position()));
                return player.position().add(across.scale(4));
            }
            return null;
        }

        // Approach the socket with movement input. A straight line can be blocked by the golem.
        void approachValve(ForgeGolem golem) {
            player.stopUsingItem();
            player.getInventory().selected = 0;
            var feet = player.position();
            var socket = golem.valve().getBottomCenter();
            var path = socket.subtract(feet).multiply(1,0,1);
            var forward = path.normalize();
            var obstacle = golem.position().subtract(feet).multiply(1,0,1);
            double along = obstacle.dot(forward);
            var side = new Vec3(-forward.z,0,forward.x);
            double lateral = obstacle.dot(side);
            double clearance = (golem.getBbWidth()+player.getBbWidth())*.71 + .15;
            if (along > 0 && along < path.length() && Math.abs(lateral) < clearance) {
                socket = golem.position().subtract(side.scale(Math.copySign(clearance,lateral)));
            }
            player.steer(socket, false, .65);
        }

        // Preserve the normal counter targets and their follow-up windows.
        boolean routineMelee() {
            var action = move();
            return action != StagMove.RENEW && action != StagMove.STAGGER && action != StagMove.EVOLVE
                    && action != WardenMove.INFUSE && action != WardenMove.VALVE_BREAK && action != WardenMove.EXPOSED
                    && action != Move.TIDECALL && action != Move.RUPTURE && action != Move.BROKEN
                    && action != Move.CHARGE && action != Move.RECOVER && action != Move.REFLOW;
        }

        void act() {
            player.repeating = false;
            var escape = escape();
            if (escape != null) {
                if (swimStart == null) {
                    swimStart = player.position();
                    initialWounds = player.wounds;
                    evasions++;
                }
                if (player.isUsingItem() && player.getUsedItemHand() == OFF_HAND) player.stopUsingItem();
                player.steer(escape, false);
                return;
            }
            if (swimStart != null) {
                double distance = player.position().distanceTo(swimStart);
                if (distance > 1 && initialWounds == player.wounds) cleanSwims++;
                System.out.println("DYNAMIC evade " + name + " t=" + ticks + " moved=" + distance
                        + " wounds=" + (player.wounds - initialWounds));
                swimStart = null;
            }
            // A visible wind-up is enough time to turn and brace. Use the same shield, item
            // cooldown, aim and swimming physics as the other fights, including short volleys.
            if (!chase && partner != null && player.getInventory().selected == 0
                    && (!player.isUsingItem() || player.getUsedItemHand() == OFF_HAND)) {
                for (var caster : new LossaGuardian[]{(LossaGuardian)boss, partner}) {
                    int elapsed = (int)caster.elapsed(0);
                    for (int i = 0; i < caster.move().blades(); i++) {
                        int flight = elapsed - LossaDuet.fire(i);
                        if (flight < -LossaDuet.WARNING + 2 + LAG || flight > 13) continue;
                        var from = flight <= 0 ? caster.getBoundingBox().getCenter() : caster.bladePoint(i * 2);
                        int travelTicks = (int)Math.ceil(player.position().distanceTo(from) / LossaDuet.SPEED);
                        if (flight > travelTicks + 1) continue;
                        player.steer(from, false);
                        if (!player.isUsingItem()) player.use(OFF_HAND);
                        return;
                    }
                }
            }
            if (!chase && boss instanceof ForgeGolem golem && golem.move()==WardenMove.INFUSE
                    && golem.hasValve() && golem.elapsed(0)>=LAG && golem.elapsed(0)<WardenMove.IGNITION) {
                approachValve(golem);
                return;
            }
            var target = target();
            Vec3 goal = target.getBoundingBox().getCenter();
            boolean tidePhase = move() == Move.TIDECALL || move() == Move.RUPTURE;
            boolean attack = chase || move() != Move.CHARGE || target != boss;
            if (tidePhase) {
                var guardian = (LossaGuardian)boss;
                var tide = ((LossaGuardCombat)guardian.behavior).tide;
                var offset = player.getBoundingBox().getCenter().subtract(goal);
                double downstream = offset.dot(tide.flow());
                // The second inlet pitches downward. Track its moving wake in all three axes.
                goal = goal.add(tide.flow().scale(chase ? -2.3 : 2.3));
                if (chase) {
                    attack = downstream <= 0;
                } else {
                    target = tide.parts[0];
                    attack = target.isPickable() && guardian.elapsed(0) >= LossaTide.OPEN + LAG
                            && downstream >= .65 && tide.sheltered(offset);
                }
                if (player.isUsingItem() && player.getUsedItemHand() == OFF_HAND) player.stopUsingItem();
                player.steer(goal, false, .85);
            } else if (brace) {
                // Face the boss, close only the gap. Let collisions and knockback move us normally.
                if (player.distanceToSqr(target) > 16 && player.isUsingItem() && player.getUsedItemHand() == OFF_HAND)
                    player.stopUsingItem();
                player.steer(goal, false, player.isInWater() ? 1.8 : 2.1);
            } else {
                if (player.isUsingItem() && player.getUsedItemHand() == OFF_HAND && !player.canInteractWithEntity(target, 0)) {
                    player.stopUsingItem();
                }
                player.steer(goal, !chase && site == null && move() != WardenMove.INFUSE);
            }
            if (player.isUsingItem() && player.getUsedItemHand() == MAIN_HAND) return;
            if (player.getInventory().selected != 0) {
                player.getInventory().selected = 0;
                return;
            }
            if (!chase && move()==StagMove.RENEW && boss instanceof CrownStag stag) {
                player.stopUsingItem();
                if (stag.elapsed(0)>=25+LAG && player.getInventory().getItem(4).is(Pyrion.RESONANT_FRUIT.get())) {
                    player.lookAt(Anchor.EYES,stag.getBoundingBox().getCenter());
                    player.getInventory().selected=4;
                    player.use(MAIN_HAND);
                }
                return;
            }
            if (site != null && !driven && !player.hasEffect(MobEffects.WATER_BREATHING)) {
                player.stopUsingItem();
                player.getInventory().selected = 3;
                player.use(MAIN_HAND);
                test.assertTrue(player.hasEffect(MobEffects.WATER_BREATHING), "Out of tide vials " + summary());
                doses++;
                return;
            }
            if (player.getFoodData().needsFood() && player.getHealth() < 19 && move() != Move.CHARGE
                    && move() != WardenMove.INFUSE && move() != StagMove.RENEW
                    && player.getInventory().getItem(1).is(Items.COOKED_BEEF)) {
                player.stopUsingItem();
                player.getInventory().selected = 1;
                player.use(MAIN_HAND);
                return;
            }
            if (boss instanceof ForgeGolem golem) {
                if (chase) {
                    // Do not convert a dash past the player into an accidental rear counter.
                    if ((golem.move()==WardenMove.GUARD || golem.move()==WardenMove.INFUSE)
                            && WardenMove.POSTURE.behind(player.getX()-golem.getX(), player.getZ()-golem.getZ(), golem.aim())) return;
                } else {
                    // Leave time for the first full infusion even if a previous parry opened the armor.
                    if (golem.move()==WardenMove.INFUSE || golem.damageLimit()==0
                            || valves==0 && golem.getHealth()<=130) attack = false;
                }
            }
            // A grounded sword sweep can tag the other dancer despite a fixed primary target.
            if (chase && partner != null && player.onGround() && boss.getBoundingBox().inflate(1,.25,1).intersects(partner.getBoundingBox())) {
                player.setJumping(true);
                return;
            }
            // Fruit, food, oxygen and the moving core take precedence over the fixed beat.
            if (brace && !tidePhase) {
                if (ticks % BRACE_PERIOD == 0 && move() != StagMove.EVOLVE
                        && player.canInteractWithEntity(target, 0) && player.getAttackStrengthScale(.5f) >= 1) {
                    player.stopUsingItem();
                    braceSwings++;
                    swing(target);
                } else if (player.distanceToSqr(target) <= 16 && !player.isUsingItem()
                        && !player.getCooldowns().isOnCooldown(player.getOffhandItem().getItem())) {
                    player.use(OFF_HAND);
                }
                return;
            }
            // Same left orbit and attack beat for all five fights. Keep the shield down
            // for the first ten ticks, then brace until the next beat even if a swing missed.
            if (habit && attack && routineMelee() && player.distanceToSqr(target) < 25) {
                player.repeating = true;
                habitTicks++;
                int beat = ticks % HABIT_PERIOD;
                if (beat < 10 && player.isUsingItem()) player.stopUsingItem();
                player.steer(goal, true, player.isInWater() ? 1.45 : 1.9);
                if (player.xxa != 0) habitStrafes++;
                attack = beat == 0;
                if (!attack && beat < 10) return;
            }
            // Estimate reach on the opening approach. After that, close the gap before committing.
            if (attack && player.getAttackStrengthScale(.5f) >= 1 && player.distanceToSqr(target) < 25
                    && (ticks < 100 || player.canInteractWithEntity(target, 0))
                    && (chase || move() != Move.RUPTURE && move() != StagMove.EVOLVE)) {
                player.stopUsingItem();
                swing(target);
            } else if (!chase && !tidePhase && !player.isUsingItem() && player.canInteractWithEntity(target, 0)) {
                player.use(OFF_HAND);
            }
        }

        void swing(Entity target) {
            player.lookAt(Anchor.EYES, target.getBoundingBox().getCenter());
            boolean reachable = player.canInteractWithEntity(target, 0) && player.hasLineOfSight(target);
            // Only count a miss once a fully charged, in-reach swing has clear sight of a lit joint.
            // Hold that swing for this entire tell, then resume the usual pursuit and dash dodge.
            if (missEel && move() == Move.CHARGE && target != boss) {
                if (skippedCharge < 0 && reachable && target.isPickable()
                        && ((LossaGuardian)boss).bladePoint(3).lengthSqr() > 1) {
                    skippedCharge = charges;
                    player.trackingMiss = true;
                    System.out.println("DYNAMIC skip EEL t=" + ticks + " charge=" + charges + " hp=" + player.getHealth());
                }
                if (charges == skippedCharge) return;
            }
            // The wake, exposure and attack cooldown checks already passed in act().
            if (missGuard && move() == Move.TIDECALL && target != boss) {
                if (skippedCore < 0 && reachable) {
                    skippedCore = tideCalls;
                    System.out.println("DYNAMIC skip GUARD t=" + ticks + " call=" + skippedCore);
                }
                if (skippedCore == tideCalls) return;
            }
            swings++;
            if (player.repeating) {
                habitSwings++;
                if (lastHabitSwing >= 0 && ticks - lastHabitSwing == HABIT_PERIOD) consecutiveBeats++;
                lastHabitSwing = ticks;
            }
            if (target == partner) partnerSwings++;
            if (!reachable) {
                player.swing(MAIN_HAND);
                misses++;
                return;
            }
            float health = boss.getHealth();
            var before = move();
            var sword = FULL ? DrivenTools.SWORD.get() : site == null || enchanted ? Items.DIAMOND_SWORD : SteelGear.SWORD.get();
            double expected = FULL ? (REINFORCED ? 8.5 : 7.5) : site == null || enchanted ? 7 : 6.5;
            test.assertTrue(player.getMainHandItem().is(sword)
                    && player.getAttributeValue(Attributes.ATTACK_DAMAGE) == expected, "Invalid weapon " + summary());
            // Vanilla resolves the attack before the swing packet resets the attack cooldown.
            player.attack(target);
            player.swing(MAIN_HAND);
            if (boss.getHealth() < health) {
                hits++;
                if (player.repeating) habitHits++;
                if (before == Move.BROKEN || before == Move.REFLOW && ((LossaGuardian)boss).counterOpen()) followUps++;
            }
            if (before == WardenMove.INFUSE && move() == WardenMove.EXPOSED
                    || before == Move.TIDECALL && move() == Move.BROKEN
                    || before == Move.CHARGE && move() == Move.RECOVER
                    || before != Move.REFLOW && move() == Move.REFLOW) {
                counters++;
                if (before == Move.TIDECALL) {
                    coreBreaks++;
                    coreDamage += health - boss.getHealth();
                    if (((LossaGuardian)boss).breached()) breachedCores++;
                    System.out.println("DYNAMIC core GUARD t=" + ticks + " call=" + tideCalls
                            + " before=" + health + " after=" + boss.getHealth() + " loss=" + (health - boss.getHealth()));
                }
                System.out.println("DYNAMIC counter " + name + " t=" + ticks + " " + before + "->" + move());
            }
        }

        String summary() {
            return name + " t=" + ticks + " boss=" + boss.getHealth() + " hp=" + player.getHealth()
                    + " low=" + player.lowest + " maxBoss=" + boss.getMaxHealth()
                    + " minutes=" + String.format(java.util.Locale.ROOT, "%.3f", ticks / 1200.0)
                    + " moved=" + (int)travel + " swings=" + swings + " missed=" + misses + " hpHits=" + hits
                    + " wounds=" + player.wounds + " taken=" + player.taken + " counters=" + counters + " followUps=" + followUps
                    + " steaks=" + (8 - player.getInventory().countItem(Items.COOKED_BEEF))
                    + " gear=" + (FULL ? (REINFORCED ? "full-reinforced" : "full-driven")
                            : enchanted ? "enchanted" : site == null ? "diamond" : driven && REINFORCED ? "reinforced" : driven ? "driven" : "steel")
                    + " lag=" + LAG + " chase=" + chase + " difficulty=" + level.getDifficulty()
                    + " helmetFuel=" + (FULL ? helmetFuel : GearCharge.stored(player.getItemBySlot(EquipmentSlot.HEAD)))
                    + (FULL ? " armor=" + armor + " toughness=" + toughness + " attack=" + attackDamage
                            + " reinforcedPieces=" + reinforcedPieces + " initialFuelEach=" + initialFuel
                            + " swordFuel=" + swordFuel + " shieldFuel=" + shieldFuel
                            + " helmetUsed=" + (initialFuel - helmetFuel) + " breathingTicks=" + breathingTicks : "")
                    + " evades=" + evasions + " cleanSwims=" + cleanSwims
                    + " valves=" + valves + " breachedCores=" + breachedCores + " partnerSwings=" + partnerSwings
                    + (partner == null ? "" : " ward=" + ((LossaGuardian)boss).ward())
                    + " shocks=" + shocks + " rebounds=" + rebounds
                    + " shockHits=" + player.shockHits + " reboundHits=" + player.reboundHits
                    + (missEel ? " skippedCharge=" + skippedCharge + " skippedShock=" + skippedShock
                            + " skippedRebound=" + skippedRebound + " missedShockLoss=" + player.missedShockLoss
                            + " missedReboundLoss=" + player.missedReboundLoss : "")
                    + (site == LossaTrials.GUARD ? " coreBreaks=" + coreBreaks + " coreDamage=" + coreDamage
                            + " skippedCore=" + skippedCore + " skippedFlood=" + skippedFlood : "")
                    + " strategy=" + strategy + " floodLoss=" + player.floodLoss + " floods=" + floods + " rupture=" + ruptureTicks + " vials=" + doses + " minAir=" + minAir + " moves=" + moves;
        }

        void verify() {
            test.assertTrue(!CrownStone.guarded(level, seal) && hits > 10 && travel > 5 && boss.tickCount > 100
                    && player.getInventory().getItem(0).isDamaged(),
                    summary());
            if (site != null) {
                var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
                boolean breathing = driven ? InlayCore.TIDE.active(helmet) && GearCharge.stored(helmet) < GearCharge.capacity(helmet)
                        && doses == 0 && (!FULL || breathingTicks > 0) : doses > 0;
                test.assertTrue(breathing && minAir > 0 && cleanSwims > 0 && !site.occupied(level) && level.getBlockState(seal).getValue(RainCache.STAGE) > 0,
                        summary());
            }
            boolean complete = switch (boss) {
                case CrownStag stag -> moves.contains(StagMove.EVOLVE) && moves.contains(StagMove.RENEW) && counters > 0;
                case ForgeGolem golem -> moves.contains(WardenMove.UNSEAL) && moves.contains(WardenMove.OVERDRIVE)
                        && valves > 0;
                case LossaGuardian guardian -> switch (site) {
                    case MARLIN -> partner.isDeadOrDying() && guardian.ward() == 0 && counters > 0 && followUps > 0;
                    case GUARD -> ruptureTicks >= Move.RUPTURE.ticks - 1 && breachedCores > 0 && followUps > 0;
                    case EEL -> moves.contains(Move.CHARGE) && counters > 0;
                };
                default -> false;
            };
            test.assertTrue(complete, summary());
        }

        void cleanup() {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            if (boss != null) {
                boss.discard();
                if (partner != null) partner.discard();
                level.setBlockAndUpdate(seal, original);
                if (originalRoute != null) level.getDataStorage().set("pyrion_lossa_seals", originalRoute);
                level.getEntitiesOfClass(ItemEntity.class, area, item -> !existingItems.contains(item.getUUID()))
                        .forEach(Entity::discard);
            }
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, center, 4, new ChunkPos(seal));
        }
    }
}
