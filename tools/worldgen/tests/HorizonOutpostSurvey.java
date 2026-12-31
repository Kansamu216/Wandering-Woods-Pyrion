package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HorizonOutpostSurvey {
    private static final class Walker extends FakePlayer {
        Walker(ServerLevel world) {
            super(world, new GameProfile(UUID.randomUUID(), "OutpostWalker"));
        }

        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }

        ItemStack equip(Infusion infusion, boolean socketed) {
            var tank = new FluidTank(100);
            tank.fill(new FluidStack(Pyrion.SOURCE.get(), 100), FluidAction.EXECUTE);
            var armor = (PyrionArmor) infusion.host.get();
            var gear = new ItemStack(armor);
            GearCharge.refill(gear, tank);
            if (socketed) gear = GearModule.with(gear, new ItemStack(infusion.module.get()));
            setItemSlot(armor.getEquipmentSlot(), gear);
            return gear;
        }

        void armorTick() {
            tickCount++;
            PyrionArmor.onPlayerTick(new PlayerTickEvent.Post(this));
        }

        // Hold each sampled position for 12 ticks. Vanilla block contact and aiStep drive freezing.
        void crossSnow(BlockPos feet) {
            for (int i = 0; i < 12; i++) {
                setPos(feet.getBottomCenter());
                setDeltaMovement(Vec3.ZERO);
                setIsInPowderSnow(false);
                checkInsideBlocks();
                aiStep();
                armorTick();
            }
        }
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void outpostReturns(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        loft(test, world);
        cleft(test, world);
        kiln(test, world);
        System.out.println("OUTPOSTS seed=" + world.getSeed() + " drift=3 flax=8 resin=8 orchids=2 sulfur=8");
        test.succeed();
    }

    private static void loft(GameTestHelper test, ServerLevel world) {
        var center = new BlockPos(-744, 230, 136);
        var rack = center.offset(-2, 1, 1);
        check(test, world, rack, Pyrion.FRUIT_RACK.get());
        test.assertTrue(world.getBlockEntity(rack) instanceof FruitRack.Batch && world.canSeeSky(rack.above()),
                "Loft rack cannot work");
        var landing = center.offset(5, -13, 0);
        check(test, world, landing, Pyrion.GOLDEN_SOD.get());
        check(test, world, landing.east(2).above(), HorizonMaterials.CLOUD_BLOOM.get());
        for (int y = 1; y <= 15; y++) check(test, world, landing.above(y), Blocks.AIR);
        var pilot = new Walker(world);
        pilot.setPos(landing.above().getBottomCenter());
        pilot.armorTick();
        test.assertTrue(!pilot.mayFly(), "Free flight before upgrade");
        var chest = pilot.equip(Infusion.DRIFT, true);
        pilot.armorTick();
        test.assertTrue(pilot.mayFly(), "No lift at lower landing");
        pilot.getAbilities().flying = true;
        pilot.armorTick();
        test.assertTrue(GearCharge.stored(chest) == 99, "Flight charge");
        for (int x = -4; x <= -2; x++) {
            var fruit = center.offset(x, 3, 0);
            check(test, world, fruit, Pyrion.DRIFTFRUIT.get());
            test.assertTrue(Driftfruit.host(world.getBlockState(fruit.above())), "Fruit cannot regrow");
        }
        for (int x = -5; x <= -2; x++) {
            for (int z : new int[]{-2, 2}) {
                loot(test, world, center.offset(x, 1, z), Pyrion.WIND_FLAX.get(), Pyrion.WIND_FLOSS.get());
            }
        }
    }

    private static void cleft(GameTestHelper test, ServerLevel world) {
        var center = new BlockPos(-1224, 62, 1608);
        check(test, world, center.offset(4, 1, 0), HorizonMaterials.RIME_BELL.get());
        var plain = new Walker(world);
        var warm = new Walker(world);
        var control = plain.equip(Infusion.RIME, false);
        var legs = warm.equip(Infusion.RIME, true);
        for (int z = -6; z <= 6; z++) {
            for (int x : new int[]{-5, 5}) {
                check(test, world, center.offset(x, 0, z), Pyrion.BANDED_ICE.get());
                check(test, world, center.offset(x, 1, z), Blocks.AIR);
                check(test, world, center.offset(x, 2, z), Blocks.AIR);
            }
            var feet = center.offset(0, Math.max(-2, Math.abs(z) - 5), z);
            check(test, world, feet.below(), Pyrion.FROST_GNEISS.get());
            check(test, world, feet.above(), Blocks.AIR);
            if (Math.abs(z) > 3) {
                check(test, world, feet, Blocks.AIR);
                continue;
            }
            check(test, world, feet, Blocks.POWDER_SNOW);
            plain.crossSnow(feet);
            warm.crossSnow(feet);
        }
        test.assertTrue(plain.getTicksFrozen() == 84 && GearCharge.stored(control) == 100,
                "Control freezing " + plain.getTicksFrozen());
        test.assertTrue(warm.getTicksFrozen() == 4 && GearCharge.stored(legs) == 80,
                "Warmth freezing " + warm.getTicksFrozen() + " charge " + GearCharge.stored(legs));
        // Turn back inside the cleft, before thawing on the steps.
        for (int z = 3; z >= -3; z--) {
            var feet = center.offset(0, -2, z);
            plain.crossSnow(feet);
            warm.crossSnow(feet);
        }
        test.assertTrue(plain.isFullyFrozen() && GearCharge.stored(control) == 100,
                "Control never reached full freeze on return");
        test.assertTrue(warm.getTicksFrozen() == 8 && GearCharge.stored(legs) == 60,
                "Return freezing " + warm.getTicksFrozen() + " charge " + GearCharge.stored(legs));
        for (int x : new int[]{-2, 2}) {
            check(test, world, center.offset(x, -2, 0), RegionalCraft.ORCHID.get());
            for (int z : new int[]{-2, -1, 1, 2}) {
                loot(test, world, center.offset(x, -1, z), Pyrion.RESIN_ICE.get(), Pyrion.FROST_RESIN.get());
            }
        }
    }

    private static void kiln(GameTestHelper test, ServerLevel world) {
        var center = new BlockPos(-824, 67, 1976);
        check(test, world, center.offset(7, 1, 2), HorizonMaterials.SUN_SPIKE.get());
        check(test, world, center.offset(-7, 6, -3), HorizonMaterials.STEAM_VENT.get());
        for (var pos : BlockPos.betweenClosed(center.offset(-7, 0, -7), center.offset(7, 0, 7))) {
            if (!world.getBlockState(pos).is(Blocks.LAVA)) continue;
            check(test, world, pos.below(), Blocks.BASALT);
            for (var direction : Direction.Plane.HORIZONTAL) {
                var side = world.getBlockState(pos.relative(direction));
                test.assertTrue(side.is(Blocks.LAVA) || side.is(Blocks.POLISHED_BASALT)
                        || side.is(HorizonMaterials.SINTER.get()), "Open lava rim at " + pos);
            }
        }
        var walker = new Walker(world);
        walker.equip(Infusion.CINDER, false);
        walker.setPos(center.east(6).getCenter());
        walker.setOnGround(false);
        walker.armorTick();
        test.assertTrue(!walker.onGround() && !walker.hasEffect(MobEffects.FIRE_RESISTANCE), "Free lava walk");
        var boots = walker.equip(Infusion.CINDER, true);
        for (int x = 6; x >= 2; x--) {
            var pos = center.east(x);
            check(test, world, pos, Blocks.LAVA);
            double surface = pos.getY() + world.getFluidState(pos).getHeight(world, pos);
            walker.setPos(pos.getX() + .5, surface - .1, pos.getZ() + .5);
            walker.setDeltaMovement(0, -.1, 0);
            walker.armorTick();
            test.assertTrue(walker.onGround() && Math.abs(walker.getY() - surface) < .001, "Sank at " + pos);
        }
        test.assertTrue(walker.hasEffect(MobEffects.FIRE_RESISTANCE) && GearCharge.stored(boots) == 50,
                "Lava crossing charge");
        check(test, world, center.east(), Blocks.POLISHED_BASALT);
        check(test, world, center.east().above(), Blocks.AIR);
        for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1}) {
            check(test, world, center.offset(x, 0, z), Blocks.POLISHED_BASALT);
            for (int y = 1; y <= 2; y++) {
                loot(test, world, center.offset(x, y, z), HorizonMaterials.SULFUR_CRUST.get(), HorizonMaterials.SULFUR.get());
            }
        }
    }

    private static void check(GameTestHelper test, ServerLevel world, BlockPos pos, Block block) {
        var state = world.getBlockState(pos);
        test.assertTrue(state.is(block) && state.canSurvive(world, pos), "Expected " + block + " at " + pos + ", got " + state);
    }

    private static void loot(GameTestHelper test, ServerLevel world, BlockPos pos, Block block, ItemLike item) {
        check(test, world, pos, block);
        var drops = Block.getDrops(world.getBlockState(pos), world, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(item.asItem()), "Unexpected drops " + drops + " at " + pos);
    }
}
