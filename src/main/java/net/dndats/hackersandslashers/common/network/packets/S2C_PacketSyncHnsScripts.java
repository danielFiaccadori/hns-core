package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Server-to-client packet carrying GZIP-compressed raw datapack {@code .hns} and legacy {@code .json}
 * script sources so remote multiplayer clients recompile full script definitions and event ASTs.
 */
public record S2C_PacketSyncHnsScripts(byte[] compressedBundle) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncHnsScripts> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_hns_scripts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncHnsScripts> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeByteArray(packet.compressedBundle() != null ? packet.compressedBundle() : new byte[0]),
                    buf -> new S2C_PacketSyncHnsScripts(buf.readByteArray())
            );

    public static void handleData(final S2C_PacketSyncHnsScripts message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

