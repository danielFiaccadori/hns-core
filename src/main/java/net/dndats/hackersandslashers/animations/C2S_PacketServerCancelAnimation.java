package net.dndats.hackersandslashers.animations;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketClientCancelAnimation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

import static net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf;

public record C2S_PacketServerCancelAnimation(@Nullable ResourceLocation animationId) implements CustomPacketPayload {

    public static final Type<C2S_PacketServerCancelAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_server_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketServerCancelAnimation> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        if (msg.animationId != null) {
                            buf.writeBoolean(true);
                            buf.writeResourceLocation(msg.animationId);
                        } else {
                            buf.writeBoolean(false);
                        }
                    },
                    (buf) -> {
                        boolean hasId = buf.readBoolean();
                        ResourceLocation id = null;

                        if (hasId) {
                            id = buf.readResourceLocation();
                        }

                        return new C2S_PacketServerCancelAnimation(id);
                    }
            );

    public static void handleData(final C2S_PacketServerCancelAnimation message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                var player = context.player();
                if (!player.level().isClientSide()) {
                    if (message.animationId() != null) {
                        sendToPlayersTrackingEntityAndSelf(
                                player, new S2C_PacketClientCancelAnimation(player.getId(), message.animationId())
                        );
                    } else {
                        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                                player, new S2C_PacketClientCancelAnimation(player.getId(), null)
                        );
                    }
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling cancel packet: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<C2S_PacketServerCancelAnimation> type() {
        return TYPE;
    }

}