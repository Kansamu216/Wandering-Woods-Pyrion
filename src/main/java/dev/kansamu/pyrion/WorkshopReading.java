package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** A last observation for the inventory tooltip. Never changes the held stack. */
record WorkshopReading(ResourceLocation tool, ResourceLocation dimension, BlockPos position, Component text)
        implements CustomPacketPayload {
    static final Type<WorkshopReading> TYPE = new Type<>(Pyrion.id("workshop_reading"));
    static final StreamCodec<RegistryFriendlyByteBuf, WorkshopReading> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, WorkshopReading::tool,
            ResourceLocation.STREAM_CODEC, WorkshopReading::dimension,
            BlockPos.STREAM_CODEC, WorkshopReading::position,
            ComponentSerialization.TRUSTED_STREAM_CODEC, WorkshopReading::text, WorkshopReading::new);

    @Override public Type<WorkshopReading> type() { return TYPE; }

    static void note(Player player, Component text) {
        note(player, Pyrion.JOURNAL.get(), player.blockPosition(), text);
    }

    static void note(Player player, Item tool, BlockPos pos, Component text) {
        if (player instanceof ServerPlayer server && !(server instanceof FakePlayer)) {
            PacketDistributor.sendToPlayer(server, new WorkshopReading(BuiltInRegistries.ITEM.getKey(tool),
                    player.level().dimension().location(), SableBridge.worldPosition(player.level(), pos).immutable(), text));
        }
    }
}
