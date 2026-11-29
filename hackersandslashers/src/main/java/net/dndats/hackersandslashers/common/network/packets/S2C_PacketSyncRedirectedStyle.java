package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Synchronizes an active FightStyle redirection ID (or empty string to clear) from server to owning client.
 */
public record S2C_PacketSyncRedirectedStyle(String styleId) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncRedirectedStyle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_redirected_style"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncRedirectedStyle> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, S2C_PacketSyncRedirectedStyle::styleId,
                    S2C_PacketSyncRedirectedStyle::new
            );

    public static void handleData(final S2C_PacketSyncRedirectedStyle message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
