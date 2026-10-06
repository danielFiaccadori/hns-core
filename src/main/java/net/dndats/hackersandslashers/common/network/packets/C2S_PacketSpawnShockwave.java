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

public record C2S_PacketSpawnShockwave(double x, double y, double z, float radius, java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> impactSounds) implements CustomPacketPayload {

    public static final Type<C2S_PacketSpawnShockwave> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_shockwave"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSpawnShockwave> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeDouble(msg.x());
                        buf.writeDouble(msg.y());
                        buf.writeDouble(msg.z());
                        buf.writeFloat(msg.radius());
                        if (msg.impactSounds != null) {
                            buf.writeInt(msg.impactSounds.size());
                            for (net.dndats.hackersandslashers.datapacks.models.SoundLayer layer : msg.impactSounds) {
                                layer.write(buf);
                            }
                        } else {
                            buf.writeInt(0);
                        }
                    },
                    (buf) -> {
                        double x = buf.readDouble();
                        double y = buf.readDouble();
                        double z = buf.readDouble();
                        float radius = buf.readFloat();
                        int soundsCount = buf.readInt();
                        java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> impactSounds = null;
                        if (soundsCount > 0) {
                            impactSounds = new java.util.ArrayList<>(soundsCount);
                            for (int i = 0; i < soundsCount; i++) {
                                impactSounds.add(net.dndats.hackersandslashers.datapacks.models.SoundLayer.read(buf));
                            }
                        }
                        return new C2S_PacketSpawnShockwave(x, y, z, radius, impactSounds);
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

            SoundEffects.playGroundImpactSound(player, new BlockPos((int)spawnX, (int)spawnY, (int)spawnZ), message.impactSounds());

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
