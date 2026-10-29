package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketCancelMobAnimation(int entityId) implements CustomPacketPayload {

    public static final Type<S2C_PacketCancelMobAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_mob_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketCancelMobAnimation> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> buf.writeInt(msg.entityId),
                    buf -> new S2C_PacketCancelMobAnimation(buf.readInt())
            );

    public static void handleData(final S2C_PacketCancelMobAnimation message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handleMobAnimationCancel(message)).exceptionally(e -> {
                HackersAndSlashers.LOGGER.error("Error handling mob cancel packet: {}", e.getMessage());
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<S2C_PacketCancelMobAnimation> type() {
        return TYPE;
    }
}
