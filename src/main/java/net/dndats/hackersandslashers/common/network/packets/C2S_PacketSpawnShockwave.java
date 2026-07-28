package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.assets.SoundEffects;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.extras.rework.sweeping.ShockwaveEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketSpawnShockwave(BlockPos pos) implements CustomPacketPayload {

    public static final Type<C2S_PacketSpawnShockwave> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spawn_shockwave"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketSpawnShockwave> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> buf.writeBlockPos(msg.pos()),
                    (buf) -> new C2S_PacketSpawnShockwave(buf.readBlockPos())
            );

    public static void handleData(final C2S_PacketSpawnShockwave message, final IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            ServerLevel level = player.serverLevel();

            // Validation: Prevent client from spawning shockwaves far away
            if (player.distanceToSqr(message.pos().getX(), message.pos().getY(), message.pos().getZ()) > 100.0) {
                return;
            }

            double spawnX = message.pos.getX();
            double spawnY = message.pos.getY() + 1.2;
            double spawnZ = message.pos.getZ();

            SoundEffects.playGroundImpactSound(player, message.pos());

            ShockwaveEntity shockwave = new ShockwaveEntity(level, spawnX, spawnY, spawnZ);
            level.addFreshEntity(shockwave);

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
