package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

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
            context.enqueueWork(() -> handleClient(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketSpawnShockwaveParticle: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSpawnShockwaveParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        double x = message.x();
        double y = message.y();
        double z = message.z();
        float radius = message.radius();

        // Spawn the main shockwave ring
        level.addParticle(ModParticles.SHOCKWAVE.get(), x, y, z, radius, 0, 0);

        // Spawn heavy sparks exploding outwards in a flat ring (upside-down hat)
        for (int i = 0; i < 30; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            // Scale the speed based on the shockwave radius so they fly up to a maximum of 50% of the shockwave
            double lateralSpeed = (radius * 0.15) + (level.random.nextDouble() * 0.15); 
            
            double dirX = Math.cos(angle) * lateralSpeed;
            double dirZ = Math.sin(angle) * lateralSpeed;
            double dirY = level.random.nextDouble() * 0.15 + 0.05; // Barely goes up

            level.addParticle(ModParticles.HEAVY_ATTACK_SPARK.get(), x, y, z, dirX, dirY, dirZ);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
