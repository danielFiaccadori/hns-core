package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketSpawnShockwave(double x, double y, double z, float radius, String impactSound) implements CustomPacketPayload {

    public static final Type<C2S_PacketSpawnShockwave> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_shockwave"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSpawnShockwave> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeDouble(msg.x());
                        buf.writeDouble(msg.y());
                        buf.writeDouble(msg.z());
                        buf.writeFloat(msg.radius());
                        buf.writeUtf(msg.impactSound != null ? msg.impactSound : "");
                    },
                    (buf) -> {
                        double x = buf.readDouble();
                        double y = buf.readDouble();
                        double z = buf.readDouble();
                        float radius = buf.readFloat();
                        String impactSound = buf.readUtf();
                        if (impactSound.isEmpty()) impactSound = null;
                        return new C2S_PacketSpawnShockwave(x, y, z, radius, impactSound);
                    }
            );

    public static void handleData(final C2S_PacketSpawnShockwave message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            ServerLevel level = player.serverLevel();

            // Validation: Prevent client from spawning shockwaves far away
            if (player.distanceToSqr(message.x(), message.y(), message.z()) > 100.0) {
                return;
            }

            double spawnX = message.x();
            double spawnY = message.y();
            double spawnZ = message.z();
            float radius = message.radius();

            SoundEffects.playGroundImpactSound(player, new BlockPos((int)spawnX, (int)spawnY, (int)spawnZ), message.impactSound());

            // Broadcast the new particle to everyone tracking the area
            PacketDistributor.sendToPlayersInDimension(level, new S2C_PacketSpawnShockwaveParticle(spawnX, spawnY, spawnZ, radius));

        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal("HnS Hit Error: " + e.getMessage()));
            return null;
        });
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
