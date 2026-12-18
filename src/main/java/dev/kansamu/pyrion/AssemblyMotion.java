package dev.kansamu.pyrion;

import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import dev.kansamu.pyrion.EquipmentAssembly.Operation;

/** Fitting paths in model pixels, sampled from the work clock on either rendering backend. */
enum AssemblyMotion {
    // Armour paths are measured from the moving pad. The last coordinate is depth into the bench.
    HELMET(5.65f, 0,8.2f,
            press(.28f,.35f, -2.6f,7.05f,-1.8f),
            stroke(.43f,.61f, -2.6f,7.05f,-1.8f, 2.6f,7.05f,-1.8f, -1.2f),
            press(.71f,.77f, -3.14f,6.05f,-4.75f)),
    CHEST(7.52f, 0,10.2f,
            press(.29f,.36f, -5.4f,10.18f,0),
            press(.48f,.55f, 5.4f,10.18f,0),
            press(.66f,.765f, -1.29f,6.27f,-3.37f)),
    LEGS(4.16f, 0,7.65f,
            press(.265f,.345f, 1.95f,7.56f,-.3f),
            press(.435f,.515f, -1.95f,7.56f,-.3f),
            stroke(.61f,.755f, -3.3f,6.73f,-2.4f, 3.3f,6.73f,-2.4f, -.46f)),
    BOOTS(5.48f, -1.8f,5.75f,
            stroke(.28f,.41f, -3.18f,5.62f,1.45f, -3.18f,5.62f,-1.6f, 0),
            stroke(.545f,.69f, 3.18f,5.62f,1.45f, 3.18f,5.62f,-1.6f, 0)),

    // Tool paths are drawn in the plane of the held model, before rolling it on its spindle.
    SWORD(9.68f, -2,1.65f,
            tool(.275f,.34f, -2,0,-2,0,0),
            tool(.405f,.625f, -1.95f,0,8.5f,0,-.32f),
            tool(.705f,.775f, 7.9f,0,3.4f,-.35f,0)),
    SPEAR(9.68f, 3.3f,1.65f,
            tool(.26f,.44f, -5.4f,0,3.3f,0,0),
            tool(.505f,.58f, 3.3f,0,3.3f,0,0),
            tool(.645f,.76f, 3.3f,0,8.6f,0,.18f)),
    BOW(9.2f, 0,1.65f,
            tool(.27f,.44f, -8.25f,.6f,-.2f,5.7f,1.55f),
            tool(.5f,.655f, .2f,5.7f,8.25f,.6f,1.55f),
            tool(.72f,.78f, 7.9f,.3f,7.9f,.3f,0)),
    CROSSBOW(6.65f, 0,1.65f,
            tool(.26f,.35f, -5.2f,2,-3.6f,4.2f,.38f),
            tool(.44f,.53f, 5.2f,2,3.6f,4.2f,-.38f),
            tool(.605f,.775f, 0,-5.65f,0,5.65f,0)),
    PICK(5.85f, 2.65f,1.65f,
            tool(.28f,.42f, .2f,6.45f,2.65f,.36f,1.15f),
            tool(.475f,.61f, 2.65f,0,1.35f,-4.05f,.85f),
            tool(.695f,.765f, 2.45f,.2f,2.45f,.2f,0)),
    AXE(6.34f, 2.4f,1.65f,
            tool(.27f,.355f, 2.1f,2.9f,2.3f,.44f,.43f),
            tool(.425f,.635f, 3.26f,3.95f,4.5f,-1.18f,.94f),
            tool(.71f,.775f, 2.4f,0,2.4f,0,0)),
    SHOVEL(8.96f, 3.5f,1.65f,
            tool(.26f,.38f, 1.1f,0,4.25f,0,0),
            tool(.445f,.56f, 4.25f,0,7.55f,.8f,1.06f),
            tool(.615f,.755f, 7.55f,.8f,4.25f,0,-1.04f)),
    HOE(5.24f, 2.55f,1.65f,
            tool(.28f,.36f, 3.15f,-1.95f,2.55f,.1f,0),
            tool(.42f,.565f, 2.55f,.1f,1.62f,4.48f,.63f),
            tool(.635f,.765f, 1.62f,4.48f,-.56f,5.9f,.24f)),
    SHIELD(5.25f, 0,3.6f,
            stroke(.26f,.4f, -4,2.9f,-2, -3,2.9f,2.4f,-.4f),
            stroke(.49f,.63f, 4,2.9f,-2, 3,2.9f,2.4f,-.4f),
            press(.71f,.79f, 0,3.6f,0)),
    OTHER(8, 0,2, press(.4f,.66f, 0,2,0));

    static final float BED = 18.25f;
    static final float REST_Y = 33.65f;
    private static final float REST_X = -10.5f;
    private static final float RISE = 1.25f;
    final float gripWidth;
    private final Pass[] assembly, install, remove, swap;
    static final float TRAY_X = 12, TRAY_Z = -5.3f;
    static final float MODULE_HEIGHT = 1.8f;
    static final float TRAY_Y = 16.65f;

    AssemblyMotion(float gripWidth, float socketX, float socketY, Pass... passes) {
        this.gripWidth = gripWidth;
        assembly = passes;
        float tray = TRAY_Y + MODULE_HEIGHT - BED - RISE;
        float socket = socketY + MODULE_HEIGHT;
        install = new Pass[]{press(.26f,.34f,-TRAY_X,tray,TRAY_Z), press(.61f,.75f,socketX,socket,0)};
        remove = new Pass[]{press(.28f,.41f,socketX,socket,0), press(.68f,.75f,TRAY_X,tray,TRAY_Z)};
        swap = new Pass[]{press(.235f,.286f,socketX,socket,0), press(.41f,.45f,TRAY_X,tray,TRAY_Z),
                press(.56f,.6f,-TRAY_X,tray,TRAY_Z), press(.72f,.78f,socketX,socket,0)};
    }

    Pass[] passes(Operation operation) {
        return switch (operation) {
            case ASSEMBLE -> assembly;
            case INSTALL -> install;
            case REMOVE -> remove;
            case SWAP -> swap;
        };
    }

    static AssemblyMotion of(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof ArmorItem armor) return switch (armor.getType()) {
            case CHESTPLATE -> CHEST;
            case HELMET -> HELMET;
            case LEGGINGS -> LEGS;
            case BOOTS -> BOOTS;
            default -> OTHER;
        };
        if (item instanceof PickaxeItem) return PICK;
        if (item instanceof AxeItem) return AXE;
        if (item instanceof ShovelItem) return SHOVEL;
        if (item instanceof HoeItem) return HOE;
        if (item instanceof SwordItem) return SWORD;
        if (item instanceof HuntingGear.Spear) return SPEAR;
        if (item instanceof HuntingGear.Bow) return BOW;
        if (item instanceof HuntingGear.Crossbow) return CROSSBOW;
        if (item instanceof PyrionShield) return SHIELD;
        return OTHER;
    }

    record Point(float x, float y, float z) {}
    record Pass(float start, float end, Point from, Point to, float bow, boolean tool) {
        boolean tracing() { return !from.equals(to); }

        Point point(float t, float roll) {
            float arc = 4 * t * (1 - t) * bow;
            float x = Mth.lerp(t, from.x, to.x);
            float y = Mth.lerp(t, from.y, to.y);
            float z = Mth.lerp(t, from.z, to.z);
            if (!tool) return new Point(x,y,z+arc);
            if (Math.abs(to.x-from.x) >= Math.abs(to.y-from.y)) y += arc;
            else x += arc;
            float sin = Mth.sin(roll * Mth.DEG_TO_RAD);
            float cos = Mth.cos(roll * Mth.DEG_TO_RAD);
            return new Point(x, .83f + y*cos + .94f*sin, y*sin - .94f*cos);
        }
    }

    private static Pass press(float start, float end, float x, float y, float z) {
        return stroke(start,end,x,y,z,x,y,z,0);
    }
    private static Pass stroke(float start, float end, float x, float y, float z,
                               float u, float v, float w, float bow) {
        return new Pass(start, end, new Point(x,y,z), new Point(u,v,w), bow, false);
    }
    private static Pass tool(float start, float end, float x, float y, float u, float v, float bow) {
        return new Pass(start, end, new Point(x,y,0), new Point(u,v,0), bow, true);
    }

    static float ease(float phase, float start, float end) {
        float t = Math.clamp((phase-start)/(end-start), 0f, 1f);
        return t*t*(3-2*t);
    }

    /** In addition to the path, the fixture indexes the part between contacts. */
    private float roll(float t, float grip) {
        float angle = switch (this) {
            case PICK -> 76 + 26*ease(t,.4f,.485f) - 12*ease(t,.61f,.69f);
            case AXE -> 76 + 20*ease(t,.355f,.425f) - 8*ease(t,.635f,.71f);
            case SWORD -> 89 - 24*ease(t,.625f,.705f);
            case SPEAR -> 90 - 13*ease(t,.58f,.645f);
            case HOE -> 100 - 25*ease(t,.36f,.42f);
            case SHOVEL -> 87 + 18*ease(t,.38f,.445f) - 34*ease(t,.56f,.615f);
            default -> 62;
        };
        return Mth.lerp(grip,62,angle);
    }

    record Pose(AssemblyMotion kind, Operation operation, float phase, float grip, float lift, float turn, float roll,
                float spread, Point tip, float pressure, int index, float travel) {
        Pass pass() { return kind.passes(operation)[index]; }
        // The recessed module tray is the lower stop of the counterweight travel.
        float depth() { return Math.clamp((REST_Y-tip.y)/(REST_Y-TRAY_Y-MODULE_HEIGHT),0f,1f); }
        float fitted(int step) {
            float finish = kind.passes(operation)[step].end;
            return ease(phase,finish-.0125f,finish+.048f);
        }
        float reveal() { return fitted(kind.passes(operation).length-1); }
        float wrist() {
            if (operation != Operation.ASSEMBLE || kind != HELMET && kind != CHEST && kind != LEGS) return 0;
            Pass last = kind.assembly[2];
            return 54 * ease(phase,kind.assembly[1].end,last.start-.012f)
                    * (1-ease(phase,last.end+.02f,last.end+.12f));
        }
        float jaw(int side) {
            float gap = side < 0 && kind.assembly[0].tool && kind != CROSSBOW ? 9.68f : kind.gripWidth;
            if (operation != Operation.ASSEMBLE && kind == BOOTS) gap -= 1.28f;
            return Mth.lerp(grip,11.5f,gap);
        }
    }

    Pose sample(float phase, Operation operation) {
        Pass[] passes = passes(operation);
        boolean module = operation != Operation.ASSEMBLE;
        float grip = ease(phase,.02f,.18f) * (1-ease(phase,.84f,.965f));
        float roll = module ? Mth.lerp(grip,62,90) : roll(phase,grip);
        if (this == BOW || this == CROSSBOW) roll = 90;
        float turn = !module && this == HELMET ? grip*(32 - 64*ease(phase,.29f,.6f) + 32*ease(phase,.61f,.71f)) : 0;
        float spread = !module && this == BOOTS ? 1.28f*grip : 0;
        int step = 0;
        while (step+1<passes.length && phase>passes[step].end) step++;
        Pass pass = passes[step];
        float travel = ease(phase,pass.start,pass.end);
        float pressure = ease(phase,pass.start-.014f,pass.start+.012f) * (1-ease(phase,pass.end-.018f,pass.end));
        float dip = ease(phase,pass.start-.01f,pass.start+.008f) * (1-ease(phase,pass.start+.008f,pass.start+.04f));
        float lift = RISE*ease(phase,.075f,.205f)*(1-ease(phase,.835f,.955f)) - (module ? 0 : .21f*dip);
        Point aim = pass.point(travel,roll);
        float x = aim.x, y = BED + lift + aim.y, z = aim.z;
        if (step == 0 && phase < pass.start) {
            float track = ease(phase,.095f,pass.start-.05f);
            x = Mth.lerp(track,REST_X,x);
            z *= track;
            y = Mth.lerp(ease(phase,pass.start-.115f,pass.start),REST_Y,y);
        } else if (phase < pass.start) {
            // Clear the part before traversing to the next seat. The arm follows a shallow arch.
            Pass previous = passes[step-1];
            Point last = previous.point(1,roll);
            float u = ease(phase,previous.end,pass.start);
            float track = module ? ease(u,.24f,.76f) : ease(u,.12f,.88f);
            x = Mth.lerp(track,last.x,x);
            z = Mth.lerp(track,last.z,z);
            float clearance = Math.min(4.2f, 1.6f + .32f*Math.abs(last.x-aim.x));
            if (module) {
                float height = Math.max(last.y,aim.y) + BED + lift + 2;
                if (step == 2) height = REST_Y;
                y = u < .5f ? Mth.lerp(ease(u,0,.4f),BED+lift+last.y,height)
                        : Mth.lerp(ease(u,.6f,1),height,y);
            } else y = Mth.lerp(u,BED+lift+last.y,y) + 4*u*(1-u)*clearance;
        } else if (phase > pass.end) {
            float track = ease(phase,pass.end+.065f,.97f);
            x = Mth.lerp(track,x,REST_X);
            if (!module && (this == CHEST || this == HELMET || this == LEGS)) z -= 1.1f*ease(phase,pass.end,pass.end+.04f);
            z *= 1-track;
            y = Mth.lerp(ease(phase,pass.end,pass.end+.105f),y,REST_Y);
        }
        return new Pose(this,operation,phase,grip,lift,turn,roll,spread,new Point(x,y,z),pressure,step,travel);
    }
}
