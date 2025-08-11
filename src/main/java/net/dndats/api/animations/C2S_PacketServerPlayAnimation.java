package net.dndats.api.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketServerPlayAnimation(String animationName) implements CustomPacketPayload {

    public static final Type<C2S_PacketServerPlayAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerPlayAnimation> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketServerPlayAnimation message) ->
                    buffer.writeUtf(message.animationName()), (RegistryFriendlyByteBuf buffer) -> new C2S_PacketServerPlayAnimation(buffer.readUtf()));


    public static void handleData(final C2S_PacketServerPlayAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                if (!context.player().level().isClientSide()) {
                    PlayerAnimator.playAnimation(context.player().level(), context.player(), message.animationName());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @Override
    public @NotNull Type<C2S_PacketServerPlayAnimation> type() {
        return TYPE;
    }


}
