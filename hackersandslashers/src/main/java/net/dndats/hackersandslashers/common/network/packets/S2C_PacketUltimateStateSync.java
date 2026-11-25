package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketUltimateStateSync(boolean isActive) implements CustomPacketPayload {

    public static final Type<S2C_PacketUltimateStateSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "ultimate_state_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketUltimateStateSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, S2C_PacketUltimateStateSync::isActive,
            S2C_PacketUltimateStateSync::new
    );

    public static void handleData(final S2C_PacketUltimateStateSync message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> {
                ClientPayloadHandler.handle(message);
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
