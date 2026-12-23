package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.boss.RigMotion;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

final class LossaEelModel {
    private static final int[] SIDES = {-1, 1};

    static void build(PartDefinition assembly) {
        var root = assembly.addOrReplaceChild("face", CubeListBuilder.create(), PartPose.ZERO);
        // The trailing rim sits over the first collar. The nose steps down towards the bite.
        root.addOrReplaceChild("skull", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -5, -6, 14, 9, 13)
                .texOffs(6, 0).addBox(-6, -6.3f, -7, 12, 3, 14)
                .texOffs(22, 2).addBox(-5, -4, -13, 10, 5, 8)
                .texOffs(4, 7).addBox(-4, -2.8f, -15, 8, 4, 4)
                .texOffs(16, 2).addBox(-3, -5.1f, -11, 6, 2, 6)
                .texOffs(84, 21).addBox(-4.4f, .94f, -14.7f, 8.8f, 1, 10)
                .texOffs(12, 0).addBox(-2, -7.2f, -5, 4, 2, 12)
                .texOffs(4, 42).addBox(-.65f, -8.3f, -2, 1.3f, 2, 10)
                .texOffs(12, 13).addBox(-5, 3, -1, 10, 2.5f, 8), PartPose.ZERO);
        var jaw = root.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(8, 6).addBox(-4.5f, 0, -14, 9, 2.5f, 16)
                .texOffs(16, 18).addBox(-3, 2.4f, -12, 6, 1, 11)
                .texOffs(84, 22).addBox(-3.5f, -.45f, -13, 7, .6f, 12)
                .texOffs(4, 6).addBox(-3.5f, -.3f, -15, 7, 2, 2),
                PartPose.offset(0, 2.45f, -.55f));
        var throat = root.addOrReplaceChild("throat", CubeListBuilder.create()
                .texOffs(84, 24).addBox(-3.6f, -1, -5, 7.2f, 3, 6)
                .texOffs(4, 3).addBox(-2, 1.7f, -5.5f, 4, 1, 5), PartPose.offset(0, 2, -3));
        for (int side : SIDES) {
            root.addOrReplaceChild("eye" + side, CubeListBuilder.create()
                    .texOffs(84, 22).addBox(-1, -2, -3, 2, 4, 6)
                    .texOffs(84, 0).addBox(-1 + side * .32f, -1, -2, 2, 2, 3)
                    .texOffs(84, 24).addBox(-.5f + side, -1, -1.5f, 1, 2, 1)
                    .texOffs(4, 43).addBox(-1, -3, -3.5f, 2, 1, 8),
                    PartPose.offsetAndRotation(6.2f * side, -2.2f, -6, .19f, side * .54f, 0));
            root.addOrReplaceChild("brow" + side, CubeListBuilder.create()
                    .texOffs(9, 0).addBox(-1.5f, -1, -5, 3, 2, 12)
                    .texOffs(20, 2).addBox(-1, -1.8f, 0, 2, 1, 9)
                    .texOffs(84, 46).addBox(-.5f, -1.9f, 5, 1, 1, 5),
                    PartPose.offsetAndRotation(side * 5, -5, -5, .18f, side * .29f, -side * .21f));
            throat.addOrReplaceChild("hook" + side, CubeListBuilder.create()
                    .texOffs(8, 82).addBox(-.5f, -2, -1, 1, 2, 1),
                    PartPose.offsetAndRotation(side * 2.5f, 0, -4, -.24f, 0, 0));
            for (int k = 0; k < 5; k++) {
                float length = k == 0 ? 3.8f : k == 2 ? 2.7f : 1.7f;
                var fang = CubeListBuilder.create().texOffs(0, 83).addBox(-.55f, 0, -.55f, 1.1f, length, 1.1f);
                if (k == 0) fang.texOffs(3, 82).addBox(-.32f, length, -.12f, .64f, 1.2f, .65f);
                root.addOrReplaceChild("fang" + side + "_" + k, fang,
                        PartPose.offsetAndRotation(side * (k == 0 ? 4 : 4.6f), .72f, -14 + k * 1.88f, .23f, 0, -.12f * side));
                jaw.addOrReplaceChild("tooth" + side + "_" + k, CubeListBuilder.create()
                        .texOffs(12, 82).addBox(-.45f, -1.7f, -.5f, .9f, 2, 1),
                        PartPose.offsetAndRotation(side * 3.35f, .2f, -12.4f + k * 1.94f, -.26f, 0, 0));
            }
            crown(assembly, root, side);
        }
    }

    private static void crown(PartDefinition assembly, PartDefinition root, int side) {
        // Paired swept horns form a lyre above the folded opercula.
        var horn = assembly.addOrReplaceChild("ray" + side, CubeListBuilder.create()
                .texOffs(5, 0).addBox(-1.35f, -1.6f, -1, 2.7f, 3, 9)
                .texOffs(11, 42).addBox(-.7f, -2, 0, 1.4f, 1, 9)
                .texOffs(8, 3).addBox(-1, -1.1f, 8, 2, 2, 5), PartPose.offset(side * 4, -5, -2));
        horn.addOrReplaceChild("hook", CubeListBuilder.create()
                .texOffs(7, 42).addBox(-.72f, -.65f, -.8f, 1.44f, 1.3f, 5)
                .texOffs(84, 46).addBox(-.38f, -.35f, 4, .76f, .7f, 3),
                PartPose.offsetAndRotation(0, 0, 12.5f, -.28f, -.38f * side, 0));
        root.addOrReplaceChild("slit" + side, CubeListBuilder.create()
                .texOffs(84, 24).addBox(-.5f, -3, -2, 1, 6, 4)
                .texOffs(84, 74).addBox(-.5f + side * .2f, -2, -1, 1, 4, 1)
                .texOffs(84, 48).addBox(-.5f + side * .2f, -1, 1, 1, 3, 1),
                PartPose.offsetAndRotation(side * 6.85f, -.75f, -.5f, -.32f, 0, 0));
        for (int i = 0; i < 3; i++) {
            root.addOrReplaceChild("cheek" + side + "_" + i, CubeListBuilder.create()
                    .texOffs(6 + 7 * i, 6).addBox(-.7f, -3.5f, -.5f, 1.4f, 7, 3)
                    .texOffs(4 + 5 * i, 13).addBox(-.52f, -2.5f, 2.5f, 1.04f, 5, 2),
                    PartPose.offsetAndRotation(side * (6.82f - .18f * i), -.5f, i * 2.6f, -.28f, 0, 0));
        }
        var fin = assembly.addOrReplaceChild("ear" + side, CubeListBuilder.create()
                .texOffs(0, 42).addBox(-.32f, -5, 0, .64f, 9, 9)
                .texOffs(4, 0).addBox(-.82f, -5.7f, 0, 1.64f, 1.4f, 10)
                .texOffs(84, 47).addBox(-.52f, -.5f, 0, 1.04f, 1, 10)
                .texOffs(9, 1).addBox(-.6f, 3, 0, 1.2f, 1.2f, 9),
                PartPose.offset(side * 7, -.55f, 2));
        var tip = fin.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(9, 44).addBox(-.29f, -5, 0, .58f, 6, 6)
                .texOffs(6, 1).addBox(-.6f, -5.5f, 0, 1.2f, 1, 8)
                .texOffs(84, 47).addBox(-.38f, 0, 0, .76f, .76f, 7), PartPose.offset(0, 0, 9));
        tip.addOrReplaceChild("pennant", CubeListBuilder.create()
                .texOffs(16, 44).addBox(-.23f, -.55f, 0, .46f, 3, 5)
                .texOffs(84, 46).addBox(-.34f, -.73f, 0, .68f, .66f, 8),
                PartPose.offset(0, -5, 6));
        fin.addOrReplaceChild("lobe", CubeListBuilder.create()
                .texOffs(15, 44).addBox(-.35f, 0, 0, .7f, 3, 7)
                .texOffs(84, 47).addBox(-.65f, 3, 0, 1.3f, .8f, 11), PartPose.offset(0, 3.5f, 1));
    }

    static ModelPart vertebra(boolean node, boolean tail) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Dark flexible joint, overlapping dorsal shield and a narrower pale keel.
        root.addOrReplaceChild("scales", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6.2f, -4.8f, -8, 12.4f, 9.6f, 16)
                .texOffs(12, 0).addBox(-4.7f, -6.1f, -7.6f, 9.4f, 2, 14)
                .texOffs(8, 12).addBox(-4.8f, 4.4f, -7.5f, 9.6f, 1.5f, 14)
                .texOffs(9, 1).addBox(-3, -6.75f, -4, 6, 1.5f, 11)
                .texOffs(0, 42).addBox(-.55f, -7.1f, -6, 1.1f, 1, 13), PartPose.ZERO);
        for (int side : SIDES) {
            // Broad leading scute and a smaller shingle riding over the following joint.
            root.addOrReplaceChild("shield" + side, CubeListBuilder.create()
                    .texOffs(8, 3).addBox(-1.6f, -2.6f, -6, 3.2f, 5.2f, 12)
                    .texOffs(18, 4).addBox(-1.2f, -2.1f, 6, 2.4f, 3.6f, node ? 1 : 4),
                    PartPose.offsetAndRotation(side * 5.28f, -3.25f, 0, .12f, side * .06f, side * .64f));
            root.addOrReplaceChild("flank" + side, CubeListBuilder.create()
                    .texOffs(6, 9).addBox(-.85f, -2, -6, 1.7f, 4, node ? 8 : 12)
                    .texOffs(14, 16).addBox(-.6f, 2, -4, 1.2f, 2, 8),
                    PartPose.offsetAndRotation(side * 6.14f, .92f, -1, .18f, side * .07f, side * .15f));
            if (!node && !tail) {
                var fin = root.addOrReplaceChild("fin" + side, CubeListBuilder.create()
                        .texOffs(12, 43).addBox(-.3f, 0, 0, .6f, 3, 9)
                        .texOffs(5, 2).addBox(-.56f, 2.8f, 0, 1.12f, 1, 11),
                        PartPose.offset(side * 5.6f, 2.8f, -3));
                fin.addOrReplaceChild("tip", CubeListBuilder.create()
                        .texOffs(6, 45).addBox(-.26f, -1.5f, 0, .52f, 2, 5)
                        .texOffs(84, 45).addBox(-.33f, .25f, 0, .66f, .65f, 7),
                        PartPose.offset(0, 3, 9));
            }
        }
        if (node) electrode(root);
        if (tail) {
            var paddle = root.addOrReplaceChild("paddle", CubeListBuilder.create()
                    .texOffs(8, 1).addBox(-2, -5, -1, 4, 10, 8)
                    .texOffs(6, 41).addBox(-1, -7, 3, 2, 14, 8), PartPose.offset(0, 0, 5));
            for (int side : SIDES) {
                // A long upper pennon and a shorter counter-lobe open on the braking stroke.
                int reach = side < 0 ? 15 : 10;
                var fluke = paddle.addOrReplaceChild("fluke" + side, CubeListBuilder.create()
                        .texOffs(16, 44).addBox(-.65f, -3.5f, 0, 1.3f, 7, reach)
                        .texOffs(8, 1).addBox(-.85f, side * 3 - .65f, 0, 1.7f, 1.3f, reach + 2),
                        PartPose.offset(0, side * 3.6f, 6));
                fluke.addOrReplaceChild("tip", CubeListBuilder.create()
                        .texOffs(0, 45).addBox(-.46f, -2, 0, .92f, 4, 7)
                        .texOffs(84, 47).addBox(-.38f, side * 1.6f, 5, .76f, .7f, side < 0 ? 7 : 3),
                        PartPose.offset(0, side * 1.4f, reach));
            }
        }
        return LayerDefinition.create(mesh, 128, 128).bakeRoot();
    }

    private static void electrode(PartDefinition root) {
        // The renderer moves all three pivots to the pickable end of the segment.
        // A dark socket surrounds each bright slit even when the membranes fan out.
        for (int side : SIDES) {
            root.addOrReplaceChild("gill" + side, CubeListBuilder.create()
                    .texOffs(84, 21).addBox(-1, -4, -4, 2, 8, 8)
                    .texOffs(84, 46).addBox(-1 + side * .3f, -3, -3, 2, 6, 6)
                    .texOffs(84, 23).addBox(-1 + side * .5f, -2, -2, 2, 4, 4)
                    .texOffs(84, 72).addBox(-1 + side * .8f, -1, -3, 2, 2, 6)
                    .texOffs(84, 73).addBox(-1 + side * .9f, -2, -1, 2, 4, 2),
                    PartPose.offsetAndRotation(7 * side, 0, 0, Mth.PI / 4, 0, 0));
        }
        root.addOrReplaceChild("spine", CubeListBuilder.create()
                .texOffs(12, 44).addBox(-1.5f, -4, -3, 3, 5, 6)
                .texOffs(84, 23).addBox(-1, -6, -2, 2, 3, 4)
                .texOffs(84, 70).addBox(-1.25f, -5, -1, 2.5f, 4, 2)
                .texOffs(84, 73).addBox(-1, -7, -2, 2, 1, 4),
                PartPose.offsetAndRotation(0, -6, 0, -.6f, 0, 0));
    }

    // Relative to launch so a delayed fin can still sample the last few ticks of AIM.
    private static final int AIM = -Move.AIM.ticks, DIVE = AIM - Move.ABYSS.ticks;
    private static final int LOCK = AIM + LossaEel.LOCK, BITE = Move.DASH.ticks;
    private static final Curve.Track PITCH = new Curve.Track(
            DIVE, 0, DIVE + 10, .21f, AIM - 14, .08f, AIM, -.13f,
            LOCK, 0, -5, .09f, 3, -.15f, BITE, 0, BITE + 5, -.09f, BITE + 8, .12f, BITE + 16, 0);
    private static final Curve.Track GAPE = new Curve.Track(
            AIM, 0, LOCK, .25f, -3, .16f, 6, .60f, BITE, 0, BITE + 4, .84f,
            BITE + 7.5f, -.08f, BITE + 11, -.06f, BITE + 14, .08f, BITE + 18, 0);
    private static final Curve.Track RUFF = new Curve.Track(
            DIVE, 0, DIVE + 10, -.26f, AIM - 14, -.24f, AIM, .13f,
            LOCK, .38f, -3, .17f, 4, -.30f, BITE - 5, 0, BITE, 0,
            BITE + 6, .46f, BITE + 13, 0);
    private static final Curve.Track TURN = new Curve.Track(
            0, 0, .25f, -.26f, .64f, .82f, .81f, .65f, 1, 0);

    private static final Curve.Track FLARE = new Curve.Track(
            0, 0, 10, -.22f, 17, .09f, LossaEel.FAN.impact(), .55f,
            26, .75f, LossaEel.FAN.end(), .56f, Move.FAN.ticks - 3, 0);

    // The last two crests coincide with the return sounds, 12 and 5 ticks before discharge.
    private static final Curve.Track POWER = new Curve.Track(
            0, .36f, 16, .63f, 22, .53f, 36, .88f, 39, .74f, 43, .98f, 45, .89f, 48, 1);
    private static final Curve.Track DROP = new Curve.Track(
            0, 0, 2, -.14f, 7, 1, 12, .78f, 20, .86f, Move.RECOVER.ticks - 5, 0);

    static float charge(LossaGuardian boss, float partial) {
        return switch (boss.move()) {
            case HUNT, COIL, FAN -> .36f * LossaEel.curl(boss.move(), boss.elapsed(partial));
            case CHARGE -> POWER.at(48 * boss.progress(partial));
            case REBOUND -> Curve.hold(boss.elapsed(partial), 0, 17, 20, 27);
            case SHOCK -> 1 - Curve.ease(boss.elapsed(partial), 1, Move.SHOCK.ticks);
            default -> 0;
        };
    }

    // Fold into the channel, open past its lip, then streamline again for the rush.
    private static float tuck(Move move, float age) {
        return switch (move) {
            case ABYSS -> Curve.hold(age, 2, 16, Move.ABYSS.ticks - 31, Move.ABYSS.ticks - 10);
            case AIM -> Curve.ease(age, LossaEel.LOCK, Move.AIM.ticks);
            case DASH -> Curve.hold(age, LOCK, 0, 6, Move.DASH.ticks);
            default -> 0;
        };
    }

    record Swim(float phase, Move foldMove, float age, float energy, float slack, float effort) {
        static Swim sample(LossaGuardian boss, LossaEel eel, float partial) {
            float power = charge(boss, partial);
            float slack = eel.interrupted() ? Mth.sin(boss.progress(partial) * Mth.PI) : 0;
            // Only the enraged coil follows a rush. A calm coil continues ordinary swimming.
            Move foldMove = boss.move() == Move.COIL && !boss.enraged() ? Move.SWIM : boss.move();
            return new Swim((boss.tickCount + partial) * .215f, foldMove, boss.elapsed(partial),
                    power, slack, (1 - .64f * power) * (1 - .7f * slack));
        }

        // The tail clears the lip after the head. Preserve that delay across move boundaries.
        float fold(int index) {
            float t = age - .48f * index;
            if (t < 0 && (foldMove == Move.HUNT || foldMove == Move.COIL || foldMove == Move.BITE))
                return tuck(Move.DASH, Move.DASH.ticks + t);
            return tuck(foldMove, t);
        }

        float stroke(int index) { return phase - .67f * index; }

        void pose(ModelPart part, int index, boolean tail, float end) {
            float wave = stroke(index);
            float tuck = fold(index);
            float sway = Mth.sin(wave) * effort;
            float lift = Mth.cos(wave - .7f) * effort;
            if (LossaEel.node(index)) {
                // Keep each socket centred on the end of its span as the overlap changes.
                var spine = part.getChild("spine");
                spine.z = end;
                spine.xRot = -.6f + energy * .57f + .11f * lift - .75f * slack;
                spine.yScale = .76f + energy * .52f;
                for (int side : SIDES) {
                    var gill = part.getChild("gill" + side);
                    gill.z = end;
                    gill.yRot = side * (.42f * energy - .33f * slack + .085f * lift);
                    gill.xRot = Mth.PI * .25f + .08f * sway;
                    gill.zScale = 1 + .21f * energy;
                }
            } else if (tail) {
                var paddle = part.getChild("paddle");
                paddle.yRot = -.53f * Mth.sin(wave - .86f) * effort;
                paddle.xRot = .07f + .18f * lift;
                paddle.zRot = .24f * sway;
                for (int side : SIDES) {
                    var fluke = paddle.getChild("fluke" + side);
                    fluke.xRot = -side * (.46f + .12f * lift - .25f * tuck + .14f * energy);
                    fluke.yRot = -.24f * Mth.sin(wave - 1.54f + .28f * side) * effort;
                    var tip = fluke.getChild("tip");
                    tip.xRot = side * (.29f + .09f * sway);
                    tip.yRot = -.29f * Mth.sin(wave - 2.28f + .34f * side) * effort;
                }
            } else {
                float shoulder = 1 - Curve.ease(index, 0, 5);
                for (int side : SIDES) {
                    var fin = part.getChild("fin" + side);
                    float catchWater = .5f + .5f * Mth.sin(wave + .6f * side);
                    fin.yScale = .68f + .53f * shoulder;
                    fin.zScale = .71f + .62f * shoulder;
                    fin.yRot = side * (.29f + .33f * shoulder + .17f * catchWater * effort
                            + .11f * energy - .23f * tuck);
                    fin.xRot = -.16f + .15f * lift + side * .095f * sway - .21f * slack;
                    fin.zRot = -side * (.27f + .19f * sway);
                    var tip = fin.getChild("tip");
                    tip.yRot = side * (.19f * Mth.sin(wave - 1.21f) * effort - .15f * tuck);
                    tip.xRot = .21f * Mth.cos(wave - 1.36f + .38f * side) * effort - .18f * slack;
                }
            }
        }
    }

    record Head(float pitch, float yaw, float roll, float drop) {}

    static Head animate(ModelPart assembly, LossaGuardian boss, float beat, float partial) {
        var root = assembly.getChild("face");
        Move move = boss.move();
        float age = boss.elapsed(partial);
        float launch = switch (move) {
            case ABYSS -> DIVE + age;
            case AIM -> AIM + age;
            case DASH -> age;
            case BITE -> BITE + age;
            case HUNT, COIL -> BITE + Move.BITE.ticks - 4 + Math.min(4, age);
            default -> BITE + Move.BITE.ticks;
        };
        float roll = switch (move) {
            case HUNT -> -.72f * TURN.at(boss.progress(partial));
            case COIL -> TURN.at(boss.progress(partial));
            default -> 0;
        };
        float power = charge(boss, partial);
        boolean broken = move == Move.RECOVER && (boss.counterOpen()
                || boss.behavior instanceof LossaEel eel && eel.interrupted());
        float drop = broken ? DROP.at(age) : 0;
        float drag = broken ? RigMotion.follow(DROP, age, 2.1f, .19f) : 0;
        float slack = move == Move.RECOVER ? Curve.hold(age, 0, 4, 23, Move.RECOVER.ticks) : 0;
        float recoil = broken ? 1 - Curve.ease(age, 0, 5) : 0;
        float breath = Mth.sin(beat * 1.23f) * (1 - .48f * power) * (1 - slack);
        float glide = switch (move) {
            case FAN, DASH, BITE -> 0;
            case AIM -> 1 - Curve.ease(age, 0, LossaEel.LOCK);
            case ABYSS -> Curve.ease(age, 0, 6);
            case HUNT, COIL, SWIM -> Curve.hold(age, 0, 6, move.ticks - 6, move.ticks);
            default -> .56f * Curve.hold(age, 0, 5, move.ticks - 5, move.ticks);
        };
        float stroke = (boss.tickCount + partial) * .215f;
        boolean sweeping = move == Move.FAN;
        float exit = move == Move.ABYSS ? Curve.hold(age, move.ticks - 30, move.ticks - 17, move.ticks - 9, move.ticks) : 0;
        float fan = sweeping ? FLARE.at(age) : RUFF.at(launch) + .41f * exit;
        float trail = sweeping ? RigMotion.follow(FLARE, age, 1.5f, .22f)
                : RigMotion.follow(RUFF, launch, 2.2f, .24f);
        // The server already turns the head through the arc. Lead with one edge, then
        // let the opposite membrane catch up as the sweep brakes.
        float bias = sweeping ? -.21f * fan * LossaEel.swing(age) / LossaEel.HALF_ARC : 0;
        float wave = Mth.sin(stroke - .86f) * (1 - slack) * (1 - .32f * power);

        // Keep the mouth on the locked lane. The cheek fans take the launch impulse.
        float tuck = tuck(move, age);
        float pitch = PITCH.at(launch) - .12f * power + .28f * drop + .05f * slack - .08f * recoil
                + .056f * breath + .07f * glide * Mth.cos(stroke * .84f);
        var head = new Head(pitch * (1 - .82f * tuck), -.12f * glide * Mth.sin(stroke + .75f),
                roll + .21f * drop + .13f * glide * Mth.sin(stroke - .65f) + bias * .85f,
                1.65f * drop + .35f * slack);
        float gape = .12f + .043f * breath + GAPE.at(launch) + .25f * exit
                + .48f * power + .15f * slack + .27f * drag + .34f * recoil;
        root.getChild("jaw").xRot = Mth.clamp(gape, .012f, 1.08f);
        var throat = root.getChild("throat");
        throat.xRot = .48f * gape;
        throat.z = -3 - 1.4f * RigMotion.follow(GAPE, launch, 1.25f, .18f);
        for (int side : SIDES) {
            float spread = .44f + .07f * breath + fan + .69f * power + .46f * recoil
                    - .13f * slack - .21f * drop + side * (bias - .17f * roll);
            spread = Mth.clamp(spread * (1 - .68f * tuck), .09f, 1.38f);
            for (int i = 0; i < 3; i++) {
                float ripple = Mth.sin(stroke - i * .52f);
                var plate = root.getChild("cheek" + side + "_" + i);
                plate.yRot = side * (.17f + .13f * gape + .19f * power + .068f * ripple);
                plate.xRot = -.28f + .07f * ripple - .09f * drop;
            }
            var ray = assembly.getChild("ray" + side);
            ray.xRot = .46f + .22f * power + .16f * fan - .18f * tuck - .26f * drop;
            ray.yRot = side * (.16f + .35f * spread);
            root.getChild("eye" + side).yScale = 1 - .46f * slack - .28f * drop;
            root.getChild("slit" + side).yScale = Math.max(.12f, .58f + .17f * breath + .52f * power
                    + .46f * fan - .36f * slack);
            var fin = assembly.getChild("ear" + side);
            float flick = Mth.sin(stroke * 1.25f + side * .56f);
            fin.yRot = side * (spread + .085f * flick);
            fin.zRot = .14f * wave + side * .11f * breath;
            fin.xRot = .13f + .25f * power + .21f * fan + side * bias - .17f * slack - .44f * drop;
            var tip = fin.getChild("tip");
            tip.yRot = side * (.52f * (trail - fan) + .11f * wave - .19f * power);
            tip.xRot = .19f * wave + .19f * trail - .36f * drag;
            tip.zRot = side * .18f * Mth.sin(stroke * 1.25f - 1 + side * .56f);
            var pennant = tip.getChild("pennant");
            pennant.yRot = side * (.23f * Mth.sin(stroke - 2.1f) + .32f * (trail - fan));
            pennant.xRot = -.17f + .26f * Mth.cos(stroke - 1.8f) - .27f * drag;
            var lobe = fin.getChild("lobe");
            lobe.yRot = side * (.13f * wave + .31f * (trail - fan));
            lobe.xRot = -.19f - .21f * power + .18f * trail - .29f * drag;
        }
        return head;
    }
}
