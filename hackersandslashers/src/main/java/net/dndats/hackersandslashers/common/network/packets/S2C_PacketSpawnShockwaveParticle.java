package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketSpawnShockwaveParticle(double x, double y, double z, float radius) implements CustomPacketPayload {

    public static final Type<S2C_PacketSpawnShockwaveParticle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_shockwave_particle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSpawnShockwaveParticle> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSpawnShockwaveParticle message) -> {
                        buffer.writeDouble(message.x());
                        buffer.writeDouble(message.y());
                        buffer.writeDouble(message.z());
                        buffer.writeFloat(message.radius());
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSpawnShockwaveParticle(
                            buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readFloat())
            );

    public static void handleData(final S2C_PacketSpawnShockwaveParticle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnShockwaveParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
