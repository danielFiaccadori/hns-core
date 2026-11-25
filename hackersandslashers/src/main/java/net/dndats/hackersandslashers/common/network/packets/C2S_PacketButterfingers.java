package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2S_PacketButterfingers() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<C2S_PacketButterfingers> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "c2s_butterfingers"));

    public static final StreamCodec<FriendlyByteBuf, C2S_PacketButterfingers> STREAM_CODEC = StreamCodec.unit(new C2S_PacketButterfingers());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleData(final C2S_PacketButterfingers data, final IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                // Set a tag so ItemTossEvent knows this was a butterfingers drop
                player.getTags().add("hns_butterfingers_drop");
            }
        });
    }
}
