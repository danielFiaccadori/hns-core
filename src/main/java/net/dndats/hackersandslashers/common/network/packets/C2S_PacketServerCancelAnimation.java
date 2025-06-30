package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;

import net.dndats.hackersandslashers.client.animations.PlayerAnimator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketServerCancelAnimation() implements CustomPacketPayload {

    public static final Type<C2S_PacketServerCancelAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerCancelAnimation> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketServerCancelAnimation message) -> {
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketServerCancelAnimation());

    public static void handleData(final C2S_PacketServerCancelAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (!context.player().level().isClientSide()) {
                    PlayerAnimator.cancelAnimation(context.player().level(), context.player());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @Override
    public @NotNull Type<C2S_PacketServerCancelAnimation> type() {
        return TYPE;
    }

}
