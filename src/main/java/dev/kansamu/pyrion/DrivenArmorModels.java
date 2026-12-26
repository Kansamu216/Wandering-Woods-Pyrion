package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.pyrion.SteelArmorModels.Finish;
import dev.kansamu.pyrion.SteelArmorModels.Shape;
import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Separate articulated shell and luminous inlays, both following the wearer's actual armour pose. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
final class DrivenArmorModels implements IClientItemExtensions {
    private static final Finish[] STONES = {Finish.AMPLIFY, Finish.SPREAD, Finish.CHAIN,
            Finish.TIDE, Finish.FLIGHT, Finish.WARMTH, Finish.FIRE_GEM};
    private final EnumMap<EquipmentSlot, Rig> models = new EnumMap<>(EquipmentSlot.class);
    private final EnumMap<EquipmentSlot, Rig> reinforcedModels = new EnumMap<>(EquipmentSlot.class);

    @SubscribeEvent public static void drawLanding(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        var boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (!(boots.getItem() instanceof PyrionArmor) || player.isInvisible() || !player.onGround()) return;
        float age = GearCharge.state(boots,player.level().getGameTime(),event.getPartialTick()).age();
        if (age >= 9) return;
        var ink = new BossInk(event.getPoseStack(),event.getMultiBufferSource().getBuffer(RenderType.debugQuads()));
        double decay = 1-age/9;
        double radius = .35+1.03*(1-decay*decay);
        ink.band(radius-.18,radius,Math.PI,.04,0xff9044,0,.68*decay);
        ink.burst(age,.06f,1.48f,.26f,9,0xffcd76);
    }

    @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
            EquipmentSlot slot, HumanoidModel<?> original) {
        boolean reinforced = GearCharge.reinforced(stack);
        var cache = reinforced ? reinforcedModels : models;
        var rig = cache.get(slot);
        if (rig == null) {
            rig = new Rig(slot, reinforced);
            cache.put(slot, rig);
        }
        var module = GearModule.installed(stack);
        Finish stone = null;
        if (!module.isEmpty()) {
            if (module.is(InlayCore.AMPLIFY.get())) stone = Finish.AMPLIFY;
            else if (module.is(InlayCore.SPREAD.get())) stone = Finish.SPREAD;
            else if (module.is(InlayCore.CHAIN.get())) stone = Finish.CHAIN;
            else if (module.is(InlayCore.TIDE.get())) stone = Finish.TIDE;
            else if (module.is(InlayCore.FLIGHT.get())) stone = Finish.FLIGHT;
            else if (module.is(InlayCore.WARMTH.get())) stone = Finish.WARMTH;
            else if (module.is(InlayCore.FIRE.get())) stone = Finish.FIRE_GEM;
        }
        rig.setStone(stone);
        return rig;
    }

    @Override public void setupModelAnimations(LivingEntity wearer, ItemStack stack, EquipmentSlot slot,
            Model model, float walk, float speed, float partial, float clock, float yaw, float pitch) {
        if (model instanceof Rig rig) {
            rig.animate(GearCharge.state(stack,wearer.level().getGameTime(),partial),walk,speed);
        }
    }

    private static ModelPart mesh(EquipmentSlot slot, boolean lit, boolean reinforced) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = new Shape().attach(root,"head",0,0,0,0);
        new Shape().attach(root,"hat",0,0,0,0);
        var body = new Shape().attach(root,"body",0,0,0,0);
        if (slot==EquipmentSlot.HEAD) hood(head,lit,reinforced);
        if (slot==EquipmentSlot.CHEST) cuirass(body,lit,reinforced);
        if (slot==EquipmentSlot.LEGS && !lit) belt(body,reinforced);
        for (int sign : new int[]{-1,1}) {
            String side = sign>0 ? "left_" : "right_";
            var arm = new Shape().attach(root,side+"arm",5*sign,2,0,0);
            var leg = new Shape().attach(root,side+"leg",1.9f*sign,12,0,0);
            if (slot==EquipmentSlot.CHEST) arm(arm,sign,lit,reinforced);
            if (slot==EquipmentSlot.LEGS) thigh(leg,sign,lit,reinforced);
            if (slot==EquipmentSlot.FEET) boot(leg,sign,lit,reinforced);
        }
        return LayerDefinition.create(mesh,160,160).bakeRoot();
    }

    // A single, reusable socket changes stones without rebuilding the mesh.
    private static void socket(PartDefinition parent, float x, float y, float z, float roll, float size) {
        float half = size * .5f;
        float gem = size * .3f;
        var bezel = new Shape()
                .box(Finish.BRASS,-half,-half,-.24f,size,size,.3f)
                .box(Finish.EDGE,-half,-half,-.33f,size,.23f,.1f)
                .box(Finish.BLACK,-gem-.1f,-gem-.1f,-.4f,2*gem+.2f,2*gem+.2f,.16f)
                .box(Finish.CHAR,-gem,-gem,-.52f,2*gem,2*gem,.12f)
                .box(Finish.BRASS,-gem,-gem,-.56f,gem*2,.16f,.05f)
                .attach(parent,"socket",x,y,z,roll);
        for (var stone : STONES) {
            new Shape().box(stone,-gem,-gem,-.62f,2*gem,2*gem,.12f)
                    .box(Finish.GLINT,-gem,-gem,-.66f,gem,gem*.68f,.05f)
                    .attach(bezel,stone.name(),0,0,0,0);
        }
    }

    // A low, open-faced sallet with a sun brim and overlapping neck lames.
    private static void sallet(PartDefinition head) {
        var shell = new Shape()
                .box(Finish.BLACKSTEEL,-4.68f,-8.87f,-4.79f,9.36f,1.8f,9.53f)
                .box(Finish.SILVER,-3.71f,-9.16f,-3.93f,7.42f,.29f,7.96f)
                .box(Finish.WEAVE,-.51f,-9.28f,-4.21f,1.02f,.43f,8.86f)
                .box(Finish.CHAR,-4.75f,-7.07f,4.18f,9.5f,6.92f,.62f)
                .box(Finish.COPPER,-4.84f,-7.65f,-4.98f,9.68f,1.05f,9.97f)
                .box(Finish.EMBER,-5.17f,-6.6f,-5.84f,10.34f,.49f,10.98f)
                .box(Finish.OXIDE,-4.92f,-6.11f,-5.49f,9.84f,.26f,10.49f)
                .box(Finish.BLACKSTEEL,-4.66f,-5.85f,4.73f,9.32f,2.1f,.62f)
                .box(Finish.COPPER,-4.49f,-3.75f,4.76f,8.98f,1.68f,.91f)
                .box(Finish.EMBER,-4.5f,-2.07f,4.75f,9,.36f,.95f);
        for (int s : new int[]{-1,1}) {
            shell.side(s,Finish.CHAR,4.15f,-5.85f,-4.18f,.63f,5.39f,8.36f)
                    .side(s,Finish.BLACKSTEEL,4.77f,-5.85f,-4.46f,.35f,1.73f,6.92f)
                    .side(s,Finish.CHAR,4.77f,-4.12f,-2.43f,.24f,2.64f,3.14f)
                    .side(s,Finish.WEAVE,3.52f,-5.85f,-4.94f,1.27f,3.54f,.82f)
                    .side(s,Finish.BLACKSTEEL,3.54f,-3.47f,-5.1f,1.24f,1.97f,.98f)
                    .side(s,Finish.COPPER,3.66f,-1.5f,-5.04f,1.12f,.65f,.88f);
        }
        shell.attach(head,"sallet",0,0,0,0);
        socket(head,0,-7.19f,-5.7f,.77f,1.67f);
    }

    private static void breastplate(PartDefinition body) {
        new Shape().box(Finish.CHAR,-4.31f,.01f,-2.47f,8.62f,9.61f,4.94f)
                .box(Finish.BLACKSTEEL,-4.24f,1.06f,-2.91f,8.48f,6.27f,.61f)
                .box(Finish.BLACKSTEEL,-3.8f,1.48f,2.44f,7.6f,7.67f,1.54f)
                .box(Finish.COPPER,-.54f,1.66f,3.82f,1.08f,6.32f,.35f)
                .box(Finish.OXIDE,-4.39f,-.31f,-2.84f,8.78f,1.48f,5.68f)
                .box(Finish.COPPER,-4.48f,.39f,-3.18f,8.96f,1.89f,6.36f)
                .box(Finish.HAMMERED,-3.41f,2.28f,-3.25f,6.82f,.82f,.57f)
                .box(Finish.EMBER,-4.21f,7.24f,-3.01f,8.42f,.51f,.62f)
                .box(Finish.HIDE,-4.11f,8.58f,-2.74f,8.22f,.74f,.44f)
                .attach(body,"plate",0,0,0,0);
        for(int s : new int[]{-1,1}) {
            new Shape().side(s,Finish.WEAVE,0,-1.21f,-.34f,4.32f,1.49f,.78f)
                    .side(s,Finish.EMBER,0,.28f,-.4f,4.36f,.34f,.86f)
                    .attach(body,"yoke"+s,0,4.61f,-3.34f,-s*.31f);
        }
        socket(body,0,3.92f,-3.81f,.77f,2.24f);
    }

    private static void collar(PartDefinition body) {
        new Shape().box(Finish.INDIGO,-4.28f,.1f,-2.39f,8.56f,9.46f,4.78f)
                .box(Finish.IRON,-4.16f,2.3f,-2.76f,8.32f,4.64f,.46f)
                .box(Finish.STEEL,-4.2f,6.94f,-2.79f,8.4f,.51f,.5f)
                .box(Finish.IRON,-3.63f,1.61f,2.31f,7.26f,6.55f,1.52f)
                .box(Finish.BRASS,-.62f,1.66f,3.8f,1.24f,6.15f,.41f)
                .attach(body,"coat",0,0,0,0);
        new Shape().box(Finish.HIDE,-.51f,-3.62f,0,1.02f,7.24f,.36f)
                .box(Finish.BRASS,-.51f,-.29f,-.08f,1.02f,.58f,.11f)
                .attach(body,"sling",-.97f,6.85f,-2.96f,.83f);
        new Shape().box(Finish.MANTLE,-4.59f,-1.1f,-3.48f,9.18f,2.77f,6.96f)
                .box(Finish.IVORY,-4.62f,.23f,-3.65f,9.24f,1.94f,7.19f)
                .box(Finish.MANTLE,-4.4f,2.17f,-3.57f,7.84f,1.19f,.76f)
                .box(Finish.IVORY,-4.25f,3.36f,-3.63f,5.48f,.61f,.69f)
                .attach(body,"collar",0,.1f,0,-.21f);
        new Shape().box(Finish.IVORY,-1.24f,0,-.33f,2.48f,6.62f,.66f)
                .box(Finish.MANTLE,-1.19f,6.62f,-.29f,1.85f,.99f,.58f)
                .box(Finish.BRASS,-1.28f,5.29f,-.43f,2.56f,.39f,.74f)
                .attach(body,"fold",2.51f,1.86f,-3.81f,-.08f);
        socket(body,2.49f,2.47f,-4.25f,.64f,2.13f);
    }

    private static void heavyArm(PartDefinition arm, int s) {
        new Shape().side(s,Finish.CHAR,-1.18f,-2.21f,-2.41f,4.51f,11.56f,4.82f)
                .side(s,Finish.BLACKSTEEL,-1.23f,2.76f,-2.55f,4.69f,1.24f,5.1f)
                .side(s,Finish.OXIDE,-1.16f,4.9f,-2.58f,4.88f,3.75f,5.16f)
                .side(s,Finish.COPPER,-1.11f,4.59f,-2.62f,4.94f,.89f,5.24f)
                .side(s,Finish.BLACKSTEEL,-.61f,5.54f,-2.71f,3.94f,2.61f,.25f)
                .side(s,Finish.HAMMERED,-1.27f,8.16f,-2.68f,5.04f,.79f,5.36f)
                .attach(arm,"gauntlet",0,0,0,0);
        new Shape().side(s,Finish.BLACKSTEEL,0,-1.18f,-2.81f,5.43f,2.41f,5.62f)
                .side(s,Finish.WEAVE,.26f,-1.55f,-2.69f,4.19f,.37f,5.38f)
                .side(s,Finish.EMBER,0,1.23f,-2.87f,5.54f,.45f,5.74f)
                .side(s,Finish.COPPER,.31f,1.68f,-2.76f,5.07f,1.42f,5.52f)
                .side(s,Finish.OXIDE,.31f,3.1f,-2.65f,4.88f,.36f,5.3f)
                .attach(arm,"guard",-.74f*s,-1.65f,0,s*.17f);
    }

    private static void heavyThigh(PartDefinition leg, int s) {
        float seam = s*.012f;
        var skirt = new Shape().side(s,Finish.CHAR,-2.34f,-.17f+seam,-2.37f+seam,4.76f,6.26f,4.74f)
                .side(s,Finish.CHAR,2.19f,.04f,-2.62f,1.24f,5.19f,5.24f);
        skirt.side(s,Finish.BLACKSTEEL,-1.63f,.05f,-2.86f,4.15f,2.12f,5.72f)
                .side(s,Finish.EMBER,-1.64f,2.17f,-2.91f,4.28f,.4f,5.82f)
                .side(s,Finish.OXIDE,-1.52f,2.57f,-2.7f,4.09f,1.98f,5.4f)
                .side(s,Finish.COPPER,-1.56f,2.57f,-2.98f,4.25f,1.51f,.36f)
                .side(s,Finish.EMBER,-1.58f,4.08f,-2.99f,4.29f,.4f,.48f)
                .side(s,Finish.HIDE,2.39f,.11f,-1.62f,1.19f,4.56f,3.24f)
                .side(s,Finish.BRASS,2.33f,.32f,-1.75f,1.35f,.82f,3.5f)
                .attach(leg,"skirt",0,0,0,0);
    }

    private static void heavyBoot(PartDefinition leg, int s) {
        float seam = s*.012f;
        new Shape().side(s,Finish.CHAR,-2.36f,6.02f+seam,-2.38f+seam,4.74f,6.11f,4.76f)
                .side(s,Finish.BLACKSTEEL,-1.8f,6.16f,-2.89f,4.52f,3.43f,.67f)
                .side(s,Finish.COPPER,-1.72f,6.17f,-3.06f,4.36f,.98f,.86f)
                .side(s,Finish.OXIDE,2.38f,7.05f,-1.64f,.59f,3.76f,3.28f)
                .side(s,Finish.WEAVE,-1.87f,9.59f,-3.68f,4.81f,1.53f,1.49f)
                .side(s,Finish.CHAR,-2.36f,11.12f+seam,-3.79f+seam,5.41f,1.02f,6.41f)
                .side(s,Finish.EMBER,-1.77f,10.78f,-3.74f,4.63f,.37f,.41f)
                .attach(leg,"greave",0,0,0,0);
        socket(leg,s*.47f,8.32f,-3.04f,s*.73f,1.99f);
    }

    // The hood wraps around the second skin layer and leaves the player's eyes visible.
    private static void hood(PartDefinition head, boolean lit, boolean reinforced) {
        if (lit) {
            for (int s : new int[]{-1,1}) {
                new Shape().side(s,Finish.FIRE,4.98f,-3.54f,-1.94f,.12f,.48f,1.68f)
                        .attach(head,"valve"+s,0,0,0,0);
            }
            return;
        }
        if (reinforced) {
            sallet(head);
        } else {
            hoodShell(head);
        }
        for (int s : new int[]{-1,1}) {
            new Shape().side(s,Finish.BRASS,0,0,0,.27f,.53f,2.68f)
                    .attach(head,"flap"+s,4.99f*s,-3.98f,-2.38f,0);
        }
    }

    private static void hoodShell(PartDefinition head) {
        var shell = new Shape().box(Finish.IRON,-4.66f,-8.82f,-4.83f,9.32f,1.32f,9.61f)
                .box(Finish.STEEL,-3.59f,-9.12f,-4.56f,7.18f,.3f,8.42f)
                .box(Finish.IRON,-4.68f,-7.5f,4.22f,9.36f,7.78f,.62f)
                .box(Finish.VENT,-2.64f,-5.97f,4.79f,5.28f,3.47f,.32f)
                .box(Finish.BRASS,-2.88f,-6.31f,4.79f,5.76f,.54f,.41f)
                .box(Finish.STEEL,-2.83f,-2.57f,4.79f,5.66f,.62f,.42f)
                .box(Finish.STEEL,-4.59f,-8.06f,-5.22f,9.18f,1.34f,.54f)
                .box(Finish.SILVER,-4.6f,-6.98f,-5.28f,9.2f,.32f,.57f)
                .box(Finish.BLACK,-4.19f,-6.72f,-5.07f,8.38f,.43f,.73f);
        for (int s : new int[]{-1,1}) {
            shell.side(s,Finish.INDIGO,4.21f,-7.5f,-4.86f,.49f,6.02f,9.08f)
                    .side(s,Finish.IRON,3.48f,-6.73f,-5.06f,1.19f,1.22f,1.03f)
                    .side(s,Finish.IRON,3.87f,-5.51f,-4.97f,.83f,3.92f,.74f)
                    .side(s,Finish.STEEL,4.7f,-7.23f,-3.08f,.28f,2.41f,6.86f)
                    .side(s,Finish.BLACK,4.7f,-4.13f,-2.43f,.31f,2.06f,2.75f)
                    .side(s,Finish.BRASS,3.84f,-4.07f,-5.07f,.94f,.79f,.94f);
            shell.side(s,Finish.IRON,2.63f,-5.77f,4.79f,.64f,3.2f,.44f)
                    .side(s,Finish.BRASS,4.49f,-4.12f,.01f,.32f,.79f,4.82f);
        }
        shell.attach(head,"hood",0,0,0,0);
        socket(head,3.17f,-7.07f,-5.35f,.64f,1.91f);
    }

    private static void cuirass(PartDefinition body, boolean lit, boolean reinforced) {
        if (!lit) {
            if (reinforced) breastplate(body);
            else collar(body);
        } else {
            new Shape().box(Finish.FIRE,-.22f,-.86f,4.12f,.44f,1.72f,.18f)
                    .attach(body,"gauge",0,5.22f,0,0);
        }
        for (int s : new int[]{-1,1}) nozzle(body,s,lit,reinforced);
    }

    private static void nozzle(PartDefinition body,int s,boolean lit,boolean reinforced) {
        if (lit) {
            new Shape().box(Finish.FIRE,-1.34f,0,-.58f,2.68f,.12f,1.16f)
                    .box(Finish.RUBY,-.19f,-2.8f,1.12f,.38f,1.31f,.16f)
                    .attach(body,"port"+s,s*2,9.18f,4.48f,0);
            return;
        }
        var pod = new Shape().box(Finish.BLACK,-1.57f,1.48f,-1.21f,3.14f,7.12f,2.32f)
                .box(Finish.BRASS,-1.64f,7.49f,-1.28f,3.28f,.69f,2.56f)
                .box(Finish.IRON,-1.7f,8.18f,-1.32f,3.4f,.5f,2.64f)
                .attach(body,"pod"+s,s*2,.5f,4.48f,0);
        for (int i=0;i<2;i++) {
            // Overlapping vanes fan apart as the pack opens under thrust.
            float span=3.42f-.39f*i;
            var vane = reinforced ? Finish.COPPER : Finish.STEEL;
            new Shape().side(s,i==0 ? vane : Finish.BLACK,0,0,0,span,2.69f,.53f)
                    .side(s,reinforced ? Finish.OXIDE : Finish.IRON,.7f,2.69f,0,span-.7f,.84f,.5f)
                    .side(s,Finish.EDGE,0,.17f,.53f,span,.43f,.17f)
                    .attach(pod,"fin"+i,-1.19f*s,1.12f+2.24f*i,1.66f-.44f*i,0);
        }
    }

    private static void arm(PartDefinition arm,int s,boolean lit,boolean reinforced) {
        if (lit) {
            new Shape().side(s,Finish.RUBY,.84f,6.44f,reinforced ? -2.8f : -2.68f,1.19f,.66f,.18f).attach(arm,"pin",0,0,0,0);
            return;
        }
        if (reinforced) {
            heavyArm(arm,s);
            return;
        }
        new Shape().side(s,Finish.INDIGO,-1.15f,-2.18f,-2.33f,4.45f,6.72f,4.66f)
                .side(s,Finish.IRON,-1.14f,.14f,-2.44f,4.61f,1.97f,4.88f)
                .side(s,Finish.INDIGO,-1.12f,4.54f,-2.31f,4.47f,4.57f,4.62f)
                .side(s,Finish.MANTLE,-1.19f,4.8f,-2.39f,4.62f,.8f,4.78f)
                .side(s,Finish.STEEL,-.81f,5.74f,-2.52f,4.01f,2.42f,.31f)
                .side(s,Finish.BRASS,.55f,6.16f,-2.6f,1.77f,1.24f,.12f)
                .side(s,Finish.BRASS,-1.16f,8.16f,-2.42f,4.63f,.44f,4.84f)
                .attach(arm,"bracer",0,0,0,0);
        if (s > 0) {
            new Shape().side(s,Finish.IRON,0,-.82f,-2.69f,4.33f,1.75f,5.38f)
                    .side(s,Finish.BRASS,.04f,.93f,-2.75f,4.46f,.46f,5.5f)
                    .attach(arm,"epaulette",-.61f,-1.78f,0,.19f);
        } else {
            new Shape().side(s,Finish.MANTLE,0,-1.12f,-2.83f,5.23f,3.44f,5.66f)
                    .side(s,Finish.IVORY,.04f,-1.19f,-2.89f,5.37f,2.01f,5.78f)
                    .side(s,Finish.BRASS,.06f,2.32f,-2.9f,5.39f,.47f,5.8f)
                    .attach(arm,"mantle",.76f,-1.73f,0,-.28f);
        }
    }

    private static void belt(PartDefinition body,boolean reinforced) {
        if (reinforced) {
            new Shape().box(Finish.CHAR,-4.47f,9.52f,-2.74f,8.94f,2.63f,5.48f)
                    .box(Finish.HAMMERED,-4.59f,10.18f,-2.88f,9.18f,.88f,5.76f)
                    .attach(body,"belt",0,0,0,0);
            socket(body,0,10.63f,-2.92f,.77f,2.21f);
            return;
        }
        new Shape().box(Finish.INDIGO,-4.34f,9.53f,-2.52f,8.68f,2.41f,5.04f)
                .box(Finish.HIDE,-4.42f,9.91f,-2.67f,8.84f,1.53f,5.34f)
                .box(Finish.HIDE,-4.63f,9.87f,-3.49f,2.46f,2.95f,1.22f)
                .box(Finish.BIND,-4.7f,9.81f,-3.67f,2.6f,1.19f,1.4f)
                .box(Finish.BRASS,-3.84f,10.7f,-3.81f,.78f,.57f,.27f)
                .attach(body,"belt",0,0,0,0);
        socket(body,0,10.63f,-2.72f,.61f,1.89f);
    }

    private static void thigh(PartDefinition leg,int s,boolean lit,boolean reinforced) {
        if (lit) {
            new Shape().side(s,Finish.FIRE,reinforced ? 3.53f : 2.64f,1.16f,-.52f,.26f,3.42f,1.04f).attach(leg,"rail",0,0,0,0);
            return;
        }
        if (reinforced) {
            heavyThigh(leg,s);
            return;
        }
        // The skin overlay extends 2.25 pixels from each leg pivot. Stagger the return
        // faces slightly so the two wraps cannot flicker where the legs meet at rest.
        float seam = s*.012f;
        var plate = new Shape().side(s,Finish.INDIGO,-2.32f,-.18f+seam,-2.33f+seam,4.66f,6.21f,4.66f)
                .side(s,Finish.IRON,-1.84f,.12f,2.33f,4.13f,3.57f,.26f)
                .side(s,Finish.BIND,-1.85f,3.69f,2.33f,4.18f,.61f,.31f)
                .side(s,Finish.BLACK,-2.34f,4.3f+seam,-2.35f+seam,4.69f,1.73f,4.7f)
                .side(s,Finish.BLACK,2.23f,.67f,-1.29f,.48f,4.39f,2.58f)
                .side(s,Finish.BRASS,2.25f,.58f,-1.33f,.65f,.65f,2.66f)
                .side(s,Finish.BRASS,2.24f,4.32f,-1.33f,.69f,.8f,2.66f);
        for (int i=0;i<3;i++) {
            plate.side(s,i==2 ? Finish.STEEL : Finish.IRON,-1.79f+i*.19f,.1f+1.9f*i,-2.71f+i*.12f,4.23f-i*.19f,1.62f,.59f)
                    .side(s,i==2 ? Finish.SILVER : Finish.STEEL,-1.79f+i*.19f,1.72f+1.9f*i,-2.77f+i*.12f,4.23f-i*.19f,.28f,.64f);
        }
        plate.attach(leg,"scales",0,0,0,0);
        if (s>0) new Shape().box(Finish.MANTLE,-1.22f,0,-.17f,3.03f,5.17f,.34f)
                .box(Finish.WEAVE,-1.23f,3.39f,-.23f,3.05f,.52f,.09f)
                .box(Finish.IVORY,-1.17f,5.17f,-.15f,2.28f,1.35f,.3f)
                .attach(leg,"sash",-.55f,-.53f,-3.04f,-.11f);
    }

    private static void boot(PartDefinition leg,int s,boolean lit,boolean reinforced) {
        if (lit) {
            new Shape().side(s,Finish.FIRE,reinforced ? 2.75f : 2.39f,8.12f,-.39f,.29f,1.55f,.78f).attach(leg,"piston",0,0,0,0);
            new Shape().side(s,Finish.FIRE,2.12f,-.16f,-1.69f,2.56f,.32f,3.38f)
                    .side(s,Finish.RUBY,4.68f,-.1f,-.96f,1.35f,.2f,1.92f)
                    .attach(leg,"kick",0,11.88f,0,0);
            return;
        }
        if (reinforced) {
            heavyBoot(leg,s);
        } else {
            bootShell(leg,s);
        }
        new Shape().box(reinforced?Finish.OXIDE:Finish.STEEL,-1.46f,0,0,2.92f,2.55f,.96f)
                .box(Finish.BRASS,-1.52f,.12f,.89f,3.04f,.5f,.21f)
                .box(Finish.VENT,-1.2f,2.55f,0,2.4f,1.36f,.82f)
                .attach(leg,"heel",0,7.47f,2.35f,0);
    }

    private static void bootShell(PartDefinition leg,int s) {
        float seam = s*.012f;
        new Shape().side(s,Finish.BLACK,-2.32f,6.03f+seam,-2.33f+seam,4.67f,6.28f,4.68f)
                .side(s,Finish.IVORY,-2.36f,6.18f+seam,-2.39f+seam,4.87f,1.02f,4.78f)
                .side(s,Finish.STEEL,-1.72f,7.2f,-2.64f,4,2.68f,.43f)
                .side(s,Finish.SILVER,-1.83f,9.88f,-3.23f,4.2f,1.52f,1.02f)
                .side(s,Finish.IRON,-2.35f,11.4f+seam,-3.25f+seam,4.79f,.58f,5.7f)
                .side(s,Finish.BLACK,2.23f,7.2f,-.89f,.34f,3.46f,1.78f)
                .side(s,Finish.BRASS,2.23f,7.36f,-1.14f,.55f,.76f,2.28f)
                .side(s,Finish.BRASS,2.23f,9.67f,-1.14f,.55f,.76f,2.28f)
                .attach(leg,"greave",0,0,0,0);
        socket(leg,s*.76f,8.46f,-2.69f,s*.63f,1.62f);
    }

    static float pulse(EquipmentSlot slot, float age) {
        return switch (slot) {
            case HEAD -> fade(age,4,16);
            case CHEST -> fade(age,4,9);
            case LEGS -> fade(age,33,40);
            case FEET -> fade(age,2,9);
            default -> 0;
        };
    }

    private static float fade(float age,float sustain,float end) {
        float t=Math.clamp((age-sustain)/(end-sustain),0f,1f);
        return 1-t*t*(3-2*t);
    }

    static HumanoidModel<LivingEntity> displayModel(EquipmentSlot slot) {
        return displayModel(slot,false);
    }

    static HumanoidModel<LivingEntity> displayModel(EquipmentSlot slot,boolean reinforced) {
        var rig = new Rig(slot,reinforced);
        rig.animate(new GearCharge.State(0, Float.MAX_VALUE), 0, 0);
        return rig;
    }

    private static final class Rig extends HumanoidModel<LivingEntity> {
        final HumanoidModel<LivingEntity> lights;
        final EquipmentSlot slot;
        final ModelPart[] sockets;
        Finish activeStone;
        final boolean reinforced;
        int light;
        Rig(EquipmentSlot slot,boolean reinforced) {
            super(mesh(slot,false,reinforced));
            this.reinforced=reinforced;
            this.slot=slot;
            lights=new HumanoidModel<>(mesh(slot,true,reinforced));
            var mount = slot==EquipmentSlot.HEAD ? head : body;
            sockets = slot==EquipmentSlot.FEET
                    ? new ModelPart[]{leftLeg.getChild("socket"), rightLeg.getChild("socket")}
                    : new ModelPart[]{mount.getChild("socket")};
            for (var socket : sockets) {
                for (var stone : STONES) socket.getChild(stone.name()).visible = false;
            }
        }

        void setStone(Finish stone) {
            if (activeStone != stone) {
                for (var socket : sockets) {
                    if (activeStone != null) socket.getChild(activeStone.name()).visible = false;
                    if (stone != null) socket.getChild(stone.name()).visible = true;
                }
                activeStone = stone;
            }
        }

        void animate(GearCharge.State state,float walk,float speed) {
            float age=state.age();
            float pulse = pulse(slot,age);
            if (slot==EquipmentSlot.LEGS) pulse *= Math.clamp(speed*2,0,1);
            int glow = state.amount()>0 ? 8 : 0;
            light = Math.max(glow,Math.round(15*pulse));
            if (!reinforced && slot==EquipmentSlot.LEGS) leftLeg.getChild("sash").xRot=-.08f-.24f*speed*(.5f+.5f*Mth.sin(walk));
            for (int s=-1;s<=1;s+=2) {
                var leg=s>0 ? leftLeg : rightLeg;
                var limb=s>0 ? lights.leftLeg : lights.rightLeg;
                switch (slot) {
                    case HEAD -> {
                        lights.head.getChild("valve"+s).y=.23f*pulse;
                        head.getChild("flap"+s).zRot=-s*.48f*pulse;
                    }
                    case CHEST -> {
                        var pod=body.getChild("pod"+s);
                        for (int i=0;i<2;i++) {
                            var fin=pod.getChild("fin"+i);
                            fin.xRot=.065f+pulse*(.31f+.12f*i);
                            fin.zRot=-s*(.12f+pulse*(.85f-.42f*i));
                        }
                    }
                    case FEET -> {
                        leg.getChild("heel").y=7.47f-pulse*.79f;
                        var kick=limb.getChild("kick");
                        kick.visible=pulse>.05f;
                        kick.x=kick.visible ? s*age*1.13f : 0;
                        kick.yScale=pulse;
                    }
                    default -> { }
                }
            }
        }

        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int packed,int overlay,int color) {
            super.renderToBuffer(pose,vertices,packed,overlay,color);
            // The assembly table renders one limb at a time, including its recessed lights.
            ClientHooks.copyModelProperties(this, lights);
            int brightness=LightTexture.pack(Math.max(light,LightTexture.block(packed)),LightTexture.sky(packed));
            lights.renderToBuffer(pose,vertices,brightness,overlay,color);
        }
    }
}
