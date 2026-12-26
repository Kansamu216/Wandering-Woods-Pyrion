package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public class VeyraSurvey {
    @GameTest(template = "root_walk_test", timeoutTicks = 1200)
    public static void undergrove(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        test.assertTrue(world.getMinBuildHeight() == -128 && world.getMaxBuildHeight() == 320, "Veyra height");
        record Site(int x, int y, int z, String name) {}
        var sites = new Site[]{
                new Site(0, 76, 0, "highwood"), new Site(-184, 84, 72, "banyan_grove"),
                new Site(232, 80, -56, "plum_glade"), new Site(-248, 74, 376, "firefly_wood"),
                new Site(-205, -16, 310, "glowroot_grotto"), new Site(-40, -32, 136, "hanging_forest"),
                new Site(30, -80, 360, "underriver")
        };
        for (var site : sites) {
            var pos = new BlockPos(site.x, site.y, site.z);
            test.assertTrue(world.getBiome(pos).is(Pyrion.id(site.name)), "Wrong habitat " + site + " " + world.getBiome(pos).getRegisteredName());
            test.assertTrue(world.getBlockState(pos.atY(-128)).is(Blocks.BEDROCK), "Missing bedrock " + site);
        }
        for (int x = 81; x < 100; x++) {
            var pos = new BlockPos(x, 15, 205);
            test.assertTrue(world.isEmptyBlock(pos) && world.isEmptyBlock(pos.above()) && !world.isEmptyBlock(pos.below()), "Root exit " + pos);
        }
        test.assertTrue(world.isEmptyBlock(new BlockPos(-184, 56, 72)), "Mother fig obstructed");
        test.assertTrue(world.getBlockState(new BlockPos(66, 0, 428)).is(Blocks.WATER), "Waterfall missing");
        test.assertTrue(world.isEmptyBlock(new BlockPos(-104, -37, 232)), "Valley occupied");
        // The old cave bounds clipped the northern arm of this surface tree.
        boolean trunk = false, canopy = false;
        for (int y = 110; y <= 138; y++) {
            var layer = world.getBlockState(new BlockPos(-261, y, -92));
            if (layer.is(WorkshopTrees.CLOUDCROWN_WOOD.get())) trunk = true;
            if (trunk && layer.is(WorkshopTrees.CLOUDCROWN.leaves.get())) canopy = true;
        }
        test.assertTrue(canopy, "Missing crown above the north buttress");
        int lastBed = -166;
        int widestGap = 0;
        for (int x = -166; x <= 80; x++) {
            var pos = new BlockPos(x, Underwood.bridgeY(x), Underwood.bridgeZ(x));
            test.assertTrue(!world.isEmptyBlock(pos) && world.isEmptyBlock(pos.above()) && world.isEmptyBlock(pos.above(2)), "Broken crossing " + pos);
            if (x >= 70) continue;
            for (int dz = -3; dz <= 3; dz++) {
                var plant = world.getBlockState(pos.offset(0, 0, dz));
                if (plant.is(Pyrion.LANTERN_BED.get()) && plant.getValue(GroveCutting.AGE) == 2) lastBed = x;
            }
            widestGap = Math.max(widestGap, x - lastBed);
        }
        test.assertTrue(widestGap <= 21, "Dark gap on the crossing: " + widestGap);
        System.out.println("VEYRA northCrown=1 longestUnlitSpan=" + widestGap);
        record Patch(int x, int y, int z, int height, Block wanted) {}
        var patches = new Patch[]{new Patch(-205, -37, 310, 32, Pyrion.LANTERN_BED.get()),
                new Patch(-40, -60, 136, 75, Pyrion.HANGING_SHOOT.get()),
                new Patch(30, -80, 360, 1, Blocks.WATER), new Patch(160, -86, 300, 80, Pyrion.RING_ORE.get()),
                new Patch(248, 63, 408, 1, Pyrion.STRANDED_FRUIT.get())};
        int shelfAmber = 0, floweringVeins = 0;
        for (var patch : patches) {
            int count = 0;
            for (var p : BlockPos.betweenClosed(patch.x - 11, patch.y, patch.z - 11,
                    patch.x + 11, patch.y + patch.height - 1, patch.z + 11)) {
                var state = world.getBlockState(p);
                if (patch.wanted == Pyrion.LANTERN_BED.get() && state.is(Pyrion.GLOW_AMBER.get())) shelfAmber++;
                if (!state.is(patch.wanted)) continue;
                count++;
                if (patch.wanted == Pyrion.RING_ORE.get() && world.getBlockState(p.above()).is(Pyrion.CHIME_STONE.get())
                        && world.getBlockState(p.above(2)).is(Pyrion.RING_BLOOM.get())) floweringVeins++;
            }
            test.assertTrue(count > 0, "Missing ecology " + patch);
        }
        test.assertTrue(shelfAmber == 1, "Expected one amber nodule on the central shelf, found " + shelfAmber);
        test.assertTrue(floweringVeins > 0, "No white stone with a bloom above buried ring iron");
        int ledges = 0, thickets = 0, shelves = 0;
        for (var site : new Site[]{sites[4], sites[5], sites[6]}) {
            for (int x = site.x - 24; x <= site.x + 24; x += 2) {
                for (int z = site.z - 24; z <= site.z + 24; z += 2) {
                    var pos = new BlockPos(x, site.y + 2, z);
                    test.assertFalse(world.canSeeSky(pos), "Open cave roof at " + pos);
                    boolean airBelow = false;
                    for (int y = -76; y < 2; y++) {
                        var state = world.getBlockState(pos.atY(y));
                        if (state.is(WorkshopTrees.SILVERWILLOW.leaves.get()) || state.is(WorkshopTrees.INKPLUME.leaves.get())
                                || state.is(WorkshopTrees.JADEVEIN.leaves.get())) thickets++;
                        if (state.is(Blocks.BROWN_MUSHROOM_BLOCK)) shelves++;
                        if (airBelow && (state.is(Pyrion.DUSK_SLATE.get()) || state.is(Pyrion.CREEKSTONE.get())
                                || state.is(Blocks.TUFF))) ledges++;
                        airBelow = state.isAir();
                    }
                }
            }
        }
        test.assertTrue(ledges > 10 && thickets > 20 && shelves > 5,
                "Missing cave relief or canopy: " + ledges + "/" + thickets + "/" + shelves);
        System.out.println("VEYRA overhangs=" + ledges + " understory=" + thickets + " shelves=" + shelves);
        var glade = CrownStone.SITE;
        test.assertTrue(world.getBlockState(glade).is(Pyrion.CROWN_STONE.get()), "Missing surface Stag Stone");
        test.assertTrue(world.getBlockState(new BlockPos(-214,76,350)).is(Blocks.WATER), "Missing luminous spring");
        test.assertTrue(world.getBlockState(new BlockPos(203,92,-36)).is(Blocks.MOSS_BLOCK)
                && world.isEmptyBlock(new BlockPos(203,85,-36)), "Blocked bridge arch");
        test.assertTrue(world.getBlockState(new BlockPos(-104,98,214)).is(WorkshopTrees.CLOUDCROWN_WOOD.get()), "Broken crown canopy");
        var springCache = new BlockPos(-217,77,341);
        var bridgeCache = new BlockPos(198,93,-37);
        for (var pos : new BlockPos[]{springCache, bridgeCache}) {
            var cache = world.getBlockState(pos);
            boolean sealed = pos.equals(springCache);
            test.assertTrue(cache.is(RainCache.get()) && cache.getValue(RainCache.RICH) == sealed
                    && cache.getValue(RainCache.STAGE) == (sealed ? 0 : 1), "Cache state at " + pos);
            test.assertTrue(world.isEmptyBlock(pos.above()) && !world.isEmptyBlock(pos.below()), "Cache clearance at " + pos);
        }
        int flowers = 0;
        for (var p : BlockPos.betweenClosed(191,84,-46,215,87,-26)) {
            var block = world.getBlockState(p);
            if (block.is(ForestFlora.CREAM_STAR.block.get()) || block.is(ForestFlora.GOLD_POPPY.block.get())) flowers++;
        }
        test.assertTrue(flowers < 94, "Bridge flower carpet: " + flowers);
        System.out.println("VEYRA bridge flowers=" + flowers + " caches=2");
        var monsters = net.minecraft.world.entity.MobCategory.MONSTER;
        for (var site : sites) {
            var at = new BlockPos(site.x, site.y, site.z);
            var list = world.getBiome(at).value().getMobSettings().getMobs(monsters).unwrap();
            if (site.y > 44) test.assertTrue(list.isEmpty(), "Surface enemies at " + site);
            else test.assertTrue(list.size() >= 3 && list.stream().anyMatch(d -> d.type == WoodlandFauna.SLATEBACK.get()
                    || d.type == WoodlandFauna.THORNTONGUE.get() || d.type == WoodlandFauna.BELL_WRAITH.get())
                    && list.stream().anyMatch(d -> d.type == WoodlandFauna.SPORECAP.get())
                    && list.stream().anyMatch(d -> d.type == WoodlandFauna.SKITTER.get()), "Underground enemies at " + site);
        }
        int amber = 0;
        for (var sample : BlockPos.betweenClosed(-131,-49,205,-77,3,259)) {
            if (world.getBlockState(sample).is(Pyrion.GLOW_AMBER.get())) amber++;
        }
        test.assertTrue(amber > 0, "No amber in root valley");
        var thrower = net.neoforged.neoforge.common.util.FakePlayerFactory.get(world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "PyrionSurvey"));
        world.setChunkForced(glade.getX() >> 4, glade.getZ() >> 4, true);
        world.setChunkForced(CrownStone.FORGE.getX() >> 4, CrownStone.FORGE.getZ() >> 4, true);
        totem(world, glade, thrower);
        String challenge = CrownStone.guarded(world, glade) ? "start" : "peaceful";
        if (world.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            test.assertTrue(challenge.equals("peaceful"), "Peaceful challenge");
        } else {
            checkGracePeriod(test, world, thrower);
            test.assertTrue(challenge.equals("start"), "Crown Stag summon: " + challenge);
            test.assertTrue(CrownStone.guarded(world, glade.north(6)) && !CrownStone.guarded(world,glade.below(118)), "Arena protection");
            test.assertTrue(CrownStone.challenge(world).equals("active"), "Duplicate challenge");
            var stags = world.getEntitiesOfClass(CrownStag.class, CrownStone.AREA);
            test.assertTrue(stags.size() == 1, "Duplicate stag");
            var stag = stags.getFirst();
            float stagBurst = 2 * stag.getMaxHealth();
            float evolution = (float)(stag.getMaxHealth() * StagMove.EVOLVE_AT);
            float renewal = (float)(stag.getMaxHealth() * StagMove.RENEW_AT);
            test.assertTrue(stag.hurt(world.damageSources().generic(), stagBurst) && stag.getHealth() == evolution,
                    "Burst damage skipped the evolution gate");
            stag.customServerAiStep();
            test.assertTrue(stag.enraged() && stag.move() == StagMove.EVOLVE, "Missing evolution");
            var saved = new net.minecraft.nbt.CompoundTag();
            stag.addAdditionalSaveData(saved);
            stag.readAdditionalSaveData(saved);
            stag.invulnerableTime = 0;
            test.assertTrue(stag.hurt(world.damageSources().generic(), stagBurst) && stag.getHealth() == renewal,
                    "Burst damage skipped the renewal gate");
            stag.customServerAiStep();
            test.assertTrue(stag.move() == StagMove.RENEW, "Missing renewal warning");
            // Replay a save taken mid-channel in an isolated entity, with the actual level clock.
            var pending = new net.minecraft.nbt.CompoundTag();
            stag.addAdditionalSaveData(pending);
            var unchecked = WoodlandFauna.STAG.get().create(world);
            unchecked.moveTo(stag.getX(), stag.getY(), stag.getZ(), 0, 0);
            unchecked.readAdditionalSaveData(pending);
            unchecked.customServerAiStep();
            test.assertTrue(unchecked.move() == StagMove.RENEW, "Reload skipped the pending heal");
            float expectedHealth = renewal + .24f * unchecked.getMaxHealth();
            var healed = new boolean[1];
            test.runAfterDelay(StagMove.RENEW.duration() + 1, () -> {
                unchecked.customServerAiStep();
                test.assertTrue(Math.abs(unchecked.getHealth() - expectedHealth) < .001f && unchecked.enraged()
                        && unchecked.move() == StagMove.REND, "Uninterrupted renewal should heal 24% and unleash both hoof strikes");
                var burst = world.damageSources().generic();
                test.assertTrue(unchecked.hurt(burst, stagBurst) && unchecked.getHealth() == renewal && unchecked.damageLimit() == 0,
                        "Burst crossed the restored renewal floor");
                test.runAfterDelay(1, () -> {
                    unchecked.customServerAiStep();
                    unchecked.invulnerableTime = 0;
                    test.assertTrue(unchecked.move() == StagMove.REND && !unchecked.hurt(burst, stagBurst)
                            && unchecked.getHealth() == renewal && unchecked.damageLimit() == 0,
                            "Repeated heal, lost floor or cancelled double stomp");
                });
                test.runAfterDelay(StagMove.REND.duration(), () -> {
                    unchecked.customServerAiStep();
                    test.assertTrue(unchecked.move() == StagMove.RENEW && unchecked.getHealth() == renewal
                            && unchecked.elapsed(0) == 0, "Missing fresh renewal after the double stomp");
                    System.out.println("VEYRA stag=break,restore,renew-24pct,floor,retry");
                    healed[0] = true;
                });
            });
            var recipe = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(
                    Pyrion.GLOWFRUIT.get().getDefaultInstance(), Pyrion.RING_RESIN.get().getDefaultInstance()));
            var match = world.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, recipe, world).orElseThrow();
            var fruit = match.value().assemble(recipe, world.registryAccess());
            test.assertTrue(fruit.is(Pyrion.RESONANT_FRUIT.get()) && fruit.getCount() == 2, "Resonant fruit recipe");
            thrower.moveTo(glade.getX()+.5, glade.getY()+1, glade.getZ()+.5, 0, 0);
            var melee = WoodlandFauna.STAG.get().create(world);
            melee.moveTo(stag.getX(), stag.getY(), stag.getZ(), 0, 0);
            melee.readAdditionalSaveData(pending);
            melee.customServerAiStep();
            var strike = world.damageSources().playerAttack(thrower);
            test.assertFalse(melee.hurt(strike, 1), "Light attack counted toward a break");
            test.assertFalse(melee.hurt(strike, 6) || melee.hurt(strike, 6), "Melee weakened the channel");
            test.runAfterDelay(12, () -> test.assertFalse(melee.hurt(strike, 6), "Second melee hit weakened the channel"));
            test.runAfterDelay(24, () -> test.assertTrue(!melee.hurt(strike, 6) && melee.move() == StagMove.RENEW
                    && melee.brokenRoots() == 0 && melee.getHealth() == renewal, "Repeated melee interrupted renewal"));
            var ball = new net.minecraft.world.entity.projectile.Snowball(world, thrower);
            var hit = world.damageSources().thrown(ball, thrower);
            test.assertFalse(stag.hurt(hit, 0), "Plain snowball broke channel");
            ball.setItem(fruit);
            test.assertTrue(stag.hurt(hit, 0) && stag.move() == StagMove.STAGGER && stag.isAlive()
                    && stag.getHealth() < renewal - .25f * stag.getMaxHealth(),
                    "Fruit failed to break the channel or deal bonus damage");
            stag.invulnerableTime = 0;
            test.assertTrue(stag.hurt(strike, stagBurst) && stag.isDeadOrDying() && !CrownStone.guarded(world, glade), "Stag victory");
            var crown = loot(test, world, stag.blockPosition(), Pyrion.SHED_CROWN.get());
            var silk = new ItemStack(Pyrion.LOOM_SILK.get());
            var necklace = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                    silk, ItemStack.EMPTY, silk.copy(),
                    ItemStack.EMPTY, new ItemStack(Pyrion.RING_RESIN.get()), ItemStack.EMPTY,
                    ItemStack.EMPTY, crown.split(1), ItemStack.EMPTY));
            var pendant = world.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, necklace, world)
                    .orElseThrow().value().assemble(necklace, world.registryAccess());
            test.assertTrue(pendant.is(Pyrion.ANTLER_PENDANT.get()) && crown.getCount() == 1, "First hunt must also cover a bearing");
            var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                    new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.COPPER_INGOT),
                    new ItemStack(Items.STICK), crown, new ItemStack(Items.STICK),
                    new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.COPPER_INGOT)));
            var bearing = world.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, world)
                    .orElseThrow().value().assemble(input, world.registryAccess());
            test.assertTrue(bearing.is(Pyrion.HUB.get().asItem()), "Shed crown did not make a bearing");
            collectLiquid(test, bearing);
            test.runAfterDelay(28, () -> forgeTrial(test, world, thrower, 0, healed));
        }
        System.out.println("VEYRA encounter=" + challenge + " amber=" + amber);
        var nursery = test.absolutePos(new BlockPos(1, 2, 1));
        var level = test.getLevel();
        level.setBlockAndUpdate(nursery.below(), Blocks.MOSS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(nursery.above(3), Blocks.OAK_LOG.defaultBlockState());
        for (var plant : new GroveCutting[]{Pyrion.LANTERN_BED.get(), Pyrion.HANGING_SHOOT.get()}) {
            var pos = plant == Pyrion.LANTERN_BED.get() ? nursery : nursery.above(2);
            level.setBlockAndUpdate(pos, plant.defaultBlockState());
            var random = net.minecraft.util.RandomSource.create(47L);
            for (int i = 0; i < 50 && level.getBlockState(pos).isRandomlyTicking(); i++) {
                level.getBlockState(pos).randomTick(level, pos, random);
            }
            test.assertTrue(level.getBlockState(pos) == GroveCutting.ripe(plant), "Transplant failed " + plant);
        }
        test.assertTrue(level.getBlockState(nursery.above(2)).is(net.minecraft.tags.BlockTags.CLIMBABLE), "Shoot is not climbable");
        var badger = WoodlandFauna.BADGER.get().create(level);
        test.assertTrue(badger != null && badger.getMaxHealth() == 14, "Badger attributes");
        System.out.println("VEYRA biomes=7 entrances=3 span=247 patches=5");
        if (challenge.equals("peaceful")) test.succeed();
    }

    private static void checkGracePeriod(GameTestHelper test, ServerLevel world, ServerPlayer player) {
        var presence = new ArenaPresence();
        presence.include(player);
        for (int i = 0; i < ArenaPresence.GRACE - 1; i++) test.assertFalse(presence.expired(world), "Early retreat");
        var saved = new net.minecraft.nbt.CompoundTag();
        presence.save(saved);
        var loaded = new ArenaPresence();
        loaded.load(saved);
        test.assertTrue(loaded.expired(world), "Reload reset the timer");
        presence.resume();
        test.assertTrue(presence.firstEmptyTick() && !presence.expired(world), "Player return failed to cancel retreat");
    }

    private static void totem(ServerLevel world, BlockPos pos, ServerPlayer player) {
        player.moveTo(pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, 0, 0);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(Pyrion.TOTEM.get()));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        world.getBlockState(pos).useItemOn(player.getMainHandItem(), world, player, hand, hit);
    }

    private static ItemStack loot(GameTestHelper test, ServerLevel world, BlockPos pos, net.minecraft.world.level.ItemLike item) {
        var drops = world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5),
                entity -> entity.isAlive() && entity.getItem().is(item.asItem()));
        int count = item == Pyrion.SHED_CROWN.get() ? 2 : 1;
        test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == count,
                "Expected " + count + " " + item + " at " + pos + ", got " + drops);
        var stack = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        return stack;
    }

    private static void collectLiquid(GameTestHelper test, ItemStack bearing) {
        var level = test.getLevel();
        var hub = test.absolutePos(new BlockPos(5, 4, 5));
        var block = Block.byItem(bearing.getItem());
        level.setBlockAndUpdate(hub, block.defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH));
        var rotor = (SailRotor) level.getBlockEntity(hub);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        SailAssembly.example(Direction.SOUTH).parts().forEach((offset, state) -> level.setBlockAndUpdate(hub.offset(offset), state));
        rotor.toggle(player);
        level.setBlockAndUpdate(hub.north(), Pyrion.GEARBOX.get().defaultBlockState());
        DriveGameTest.crank(level, hub.north().east());
        var base = hub.west(4).below(2);
        var still = Pyrion.STILL.get().defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH);
        for (int cell = 1; cell <= 12; cell++) level.setBlockAndUpdate(CondenserBlock.location(base, Direction.SOUTH, cell),
                still.setValue(CondenserBlock.CELL, cell));
        for (int i = 1; i <= 3; i++) level.setBlockAndUpdate(hub.west(i), Pyrion.MIST.get().defaultBlockState());
        var pot = (SailRotor) level.getBlockEntity(base);
        var tankPos = base.below();
        level.setBlockAndUpdate(tankPos, Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(tankPos);
        for (int i = 0; i < 320 && tank.stored().isEmpty(); i++) {
            rotor.cycle(level);
            pot.cycle(level);
        }
        test.assertTrue(tank.stored().getAmount() == SailRotor.BATCH, "Shed crown to first batch: " + rotor.inspect(level));
        level.removeBlock(hub, false);
        level.removeBlock(hub.north(), false);
        level.removeBlock(hub.north().east(), false);
    }

    private static void forgeTrial(GameTestHelper test, ServerLevel world, ServerPlayer player, int round, boolean[] healed) {
        var center = CrownStone.FLOOR_CENTER;
        totem(world, CrownStone.FORGE, player);
        test.assertTrue(CrownStone.guarded(world, center.east(24).above(9)) && !CrownStone.guarded(world, center.east(27))
                && !CrownStone.guarded(world, CrownStone.SITE), "Arena bounds or reactivation " + round);
        var bosses = world.getEntitiesOfClass(ForgeGolem.class, new AABB(center).inflate(6));
        test.assertTrue(bosses.size() == 1, "Missing or duplicate golem " + round);
        var golem = bosses.getFirst();
        float forgeBurst = 2 * golem.getMaxHealth();
        float unseal = golem.getMaxHealth() * 2 / 3;
        float overdrive = golem.getMaxHealth() / 3;
        float forgeLock = golem.getMaxHealth() * .2f;
        player.moveTo(golem.getX(), golem.getY(), golem.getZ()+3, 180, 0);
        var strike = world.damageSources().playerAttack(player);
        test.assertFalse(golem.hurt(strike, forgeBurst), "Wake protection missing");
        test.runAfterDelay(ForgeGolem.WAKE_TICKS + 1, () -> {
            float last = 20;
            for (int shot = 0; shot < 4; shot++) {
                var arrow = new Arrow(net.minecraft.world.entity.EntityType.ARROW, world);
                arrow.setOwner(player);
                float before = golem.getHealth();
                golem.invulnerableTime = 0;
                test.assertTrue(golem.hurt(world.damageSources().arrow(arrow, player), 20), "Arrow was immune");
                float dealt = before - golem.getHealth();
                test.assertTrue(dealt > 0 && dealt < last, "Volley reduction " + shot + " dealt " + dealt);
                last = dealt;
            }
            golem.invulnerableTime = 0;
            test.assertTrue(golem.hurt(strike, forgeBurst) && golem.getHealth() == unseal, "Golem phase skipped");
            test.runAfterDelay(1, () -> {
                golem.customServerAiStep();
                test.assertTrue(golem.phase() == 1 && golem.move() == WardenMove.UNSEAL, "Golem second phase");
                golem.knockback(2, 1, 0);
                test.assertTrue(!golem.isPushable() && golem.getDeltaMovement().horizontalDistanceSqr() == 0
                        && !golem.hurt(strike, forgeBurst) && golem.getHealth() == unseal, "Unseal lost its lock");
                var tag = new net.minecraft.nbt.CompoundTag();
                golem.addAdditionalSaveData(tag);
                golem.readAdditionalSaveData(tag);
                golem.invulnerableTime = 0;
                test.assertTrue(golem.hurt(strike, forgeBurst) && golem.getHealth() == overdrive, "Golem third threshold");
                golem.customServerAiStep();
                test.assertTrue(golem.phase() == 2 && golem.move() == WardenMove.OVERDRIVE, "Golem third phase");
                test.assertTrue(!golem.isPushable() && !golem.hurt(strike, forgeBurst) && golem.getHealth() == overdrive, "Overdrive lost its lock");
                golem.addAdditionalSaveData(tag);
                golem.readAdditionalSaveData(tag);
                golem.invulnerableTime = 0;
                test.assertTrue(golem.hurt(strike, forgeBurst) && golem.getHealth() == forgeLock && golem.damageLimit() == 0
                        && CrownStone.guarded(world, center), "Burst skipped the 20% forge lock");
                golem.addAdditionalSaveData(tag);
                golem.readAdditionalSaveData(tag);
                golem.invulnerableTime = 0;
                test.assertTrue(golem.damageLimit() == 0 && !golem.hurt(strike, forgeBurst) && golem.getHealth() == forgeLock,
                        "Reload released the forge lock");
                test.assertTrue(golem.beginAttack(WardenMove.GUARD, player, world.getGameTime(), 0)
                        && !golem.hurt(strike, 6) && golem.move() == WardenMove.GUARD && golem.getHealth() == forgeLock,
                        "Frontal hit opened guard");
                player.moveTo(golem.getX(), golem.getY(), golem.getZ() - 3, 0, 0);
                test.assertTrue(golem.hurt(strike, 6) && golem.move() == WardenMove.EXPOSED
                        && golem.isAlive() && golem.getHealth() < forgeLock - .12f * golem.getMaxHealth() && golem.damageLimit() == golem.getHealth(),
                        "Rear guard counter failed to release the forge lock");
                golem.addAdditionalSaveData(tag);
                golem.readAdditionalSaveData(tag);
                golem.invulnerableTime = 0;
                test.assertTrue(golem.damageLimit() == golem.getHealth() && golem.hurt(strike, forgeBurst)
                        && golem.isDeadOrDying() && !CrownStone.guarded(world, center), "Forge victory after reload");
                var drop = golem.blockPosition();
                spendTransmission(test, world, drop, round);
                if (round < 4) fitArmor(test, world, drop, round);
                else loot(test, world, drop, Pyrion.GOLEM_CORE.get());
                if (round < 4) test.runAfterDelay(45, () -> forgeTrial(test, world, player, round + 1, healed));
                else {
                    test.assertTrue(healed[0], "Skipped heal check");
                    world.setChunkForced(center.getX() >> 4, center.getZ() >> 4, false);
                    world.setChunkForced(CrownStone.FORGE.getX() >> 4, CrownStone.FORGE.getZ() >> 4, false);
                    System.out.println("VEYRA forge=wake,arrows,thresholds,release victories=5 armor=4 bearing=250 table=1 armor_cores=4");
                    test.succeed();
                }
            });
        });
    }

    // The first transmission builds the assembly table. Further victories also award one.
    private static void spendTransmission(GameTestHelper test, ServerLevel world, BlockPos drop, int round) {
        var transmission = loot(test, world, drop, Pyrion.PRECISION_TRANSMISSION.get());
        if (round > 0) return;
        var plate = new ItemStack(Pyrion.STEEL_PLATE.get());
        var iron = new ItemStack(Pyrion.RING_INGOT.get());
        var frame = new ItemStack(Pyrion.FRAME.get());
        var tank = new ItemStack(Pyrion.TANK.get());
        var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(plate, transmission, plate.copy(),
                        iron, new ItemStack(Blocks.CRAFTING_TABLE), iron.copy(), frame, tank, frame.copy()));
        var recipe = world.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, world).orElseThrow();
        var result = recipe.value().assemble(input, world.registryAccess());
        var expected = Pyrion.ASSEMBLY_TABLE.get().asItem();
        test.assertTrue(result.is(expected) && result.getCount() == 1, "Transmission budget for victory " + (round + 1));
    }

    private static void fitArmor(GameTestHelper test, ServerLevel world, BlockPos drop, int index) {
        var assembly = new EquipmentAssembly();
        assembly.fill(1000, false);
        var base = java.util.List.of(SteelGear.HELMET, SteelGear.CHEST, SteelGear.LEGS, SteelGear.BOOTS).get(index);
        var expected = java.util.List.of(SteelGear.DRIVEN_HELMET, SteelGear.DRIVEN_CHEST, SteelGear.DRIVEN_LEGS, SteelGear.DRIVEN_BOOTS).get(index);
        var plates = loot(test, world, drop, Pyrion.STEEL_PLATE.get());
        plates.grow(1); // The workshop supplies the second plate.
        var result = AssemblyGameTest.assemble(test, assembly, 1000, new ItemStack(base.get()),
                loot(test, world, drop, Pyrion.GOLEM_CORE.get()), plates, loot(test, world, drop, Pyrion.FOCUS.get()));
        test.assertTrue(result.is(expected.get()) && GearCharge.stored(result) == 0, "Wrong equipment " + index);
        for (int slot = 0; slot <= EquipmentAssembly.OUTPUT; slot++) {
            test.assertTrue(assembly.item(slot).isEmpty(), "Unused boss material in slot " + slot);
        }
    }
}
