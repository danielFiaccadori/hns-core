package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketUpdateClientTargetData(int mobId, List<Integer> targetIds) implements CustomPacketPayload {

    public static final Type<S2C_PacketUpdateClientTargetData> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "s2c_sync_client_target_data"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketUpdateClientTargetData> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeVarInt(packet.mobId());
                        buf.writeCollection(packet.targetIds(), FriendlyByteBuf::writeVarInt);
                    },
                    (buf) -> {
                        int mobId = buf.readVarInt();
                        List<Integer> targetIds = buf.readList(FriendlyByteBuf::readVarInt);
                        return new S2C_PacketUpdateClientTargetData(mobId, targetIds);
                    }
            );

    public static void handleData(final S2C_PacketUpdateClientTargetData message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
