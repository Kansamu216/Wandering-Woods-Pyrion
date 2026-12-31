package dev.kansamu.pyrion;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

final class ForestGrazer extends PathfinderMob {
    private static final double GUIDE_SPACING = .52;
    private int cooldown;

    ForestGrazer(EntityType<? extends ForestGrazer> type, Level level) { super(type, level); }

    private boolean doe() { return getType() == WoodlandFauna.DOE.get(); }

    private boolean guiding() { return cooldown > 0 && doe() && level().dimension() == GroveTravel.WOODS; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.45));
        if (doe()) {
            // Let TemptGoal count down its own delay during guidance, not after it.
            goalSelector.addGoal(2, new TemptGoal(this, 1, stack -> !guiding() && stack.is(Items.SWEET_BERRIES), false));
            goalSelector.addGoal(3, new GuideGoal());
            goalSelector.addGoal(4, new WildGroupGoal(this, 3.25));
        } else {
            goalSelector.addGoal(2, new TemptGoal(this, 1, Ingredient.of(Items.SEAGRASS), false));
        }
        goalSelector.addGoal(doe() ? 5 : 4, new WaterAvoidingRandomStrollGoal(this, .75));
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,6));
    }

    private final class GuideGoal extends Goal {
        GuideGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return guiding(); }
        @Override public void start() { getNavigation().stop(); }
    }

    private Vec3 toStone() {
        return CrownStone.SITE.getCenter().subtract(position()).multiply(1, 0, 1);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (cooldown > 0) return super.mobInteract(player, hand);
        boolean accepted = doe() ? stack.is(Items.SWEET_BERRIES) && level().dimension() == GroveTravel.WOODS
                && !toStone().normalize().equals(Vec3.ZERO) : stack.is(Items.SHEARS);
        if (!accepted) return super.mobInteract(player, hand);
        if (level() instanceof ServerLevel world) {
            if (doe()) {
                stack.consume(1,player);
                playSound(PyrionSounds.ANIMAL_NIBBLE.get(),1,1);
                cooldown=120;
                if (!isPanicking()) getNavigation().stop();
                guide(world, true);
            } else {
                cooldown=2400;
                stack.hurtAndBreak(1,player,getSlotForHand(hand));
                playSound(PyrionSounds.ANIMAL_SHEAR.get(),1,.85f);
                spawnAtLocation(ForestFlora.POND_STAR.block.get());
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void guide(ServerLevel world, boolean pulse) {
        var offset = toStone();
        var direction = offset.normalize();
        if (direction.equals(Vec3.ZERO)) return;
        getLookControl().setLookAt(getX()+direction.x*5,getEyeY(),getZ()+direction.z*5);
        if (!pulse) return;
        var start = position().add(0, 1, 0);
        var step = direction.scale(GUIDE_SPACING).add(0, .1, 0);
        int steps = guideSteps(world, start, step, offset.horizontalDistance());
        for (int i = 1; i <= steps; i++) {
            var p = start.add(step.scale(i));
            world.sendParticles(ParticleTypes.END_ROD,p.x,p.y,p.z,1,.06,.06,.06,0);
        }
    }

    static int guideSteps(ServerLevel world, Vec3 start, Vec3 step, double distance) {
        int count = Math.min(12, (int)(distance / GUIDE_SPACING));
        var end = start.add(step.scale(count));
        // Trace the rising trail once per pulse, without loading terrain across a chunk edge.
        return BlockGetter.traverseBlocks(start, end, world, (level, pos) -> {
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            var shape = chunk == null ? Shapes.block() : chunk.getBlockState(pos).getCollisionShape(chunk, pos);
            var hit = shape.clip(start, end, pos);
            return hit == null ? null : (int)(start.distanceTo(hit.getLocation()) / step.length());
        }, level -> count);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (guiding()) {
            guide((ServerLevel)level(), cooldown%24==0);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ForageTime", cooldown);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        cooldown=tag.getInt("ForageTime");
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return doe() ? PyrionSounds.ANIMAL_DOE.get() : PyrionSounds.ANIMAL_TURTLE.get();
    }

    @Override public int getAmbientSoundInterval() { return 280; }
}
