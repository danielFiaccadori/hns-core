package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public record S2C_PacketSyncMobSightLevel(int entityId, UUID playerUUID, byte sightLevel) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncMobSightLevel> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_mob_sight_level"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncMobSightLevel> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> {
                buf.writeInt(msg.entityId);
                buf.writeUUID(msg.playerUUID);
                buf.writeByte(msg.sightLevel);
            }, buf -> new S2C_PacketSyncMobSightLevel(buf.readInt(), buf.readUUID(), buf.readByte()));

    public static void handleData(final S2C_PacketSyncMobSightLevel message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                HackersAndSlashers.LOGGER.error("Error handling sight level sync packet: {}", e.getMessage());
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketSyncMobSightLevel message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity entity = mc.level.getEntity(message.entityId());
        if (entity instanceof Mob mob) {
            var neuralData = mob.getData(ModDataAttachments.MOB_DATA);
            // double value mapped from 0 to 100
            neuralData.getSightedPlayers().put(message.playerUUID(), (double) message.sightLevel());
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
