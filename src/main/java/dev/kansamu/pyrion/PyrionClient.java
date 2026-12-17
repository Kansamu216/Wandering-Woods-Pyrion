package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class PyrionClient {
    @SubscribeEvent
    public static void registerEffects(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(PyrionEffects.LIBRARY);
    }

    @SubscribeEvent
    public static void beginEffectsFrame(RenderFrameEvent.Pre event) {
        PyrionEffects.beginFrame();
    }

    @SubscribeEvent
    public static void registerExhaust(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer player) {
                player.addLayer(new DrivenExhaust(player));
            }
        }
    }

    @SubscribeEvent
    public static void registerWoods(RegisterDimensionSpecialEffectsEvent event) {
        event.register(GroveTravel.WOODS.location(), new WoodlandSky());
    }

    static void openGuide(WorkshopGuide.Progress progress) {
        var client = Minecraft.getInstance();
        if (client.player != null && client.screen == null) client.setScreen(new WorkshopGuideScreen(progress));
    }

    static final ResourceLocation STILL_TEXTURE = Pyrion.id("block/pyrion_still");
    static final ResourceLocation FLOWING_TEXTURE = Pyrion.id("block/pyrion_flow");

    private static void copyDrawProperties(Item source, Item basic, Item driven, String... properties) {
        for (String property : properties) {
            var id = ResourceLocation.withDefaultNamespace(property);
            var predicate = ItemProperties.getProperty(source.getDefaultInstance(), id);
            if (predicate != null) {
                ItemProperties.register(basic, id, predicate);
                ItemProperties.register(driven, id, predicate);
            }
        }
    }

    @SubscribeEvent
    public static void setupVisuals(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(Pyrion.TOTEM.get(), Pyrion.id("attuned"),
                    (stack, level, holder, seed) -> {
                        var client = Minecraft.getInstance();
                        if (holder == null || holder != client.player || !holder.isHolding(item -> item == stack)
                                || !(client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return 0f;
                        var state = holder.level().getBlockState(hit.getBlockPos());
                        return FieldStudy.at(state) != null || GroveFrame.threshold(holder.level(), hit.getBlockPos()) != null ? 1f : 0f;
                    });
            for (var tool : java.util.List.of(DrivenTools.SWORD, DrivenTools.PICKAXE, DrivenTools.AXE,
                    DrivenTools.SHOVEL, DrivenTools.HOE)) {
                net.minecraft.client.renderer.item.ItemProperties.register(tool.get(), Pyrion.id("depleted"),
                        (stack, level, holder, seed) -> DrivenTools.ready(stack) ? 0f : 1f);
            }
            for (var shield : java.util.List.of(PyrionShield.STEEL, PyrionShield.DRIVEN)) {
                net.minecraft.client.renderer.item.ItemProperties.register(shield.get(), Pyrion.id("blocking"),
                        (stack, level, holder, seed) -> holder != null && holder.isUsingItem()
                                && holder.getUseItem() == stack ? 1f : 0f);
            }
            net.minecraft.client.renderer.item.ItemProperties.register(PyrionShield.DRIVEN.get(), Pyrion.id("charged"),
                    (stack, level, holder, seed) -> GearCharge.stored(stack) >= PyrionShield.RECOIL_COST ? 1f : 0f);
            copyDrawProperties(Items.BOW, HuntingGear.BOW.get(), HuntingGear.DRIVEN_BOW.get(), "pulling");
            for (var bow : java.util.List.of(HuntingGear.BOW, HuntingGear.DRIVEN_BOW)) {
                ItemProperties.register(bow.get(), ResourceLocation.withDefaultNamespace("pull"),
                        (stack, level, holder, seed) -> holder != null && holder.getUseItem() == stack
                                ? holder.getTicksUsingItem() / (float) HuntingGear.DRAW_TICKS : 0f);
            }
            copyDrawProperties(Items.CROSSBOW, HuntingGear.CROSSBOW.get(), HuntingGear.DRIVEN_CROSSBOW.get(),
                    "pull", "pulling", "charged", "firework");
            for (var item : java.util.List.of(HuntingGear.DRIVEN_SPEAR, HuntingGear.DRIVEN_BOW, HuntingGear.DRIVEN_CROSSBOW)) {
                ItemProperties.register(item.get(), Pyrion.id("depleted"),
                        (stack, level, holder, seed) -> HuntingGear.ready(stack) ? 0f : 1f);
            }
            MachineVisual.register();
            top.theillusivec4.curios.api.client.CuriosRendererRegistry.register(
                    Pyrion.LANTERN.get().asItem(), LanternRenderer::new);
            for (var item : java.util.List.of(Pyrion.WIND_PENDANT, Pyrion.ANTLER_PENDANT,
                    Pyrion.AMBER_BRACELET, Pyrion.RING_IRON_CUFF)) {
                top.theillusivec4.curios.api.client.CuriosRendererRegistry.register(item.get(), WoodlandCurioRenderer::new);
            }
            BossVisual.register(WoodlandFauna.STAG.get(), StagEffects::emitRoots);
            BossVisual.register(WoodlandFauna.GOLEM.get(), ForgeRig::pose);
            if (Pyrion.withCreate()) WorkshopPonder.register();
        });
    }

    @SubscribeEvent
    public static void clearCompass(ClientPlayerNetworkEvent.LoggingOut event) {
        CompassRenderer.accept(null);
        WorkshopHints.clear();
    }

    @SubscribeEvent
    public static void registerItems(RegisterClientExtensionsEvent event) {
        event.registerItem(new LanternRenderer.ItemView(), Pyrion.LANTERN.get().asItem());
        event.registerItem(new CompassRenderer(), Pyrion.COMPASS.get());
        event.registerItem(new AnvilRenderer.HammerView(), Pyrion.HAMMER.get());
        event.registerItem(new TrophyRenderer.ItemView(), Pyrion.STAG_TROPHY.get().asItem(), Pyrion.GOLEM_TROPHY.get().asItem());
        event.registerItem(new CondenserRenderer.ItemView(), Pyrion.STILL.get().asItem());
        event.registerItem(new SteelArmorModels(), SteelGear.HELMET.get(), SteelGear.CHEST.get(),
                SteelGear.LEGS.get(), SteelGear.BOOTS.get());
        event.registerItem(new DrivenArmorModels(), SteelGear.DRIVEN_HELMET.get(), SteelGear.DRIVEN_CHEST.get(),
                SteelGear.DRIVEN_LEGS.get(), SteelGear.DRIVEN_BOOTS.get());
    }

    @SubscribeEvent
    public static void registerFluid(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() {
                return STILL_TEXTURE;
            }
            @Override public ResourceLocation getFlowingTexture() {
                return FLOWING_TEXTURE;
            }
        }, Pyrion.TYPE.get());
    }

    @SubscribeEvent
    public static void registerScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(Pyrion.TANK_MENU.get(), TankScreen::new);
        event.register(Pyrion.RESEARCH_NOTE_MENU.get(), ResearchNoteScreen::new);
        event.register(Pyrion.KILN_MENU.get(), KilnScreen::new);
        event.register(Pyrion.FORGING_MENU.get(), ForgingScreen::new);
        event.register(Pyrion.ASSEMBLY_MENU.get(), AssemblyScreen::new);
        event.register(Pyrion.STEEL_FURNACE_MENU.get(), SteelFurnaceScreen::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Pyrion.CONDENSATE.get(), WorkshopParticle.Provider::new);
        event.registerSpriteSet(Pyrion.PIPE_GLINT.get(), PipeGlint.Provider::new);
        event.registerSpriteSet(Pyrion.FORGE_SPARK.get(), WorkshopParticle.Provider::new);
        event.registerSpriteSet(Pyrion.WAVE.get(), BladeWave.Provider::new);
        event.registerSpriteSet(Pyrion.MOTH.get(), VeilMothParticle.Provider::new);
        event.registerSpriteSet(Pyrion.ASCENT.get(), DriftSeed.Provider::new);
        event.registerSpriteSet(Pyrion.RISING_FRUIT.get(), RisingFruit.Provider::new);
        event.registerSpriteSet(Pyrion.DRIFT_SEED.get(), DriftSeed.Provider::new);
        event.registerSpriteSet(Pyrion.GROVE_FIREFLY.get(), GroveFirefly.Provider::new);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Pyrion.GROVE_GATE.get(), context -> new GroveGateRenderer());
        event.registerBlockEntityRenderer(Pyrion.ANVIL_WORK.get(), context -> new AnvilRenderer());
        event.registerBlockEntityRenderer(Pyrion.RESEARCH_TOP.get(), context -> new ResearchTableRenderer());
        event.registerBlockEntityRenderer(Pyrion.APOTHECARY.get(), context -> new ApothecaryRenderer());
        event.registerBlockEntityRenderer(Pyrion.LANTERN_LIGHT.get(), context -> new LanternRenderer());
        event.registerBlockEntityRenderer(Pyrion.TROPHY_DISPLAY.get(), context -> new TrophyRenderer());
        event.registerBlockEntityRenderer(Pyrion.ROTOR.get(), context -> new SailRenderer());
        event.registerBlockEntityRenderer(Pyrion.DRIVE_BE.get(), context -> new DriveRenderer<>());
        if (Pyrion.withCreate()) CreateCoupling.registerRenderer(event);
        event.registerBlockEntityRenderer(Pyrion.STEEL_FURNACE_BE.get(), context -> new WorkshopRenderer<SteelFurnace>());
        event.registerBlockEntityRenderer(Pyrion.FORGING_BE.get(), context -> new WorkshopRenderer<ForgingTable>());
        event.registerBlockEntityRenderer(Pyrion.ASSEMBLY_BE.get(), context -> new AssemblyRenderer());
        event.registerBlockEntityRenderer(Pyrion.KILN_BE.get(), context -> new WorkshopRenderer<Kiln>());
        event.registerEntityRenderer(WoodlandFauna.BOAR.get(), BrushRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.BADGER.get(), BadgerRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.SKITTER.get(), context -> new CaveHunterRenderer(context, false));
        event.registerEntityRenderer(WoodlandFauna.SPORECAP.get(), context -> new CaveHunterRenderer(context, true));
        event.registerEntityRenderer(WoodlandFauna.DOE.get(), c -> new WildRenderer<ForestGrazer>(c, WildRenderer.Kind.DOE));
        event.registerEntityRenderer(WoodlandFauna.TORTOISE.get(), c -> new WildRenderer<ForestGrazer>(c, WildRenderer.Kind.TORTOISE));
        event.registerEntityRenderer(WoodlandFauna.SLATEBACK.get(), c -> new WildRenderer<CaveHunter>(c, WildRenderer.Kind.SLATE));
        event.registerEntityRenderer(WoodlandFauna.THORNTONGUE.get(), c -> new WildRenderer<CaveHunter>(c, WildRenderer.Kind.THORN));
        event.registerEntityRenderer(WoodlandFauna.BELL_WRAITH.get(), c -> new WildRenderer<CaveHunter>(c, WildRenderer.Kind.WRAITH));
        event.registerEntityRenderer(WoodlandFauna.GOLEM.get(), ForgeGolemRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.STAG.get(), CrownStagRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.HARE.get(), BrushRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.GLIDER.get(), GliderRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.CRAB.get(), WoodlandRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.BEETLE.get(), WoodlandRenderer::new);
        event.registerBlockEntityRenderer(Pyrion.TANK_BE.get(), context -> new TankRenderer());
    }
}



