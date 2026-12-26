package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

/** One summoned encounter. Driven exclusively from ClientTickEvent.Post. */
public final class TrailFight {
    private final LossaTrials site;
    private final AABB area;
    private final Class<? extends LivingEntity> type;
    private final String name;
    private LivingEntity boss;
    private LossaGuardian partner;
    private String action = "WAIT";
    private int ticks, swings, nextDrink, nextThrow, valveTicks;
    private boolean won;
    private float beforeRenew;
    private Vec3 shockGoal;
    private int reboundReady;
    private boolean nodeObstructed;
    private int wardMark = -1;
    private static final String PATTERN = System.getProperty("pyrion.trailPattern", "read");
    private static final boolean MISS_FIRST = Boolean.getBoolean("pyrion.missFirstCircuit");
    private int guardTicks, strafeTicks, circuits;

    private boolean fixed() {
        return !"read".equals(PATTERN) && (site == LossaTrials.GUARD || boss instanceof CrownStag);
    }

    public TrailFight(BlockPos seal) {
        site = LossaTrials.at(seal);
        if (site != null) {
            name = site.name();
            type = LossaGuardian.class;
            area = new AABB(site.center).inflate(32);
        } else if (CrownStone.SITE.equals(seal)) {
            name = "STAG";
            type = CrownStag.class;
            area = CrownStone.AREA;
        } else if (CrownStone.FORGE.equals(seal)) {
            name = "FORGE";
            type = ForgeGolem.class;
            area = CrownStone.FORGE_AREA;
        } else throw new IllegalArgumentException("Unknown trial seal " + seal);
    }

    public String label() {
        return name + "_" + action;
    }

    private boolean tracked() {
        return boss != null && !boss.isRemoved() && (site != LossaTrials.MARLIN
                || partner != null && !partner.isRemoved());
    }

    private void find(Minecraft mc) {
        for (var entity : mc.level.getEntitiesOfClass(type, area, LivingEntity::isAlive)) {
            if (site != null) {
                if (entity instanceof LossaGuardian g && site.matches(g)) {
                    if (g.duoSlot() == 1) partner = g;
                    else boss = g;
                }
            } else {
                boss = entity;
            }
        }
    }

    public boolean tick(Minecraft mc) {
        var p = mc.player;
        if (p != null && p.isDeadOrDying()) {
            release(mc);
            throw new IllegalStateException("Player died " + label() + " t=" + ticks + " swings=" + swings);
        }
        if (won) return true;
        if (!mc.isWindowActive() && mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null
                || mc.isPaused() || mc.getOverlay() != null) {
            release(mc);
            return false;
        }

        // An unloaded or abandoned encounter is never a kill. The twins die together.
        if (boss != null && boss.isDeadOrDying() && (site != LossaTrials.MARLIN
                || partner != null && partner.isDeadOrDying())) {
            System.out.println("TRAIL STYLE boss=" + name + " pattern=" + (fixed() ? PATTERN : "read")
                    + " blocking=" + guardTicks + " strafe=" + strafeTicks + " swings=" + swings + " circuits=" + circuits);
            won = true;
            action = "WIN";
            release(mc);
            return true;
        }
        if (!tracked()) find(mc);
        if (!tracked() || !(p.getInventory().getItem(0).getItem() instanceof SwordItem)) {
            release(mc);
            return false;
        }
        Enum<?> move = switch (boss) {
            case CrownStag stag -> stag.move();
            case ForgeGolem forge -> forge.move();
            case LossaGuardian g -> g.move();
            default -> throw new IllegalStateException("Unexpected trial boss " + boss);
        };
        if (move==StagMove.RENEW && !action.equals("RENEW")) beforeRenew=boss.getHealth();
        if (action.equals("RENEW") && move!=StagMove.RENEW)
            System.out.println("TRAIL RENEW before="+beforeRenew+" after="+boss.getHealth()+" max="+boss.getMaxHealth());
        if (boss instanceof CrownStag && !TrailClient.STAG_CHECK.isEmpty() && !action.equals(move.name()))
            System.out.println("TRAIL CAST " + move.name() + " t=" + ticks + " hp=" + p.getHealth()
                    + " boss=" + boss.getHealth() + " range=" + p.distanceTo(boss));
        if (site == LossaTrials.EEL && !action.equals(move.name())) {
            if (move != Move.SHOCK) shockGoal = null;
            if (move == Move.REBOUND) reboundReady = p.tickCount + 5;
            if (move == Move.CHARGE) {
                circuits++;
                chargeReady = p.tickCount + EEL_REACTION;
                if (MISS_FIRST && circuits == 1) System.out.println("TRAIL EEL MISS_FIRST t=" + ticks);
            }
            nodeObstructed = false;
            if (move == Move.CHARGE || move == Move.REBOUND || action.equals("CHARGE")) {
                System.out.println("TRAIL EEL " + action + " -> " + move + " t=" + ticks
                        + " gap=" + shockGap(p.getBoundingBox().getCenter()) + " hp=" + p.getHealth());
            }
        }
        if (!action.equals(move.name()) && (move == Move.BROKEN || action.equals("INFUSE")
                || action.equals("TIDECALL") || action.equals("RENEW")))
            System.out.println("TRAIL COUNTER " + name + " " + action + " -> " + move + " t=" + ticks);
        if (partner != null && ((LossaGuardian)boss).marked() != wardMark) {
            var lead = (LossaGuardian)boss;
            wardMark = lead.marked();
            System.out.println("TRAIL WARD mark=" + wardMark + " shield=" + lead.ward() + " t=" + ticks);
        }
        action = move.name();
        if (++ticks % 400 == 0) {
            System.out.println("TRAIL " + label() + " t=" + ticks + " hp=" + p.getHealth()
                    + " boss=" + boss.getHealth() + " air=" + p.getAirSupply() + " swings=" + swings);
        }
        if (p.isBlocking()) guardTicks++;
        if (mc.options.keyLeft.isDown()) strafeTicks++;
        TrailCombat.sample();
        act(mc, p, move);
        return false;
    }

    private boolean targetNode(int i) {
        // HUNT and FAN also call approachNode before the active plate has been announced.
        var guardian = (LossaGuardian)boss;
        return guardian.move() == Move.CHARGE
                ? ((LossaEel)guardian.behavior).activeNode(i) : LossaEel.node(i);
    }

    private Entity target(LocalPlayer p, Enum<?> move) {
        if (partner != null) {
            int mark = ((LossaGuardian)boss).marked();
            if (mark >= 0) return mark == 0 ? partner : boss;
            return p.distanceToSqr(partner) < p.distanceToSqr(boss) ? partner : boss;
        }
        if (site != LossaTrials.EEL) return boss;
        // Use the pickable segments positioned by the client from synced spine offsets.
        var links = ((LossaGuardian)boss).getParts();
        var eye = p.getEyePosition();
        Entity closest = boss;
        double best = move == Move.CHARGE ? Double.POSITIVE_INFINITY : boss.getBoundingBox().distanceToSqr(eye);
        for (int i = 0; i < links.length; i++) {
            if (!targetNode(i)) continue;
            double distance = links[i].getBoundingBox().distanceToSqr(eye);
            if (distance < best) {
                closest = links[i];
                best = distance;
            }
        }
        return closest;
    }

    private record Swim(Vec3 goal, boolean dodge) {}

    // Keep a margin for drift and the change of eye height when leaving sprint swimming.
    private double shockGap(Vec3 point) {
        var eel = (LossaGuardian)boss;
        var head = eel.getBoundingBox().getCenter();
        var fork = ((LossaEel)eel.behavior).fork();
        double lane = fork == null ? Double.POSITIVE_INFINITY : fork.gap(point.subtract(head));
        if (eel.move() == Move.REBOUND) return Math.min(lane, point.distanceTo(head) - LossaEel.REBOUND.clearance());
        double gap = Math.min(lane, point.distanceTo(head) - LossaEel.HEAD_RADIUS);
        var spike = eel.bladePoint(3);
        if ((eel.move() == Move.CHARGE || eel.move() == Move.SHOCK) && spike.lengthSqr() > 1) {
            gap = Math.min(gap, point.distanceTo(spike) - LossaRift.FIELD);
            var axis = spike.subtract(head);
            if (axis.lengthSqr() >= .01) {
                double t = Math.clamp(point.subtract(head).dot(axis) / axis.lengthSqr(), 0, 1);
                gap = Math.min(gap, point.distanceTo(head.add(axis.scale(t))) - LossaRift.BEAM);
            }
        }
        // All electrodes discharge on a miss, even those unavailable for interruption.
        var links = eel.getParts();
        for (int i = 0; i < links.length; i++) {
            if (LossaEel.node(i)) {
                double distance = point.distanceTo(links[i].getBoundingBox().getCenter());
                gap = Math.min(gap, distance - LossaEel.NODE_RADIUS);
            }
        }
        return gap;
    }

    // Try the shortest radial escape first, then test clear water above, below and around the reef.
    private Vec3 shockExit(LocalPlayer p, Vec3 here) {
        var outward = here.subtract(boss.getBoundingBox().getCenter()).normalize();
        var best = here;
        double bestGap = shockGap(here);
        for (double distance = 1; distance <= 10; distance += .5) {
            for (int i = -1; i < 18; i++) {
                Vec3 step = switch (i) {
                    case -1 -> outward.scale(distance);
                    case 0 -> new Vec3(0, distance, 0);
                    case 1 -> new Vec3(0, -distance, 0);
                    default -> new Vec3(0, 0, distance).yRot(i * Mth.PI / 8);
                };
                var goal = here.add(step);
                if (goal.y < site.bottom + 1 || goal.y > site.top - 1
                        || goal.subtract(site.center.getCenter()).horizontalDistance() > site.radius - 1
                        || !p.level().isWaterAt(BlockPos.containing(goal))) continue;
                double gap = shockGap(goal);
                if (gap <= bestGap || !p.level().noCollision(p, p.getBoundingBox().expandTowards(step))) continue;
                if (gap >= 1) return goal;
                best = goal;
                bestGap = gap;
            }
        }
        return best;
    }

    private Swim eelEscape(LocalPlayer p, LossaGuardian eel, int age) {
        var here = p.getBoundingBox().getCenter();
        var head = eel.getBoundingBox().getCenter();
        var move = eel.move();
        if (move == Move.AIM && age >= LossaEel.LOCK || move == Move.DASH) {
            // The head passes the ring. Stay on the same side of the frozen line through the dash.
            var side = LossaDuet.across(eel.bladePoint(0));
            double offset = here.subtract(eel.bladePoint(1)).dot(side);
            double sign = Math.abs(offset) > .3 ? Math.signum(offset)
                    : Math.copySign(1, site.center.getCenter().subtract(here).dot(side));
            var goal = here.add(side.scale(sign * Math.max(0, 4 - Math.abs(offset))));
            return new Swim(goal, Math.abs(offset) < 2 && (move == Move.DASH || age >= LossaEel.LOCK + 2));
        }
        if (move == Move.FAN && age < LossaEel.FAN.end()) {
            var delta = here.subtract(head);
            var axis = eel.bladePoint(0);
            if (delta.x * axis.x + delta.z * axis.z < -.8 || delta.horizontalDistance() > LossaEel.FAN_REACH + 1)
                return new Swim(here, false);
            double limit = LossaEel.FAN.clearance();
            double level = head.y + axis.y * delta.horizontalDistance();
            return new Swim(changeDepth(here, level, limit + 1.3),
                    age >= LossaEel.FAN.impact() - 5 && Math.abs(here.y - level) < limit + .3);
        }
        if (move == Move.REBOUND) {
            if (age >= LossaEel.REBOUND.end()) return null;
            if (age < 5 || p.tickCount < reboundReady) return new Swim(here, false);
        }
        if (move == Move.REBOUND || move == Move.SHOCK || move == Move.CHARGE && Move.CHARGE.ticks - age <= 26) {
            double gap = shockGap(here);
            if (gap > .85) return new Swim(here, false);
            if (shockGoal == null || shockGap(shockGoal) < .8) {
                shockGoal = shockExit(p, here);
                System.out.println("TRAIL EEL EXIT age=" + age + " move=" + move + " gap=" + gap
                        + " distance=" + here.distanceTo(shockGoal));
            }
            return new Swim(shockGoal, gap < .4 && here.distanceTo(shockGoal) > 1.5);
        }
        return null;
    }

    private int nodeIndex(Entity hit) {
        var links = ((LossaGuardian)boss).getParts();
        for (int i = 0; i < links.length; i++) {
            if (links[i] == hit && targetNode(i)) return i;
        }
        return -1;
    }

    // Leave the last swing before charge unused so both sword recovery and damage immunity expire.
    private void approachNode(Minecraft mc, LocalPlayer p, LossaGuardian eel, int age) {
        stopUse(mc);
        var node = target(p, Move.CHARGE);
        if (node == boss && eel.move() == Move.CHARGE) {
            steer(mc, p, eel.getBoundingBox().getCenter(), false, false, true);
            return;
        }
        var box = node.getBoundingBox();
        var aim = box.getCenter();
        // Shift the crosshair to the near edge if a neighbouring segment covers the centre.
        if (nodeObstructed) {
            var eye = p.getEyePosition();
            aim = new Vec3(Mth.clamp(eye.x, box.minX + .15, box.maxX - .15),
                    Mth.clamp(eye.y, box.minY + .15, box.maxY - .15),
                    Mth.clamp(eye.z, box.minZ + .15, box.maxZ - .15));
            if (aim.distanceToSqr(eye) < .1) aim = box.getCenter();
        }
        steer(mc, p, aim, false, true, false);
        if (p.getInventory().selected != 0) {
            p.getInventory().selected = 0;
            return;
        }
        if (eel.move() != Move.CHARGE || p.getAttackStrengthScale(.5f) < 1) return;
        mc.gameRenderer.pick(1);
        Entity hit = mc.hitResult instanceof EntityHitResult ray ? ray.getEntity() : null;
        int index = nodeIndex(hit);
        if (index < 0 || !p.canInteractWithEntity(hit, 0)) {
            nodeObstructed = !nodeObstructed && p.canInteractWithEntity(node, 0);
            return;
        }
        nodeObstructed = false;
        attack(mc, p, hit);
        System.out.println("TRAIL EEL SWING age=" + age + " node=" + index
                + " distance=" + p.getEyePosition().distanceTo(mc.hitResult.getLocation()));
    }

    private Vec3 changeDepth(Vec3 here, double level, double clearance) {
        boolean up = level - clearance < site.bottom + 2
                || level + clearance < site.top - 1 && here.y >= level;
        double shift = up ? Math.max(0, level + clearance - here.y)
                : Math.min(0, level - clearance - here.y);
        return here.add(0, shift, 0);
    }

    private Swim duetEscape(LocalPlayer p, LossaGuardian lead) {
        var here = p.getBoundingBox().getCenter();
        int age = (int)lead.elapsed(0);
        var cue = LossaDance.beat(lead.move(), age);
        if (cue != null) {
            if (age <= cue.warning() && cue != LossaDance.TURN_AGAIN) return null;
            var normal = lead.bladePoint(1);
            if (normal.lengthSqr() < .5) return null;
            var origin = lead.bladePoint(0);
            double offset = here.subtract(origin).dot(normal);
            double side = Math.abs(offset) > .4 ? Math.signum(offset)
                    : origin.y > site.center.getY() ? -1 : 1;
            var goal = here.add(normal.scale(side * Math.max(0, 3.3 - Math.abs(offset))));
            // Both inside turns use the same plane. Save stamina until a hit is imminent.
            return new Swim(goal, cue.impact() - age <= 5 && Math.abs(offset) < cue.clearance() + .45);
        }

        // Either slot can own the inner sweep while the other launches blades.
        if (incomingBlade(p, lead) || incomingBlade(p, partner)) {
            return new Swim(changeDepth(here, here.y, 2.5), true);
        }
        var dancer = lead.move().blades() > 0 ? partner : lead;
        int time = (int)dancer.elapsed(0);
        if (dancer.move() == Move.TAIL_SWEEP && time >= LossaDuet.WIND && time < LossaDuet.END) {
            var center = dancer.getBoundingBox().getCenter();
            var delta = here.subtract(center);
            if (delta.horizontalDistance() <= LossaDuet.REACH + 2) {
                return new Swim(changeDepth(here, center.y, 3.5),
                        time >= LossaDuet.SWING - 5 && Math.abs(delta.y) < LossaDuet.TAIL.clearance() + .5);
            }
        }
        if (dancer.move() == Move.SPIRAL) {
            for (int i = 0; i < LossaJets.COUNT; i++) {
                float t = LossaJets.time(time + 4, i);
                var origin = dancer.bladePoint(0);
                var jet = origin.add(LossaJets.offset(dancer.bladePoint(1), i, t));
                if (LossaJets.touches(t, here.subtract(jet))) return new Swim(origin, true);
            }
        }
        return null;
    }

    private static boolean incomingBlade(LocalPlayer p, LossaGuardian dancer) {
        var here = p.getBoundingBox().getCenter();
        int time = (int)dancer.elapsed(0);
        for (int i = 0; i < dancer.move().blades(); i++) {
            int flight = time - LossaDuet.fire(i);
            if (flight < 0) continue;
            var path = dancer.bladePoint(i * 2 + 1);
            var relative = here.subtract(dancer.bladePoint(i * 2));
            for (int ahead = 0; ahead <= 4; ahead++) {
                var projected = relative.add(p.getDeltaMovement().scale(ahead));
                if (LossaBlade.hits(path, flight + ahead, projected)
                        || LossaBlade.hits(path, flight + ahead, relative)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final int EEL_REACTION = Integer.getInteger("pyrion.eelReaction", 0);
    private int chargeReady;

    private boolean swimResponse(Minecraft mc, LocalPlayer p, LossaGuardian g) {
        int age = (int)g.elapsed(0);
        var move = g.move();
        // Stay in melee through the first discharge, then allow normal recovery and escape.
        if (site == LossaTrials.EEL && MISS_FIRST && circuits == 1 && (move == Move.CHARGE || move == Move.SHOCK)) {
            stopUse(mc);
            descend(mc, false);
            steer(mc, p, g.getBoundingBox().getCenter(), false, false, false);
            return true;
        }
        Swim swim = partner != null ? duetEscape(p, g) : eelEscape(p, g, age);
        if (swim == null) {
            descend(mc, false);
            if (site == LossaTrials.EEL && EEL_REACTION > 0 && move == Move.CHARGE && p.tickCount < chargeReady) {
                // Keep the previous gaze and drift. Don't turn toward a new target before noticing the cue.
                stopUse(mc);
                return true;
            }
            if (site == LossaTrials.EEL && (move == Move.CHARGE
                    || EEL_REACTION == 0 && (move == Move.HUNT || move == Move.FAN) && move.ticks - age <= 10)) {
                approachNode(mc, p, g, age);
                return true;
            }
            return false;
        }

        stopUse(mc);
        var delta = swim.goal.subtract(p.getBoundingBox().getCenter());
        boolean vertical = delta.horizontalDistance() < .5;
        // Keep the threat in view while ascending, descending or waiting out a live hit.
        steer(mc, p, vertical ? g.getBoundingBox().getCenter() : swim.goal, false, true, vertical);
        mc.options.keyJump.setDown(delta.y > .4);
        descend(mc, delta.y < -.4);
        if (swim.dodge) TrailCombat.dodge(p.tickCount);
        return true;
    }

    private static void descend(Minecraft mc, boolean down) {
        var key = mc.options.keyShift;
        if (mc.options.toggleCrouch().get()) {
            if (key.isDown() != down) key.setDown(true);
        } else key.setDown(down);
    }

    private Vec3 escape(LocalPlayer p) {
        if (boss instanceof ForgeGolem forge && forge.move().transforming()) {
            for (var beat:forge.move().combo.beats()){
                int until=beat.cue().impact()-(int)forge.elapsed(0);
                if(until<0 || until>33) continue;
                var center=Vec3.atBottomCenterOf(CrownStone.FLOOR_CENTER);
                var here=p.position().subtract(center);
                var spots=forge.wave(beat.cue().pulse());
                if(!ForgeSalvo.hits(spots,here.x,0,here.z))return null;
                for(double r=.45;r<9;r+=.35) for(int i=0;i<32;i++){
                    var path=new Vec3(0,0,r).yRot((float)(i*Math.PI/16));
                    var goal=here.add(path);
                    if (spots.stream().noneMatch(s -> Math.hypot(goal.x-s.x(),goal.z-s.z())<ForgeSalvo.RADIUS+.72))
                        return p.getEyePosition().add(path);
                }
            }
        }
        if (!(boss instanceof LossaGuardian g)) return null;
        int age = (int)g.elapsed(0);
        var move = g.move();
        if (site == LossaTrials.GUARD && (move == Move.SHELL && age >= 23
                || move == Move.WAVE && age < (g.doubleWave() ? 26 : 8))) {
            return g.getBoundingBox().getCenter().add(0, -4.2, 0);
        }
        return null;
    }

    private void act(Minecraft mc, LocalPlayer p, Enum<?> move) {
        if ((site == LossaTrials.EEL || partner != null) && swimResponse(mc, p, (LossaGuardian)boss)) return;
        if (boss instanceof ForgeGolem forge && move == WardenMove.INFUSE && forge.hasValve()
                && forge.elapsed(0) < WardenMove.IGNITION) {
            stopUse(mc);
            p.getInventory().selected = 0;
            var valve = forge.valve();
            boolean onPlate = p.onGround() && ForgeCourt.onValve(valve, p.position());
            valveTicks = onPlate ? valveTicks + 1 : 0;
            if (valveTicks == 1 || valveTicks == ForgeCourt.HOLD_TICKS)
                System.out.println("TRAIL VALVE " + valve + " held=" + valveTicks + " age=" + forge.elapsed(0));
            steer(mc, p, Vec3.atBottomCenterOf(valve).add(0, p.getEyeHeight(), 0), false, true, onPlate);
            return;
        }
        valveTicks = 0;
        var away = fixed() ? null : escape(p);
        // Track the diving head from the current depth until the line locks.
        boolean watchDive = site == LossaTrials.EEL && (move == Move.ABYSS || move == Move.AIM);
        var target = watchDive ? boss : target(p, move);
        var goal = target.getBoundingBox().getCenter();
        boolean reposition = away != null;
        boolean shelter = move == Move.TIDECALL || move == Move.RUPTURE;
        if (away != null) goal = away;
        else if (shelter) {
            // Swim to the downstream side before turning to face the exposed core.
            var tide = ((LossaGuardCombat)((LossaGuardian)boss).behavior).tide;
            var offset = p.getBoundingBox().getCenter().subtract(goal);
            var wake = tide.flow().scale(2.4);
            reposition = !tide.sheltered(offset) || offset.dot(tide.flow()) < .6 || offset.distanceTo(wake) > 1.2 || offset.length() > 2.85;
            goal = reposition ? goal.add(wake) : tide.coreCenter(1);
        }
        if (site == LossaTrials.GUARD)
            descend(mc, shelter && reposition && goal.y < p.getBoundingBox().getCenter().y - .45);
        boolean salvo=move instanceof WardenMove w && w.transforming();
        boolean throwFruit = move == StagMove.RENEW && (TrailClient.STAG_CHECK.isEmpty()
                || "fruit".equals(TrailClient.STAG_CHECK)) && p.getInventory().getItem(4).is(Pyrion.RESONANT_FRUIT.get());
        boolean hold = throwFruit || boss instanceof CrownStag && "hold".equals(TrailClient.STAG_CHECK);
        boolean circle = fixed() ? "orbit".equals(PATTERN) && !shelter
                : site == null && !salvo && move != WardenMove.INFUSE;
        steer(mc, p, goal, !hold && circle, reposition,
                watchDive || (shelter || salvo) && !reposition);
        if (boss instanceof CrownStag stag && "retreat".equals(TrailClient.STAG_CHECK)
                && (move == StagMove.RENEW && stag.elapsed(0)>=StagMove.ROOT_WARNING+8
                || move == StagMove.REND && stag.elapsed(0)<63)) {
            stopUse(mc);
            mc.options.keyUp.setDown(false);
            mc.options.keyLeft.setDown(false);
            mc.options.keyDown.setDown(p.distanceTo(stag)<7.6);
            int age=(int)stag.elapsed(0);
            mc.options.keyJump.setDown(move==StagMove.REND && age>=52 && age<=54);
            if (move==StagMove.REND && (age==19 || age>=55 && age<=61))
                System.out.println("TRAIL EXIT age="+age+" range="+p.distanceTo(stag)+" height="+(p.getY()-stag.getY()));
            return;
        }
        boolean guard=false;
        if(!fixed() && !hold && boss instanceof CrownStag stag && stag.move().impact>0 &&
                stag.move().impact-(int)stag.elapsed(0)==3) TrailCombat.dodge(p.tickCount);
        if (!fixed() && boss instanceof CrownStag stag && move == StagMove.BOUND) {
            int until = StagMove.BOUND.secondHit() - (int)stag.elapsed(0);
            if (until >= 3 && until <= 5) mc.options.keyJump.setDown(true);
        }
        if(boss instanceof ForgeGolem forge){
            for(var beat:forge.move().combo.beats()){
                int until=beat.cue().impact()-(int)forge.elapsed(0);
                if(until < -2 || until>6) continue;
                if(beat.kind()==WardenMove.Edge.LOW_EDGE) {
                    if(until>=3 && until<=5) mc.options.keyJump.setDown(true);
                } else if(BossBalance.hit(forge.move(),beat)==BossBalance.Hit.UNBLOCKABLE){
                    if(until==3) TrailCombat.dodge(p.tickCount);
                } else {
                    guard=true;
                    if(until==3 && beat.kind()==WardenMove.Edge.RED) TrailCombat.dodge(p.tickCount);
                }
            }
        }
        if (throwFruit || shelter) stopUse(mc);
        if (p.isUsingItem() && p.getUsedItemHand() == MAIN_HAND) {
            mc.options.keyUse.setDown(true);
            return;
        }
        var inv = p.getInventory();
        if (inv.selected != 0) {
            stopUse(mc);
            inv.selected = 0;
            return;
        }
        if (throwFruit) {
            if (((CrownStag)boss).elapsed(0) < 25 || ticks < nextThrow || p.distanceTo(boss) > 6
                    || !p.hasLineOfSight(boss)) return;
            nextThrow = ticks + 22;
            inv.selected=4;
            mc.gameMode.useItem(p, MAIN_HAND);
            System.out.println("TRAIL THROW t="+ticks+" range="+p.distanceTo(boss));
            return;
        }
        // Tide vials consume instantly on the server. Allow time for the effect packet.
        if (site != null && ticks >= nextDrink && !p.hasEffect(MobEffects.WATER_BREATHING)
                && inv.getItem(3).is(Infusion.TIDE.vial.get())
                && !p.getCooldowns().isOnCooldown(inv.getItem(3).getItem())) {
            stopUse(mc);
            inv.selected = 3;
            mc.gameMode.useItem(p, MAIN_HAND);
            nextDrink = ticks + 10;
            return;
        }
        if (reposition) {
            if(site!=null && goal.distanceTo(p.getEyePosition())>2.6)TrailCombat.dodge(p.tickCount);
            stopUse(mc);
            return;
        }
        if (shelter && (move == Move.RUPTURE || !((LossaGuardian)boss).getParts()[0].isPickable())) return;
        if (!shelter && !salvo && p.getFoodData().needsFood() && (p.getHealth() < 19 || p.getFoodData().getFoodLevel()<17) && (inv.getItem(1).is(Items.COOKED_BEEF) || inv.getItem(1).is(Items.COOKED_PORKCHOP))
                && move != Move.CHARGE && move != WardenMove.INFUSE && move != StagMove.RENEW) {
            stopUse(mc);
            inv.selected = 1;
            mc.gameMode.useItem(p, MAIN_HAND);
            mc.options.keyUse.setDown(p.isUsingItem());
            return;
        }

        // Refresh the normal crosshair ray after turning. Never attack through an obstruction.
        mc.gameRenderer.pick(1);
        Entity hit = mc.hitResult instanceof EntityHitResult ray ? ray.getEntity() : null;
        boolean inReach = hit != null && (hit == target || hit == boss && partner == null
                || hit instanceof PartEntity<?> part && part.getParent() == boss)
                && p.canInteractWithEntity(hit, 0);
        boolean immune = move == Move.RUPTURE || move == StagMove.EVOLVE
                || boss instanceof ForgeGolem forge && (forge.wakeAge(0) < ForgeGolem.WAKE_TICKS
                || forge.move().transforming());
        // Fixed styles keep the same rhythm regardless of the incoming attack. Preserve objective interactions.
        if (fixed() && !hold && !shelter && inReach) {
            int period = "brace".equals(PATTERN) ? 24 : 16;
            guard = ticks % period != 0;
        }
        if (inReach && !guard && !immune && p.getAttackStrengthScale(.5f) >= 1) {
            attack(mc, p, hit);
        } else if (!shelter && !hold && (guard || inReach) && p.getOffhandItem().getItem() instanceof ShieldItem
                && !p.getCooldowns().isOnCooldown(p.getOffhandItem().getItem())) {
            if (!p.isUsingItem()) mc.gameMode.useItem(p, OFF_HAND);
            mc.options.keyUse.setDown(p.isUsingItem());
        } else stopUse(mc);
    }

    private void attack(Minecraft mc, LocalPlayer p, Entity hit) {
        stopUse(mc);
        mc.gameMode.attack(p, hit);
        p.swing(MAIN_HAND);
        swings++;
    }

    private static void steer(Minecraft mc, LocalPlayer p, Vec3 goal, boolean circle,
                              boolean reposition, boolean hold) {
        var look = goal.subtract(p.getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-look.x, look.z));
        p.setYRot(p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()));
        p.setXRot((float)-Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        var delta = goal.subtract(p.getBoundingBox().getCenter());
        boolean swim = p.isInWater();
        double distance = swim ? delta.length() : delta.horizontalDistance();
        boolean advance = !hold && distance > (swim ? (reposition ? .75 : 1.6) : (reposition ? .3 : 3.25));
        var keys = mc.options;
        keys.keyUp.setDown(advance);
        keys.keyLeft.setDown(circle && distance < 4.1);
        keys.keyDown.setDown(!swim && circle && distance < 2.75);
        keys.keyJump.setDown(swim ? !hold && delta.y > .5 : p.horizontalCollision && advance);
        boolean sprint = advance && !p.isUsingItem() && p.getFoodData().getFoodLevel() > 6;
        sprint(mc, sprint);
    }

    private static void sprint(Minecraft mc, boolean down) {
        var key = mc.options.keySprint;
        if (mc.options.toggleSprint().get()) {
            if (key.isDown() != down) key.setDown(true);
        } else key.setDown(down);
    }

    private static void stopUse(Minecraft mc) {
        mc.options.keyUse.setDown(false);
        if (mc.gameMode != null && mc.player != null && mc.player.isUsingItem()) {
            mc.gameMode.releaseUsingItem(mc.player);
        }
    }

    public void release(Minecraft mc) {
        var keys = mc.options;
        keys.keyUp.setDown(false);
        keys.keyLeft.setDown(false);
        keys.keyJump.setDown(false);
        keys.keyDown.setDown(false);
        sprint(mc, false);
        if (site != null) descend(mc, false);
        stopUse(mc);
    }
}
