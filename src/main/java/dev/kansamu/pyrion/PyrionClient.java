package dev.kansamu.pyrion;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class PyrionClient {
    static final ResourceLocation STILL_TEXTURE = Pyrion.id("block/pyrion_still");
    static final ResourceLocation FLOWING_TEXTURE = Pyrion.id("block/pyrion_flow");
    @SubscribeEvent
    public static void registerArmor(RegisterClientExtensionsEvent event) {
        event.registerItem(new SteelArmorModels(), SteelGear.HELMET.get(), SteelGear.CHEST.get(),
                SteelGear.LEGS.get(), SteelGear.BOOTS.get());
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
        event.register(Pyrion.KILN_MENU.get(), KilnScreen::new);
        event.register(Pyrion.STEEL_FURNACE_MENU.get(), SteelFurnaceScreen::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Pyrion.GROVE_FIREFLY.get(), GroveFirefly.Provider::new);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Pyrion.STEEL_FURNACE_BE.get(), context -> new WorkshopRenderer<SteelFurnace>());
        event.registerBlockEntityRenderer(Pyrion.KILN_BE.get(), context -> new WorkshopRenderer<Kiln>());
        event.registerEntityRenderer(WoodlandFauna.CRAB.get(), WoodlandRenderer::new);
        event.registerEntityRenderer(WoodlandFauna.BEETLE.get(), WoodlandRenderer::new);
        event.registerEntityRenderer(FerryCrab.TYPE.get(), FerryCrabRenderer::new);
        event.registerBlockEntityRenderer(Pyrion.TANK_BE.get(), context -> new TankRenderer());
    }
}



