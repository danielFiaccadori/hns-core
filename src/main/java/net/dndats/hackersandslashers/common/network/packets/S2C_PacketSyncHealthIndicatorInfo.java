package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2C_PacketSyncHealthIndicatorInfo(int entityId, float health, float absorption) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncHealthIndicatorInfo> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_health_indicator_info"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncHealthIndicatorInfo> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeVarInt(packet.entityId());
                        buf.writeFloat(packet.health());
                        buf.writeFloat(packet.absorption());
                    },
                    buf -> new S2C_PacketSyncHealthIndicatorInfo(buf.readVarInt(), buf.readFloat(), buf.readFloat())
            );

    public static void handleData(final S2C_PacketSyncHealthIndicatorInfo message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message));
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSyncHealthIndicatorInfo message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(message.entityId());
            if (entity instanceof LivingEntity living) {
                // Atualiza a vida instantaneamente, corrigindo a lerdeza do PvP Vanilla!
                living.setHealth(message.health());
                living.setAbsorptionAmount(message.absorption());
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}