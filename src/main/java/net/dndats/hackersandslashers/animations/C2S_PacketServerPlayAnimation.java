package net.dndats.hackersandslashers.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketServerPlayAnimation(String animationName, float speed, boolean shouldMirror) implements CustomPacketPayload {

    public static final Type<C2S_PacketServerPlayAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerPlayAnimation> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketServerPlayAnimation message) -> {
                        buffer.writeUtf(message.animationName() != null ? message.animationName() : "");
                        buffer.writeFloat(message.speed());
                        buffer.writeBoolean(message.shouldMirror());
                    },
                    (RegistryFriendlyByteBuf buffer) ->
                            new C2S_PacketServerPlayAnimation(buffer.readUtf(), buffer.readFloat(), buffer.readBoolean())
            );

    public static void handleData(final C2S_PacketServerPlayAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();
                if (!player.level().isClientSide()) {
                    PacketDistributor.sendToPlayersTrackingEntity(
                            player,
                            new S2C_PacketPlayAnimationAtPlayer(message.animationName(), player.getId(), message.speed(), message.shouldMirror())
                    );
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
