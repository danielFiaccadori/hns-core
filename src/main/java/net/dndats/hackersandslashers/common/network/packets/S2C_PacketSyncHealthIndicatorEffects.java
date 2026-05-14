package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.HealthIndicatorRenderer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record S2C_PacketSyncHealthIndicatorEffects(int entityId, List<ResourceLocation> effects) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncHealthIndicatorEffects> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_health_indicator_effects"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncHealthIndicatorEffects> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeVarInt(packet.entityId());
                        buf.writeVarInt(packet.effects().size());
                        for (ResourceLocation rl : packet.effects()) {
                            buf.writeResourceLocation(rl);
                        }
                    },
                    buf -> {
                        int id = buf.readVarInt();
                        int size = buf.readVarInt();
                        List<ResourceLocation> list = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            list.add(buf.readResourceLocation());
                        }
                        return new S2C_PacketSyncHealthIndicatorEffects(id, list);
                    }
            );

    public static void handleData(final S2C_PacketSyncHealthIndicatorEffects message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClient(message));
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(S2C_PacketSyncHealthIndicatorEffects message) {
        HealthIndicatorRenderer.updateSyncedEffects(message.entityId(), message.effects());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}