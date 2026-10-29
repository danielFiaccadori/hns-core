package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketDamageVignette(float damage, float maxHealth) implements CustomPacketPayload {

    public static final Type<S2C_PacketDamageVignette> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "damage_vignette"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketDamageVignette> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, message) -> {
                        buffer.writeFloat(message.damage());
                        buffer.writeFloat(message.maxHealth());
                    },
                    buffer -> new S2C_PacketDamageVignette(buffer.readFloat(), buffer.readFloat())
            );

    public static void handleData(final S2C_PacketDamageVignette message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error processing S2C_PacketDamageVignette: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
