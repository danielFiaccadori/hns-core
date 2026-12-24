package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;

public record C2S_PacketGrappleState(int targetId, boolean isGrappling, boolean isGrappledToBack) implements CustomPacketPayload {

    public static final Type<C2S_PacketGrappleState> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "c2s_grapple_state"));

    public static final StreamCodec<FriendlyByteBuf, C2S_PacketGrappleState> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                buf.writeInt(pkt.targetId());
                buf.writeBoolean(pkt.isGrappling());
                buf.writeBoolean(pkt.isGrappledToBack());
            },
            buf -> new C2S_PacketGrappleState(buf.readInt(), buf.readBoolean(), buf.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player != null) {
                // If grappling, we set no gravity to prevent the server pulling the player down
                player.setNoGravity(isGrappling);
                var data = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
                data.setGrappling(isGrappling);
                data.setGrappledTargetId(targetId);
                data.setGrappledToBack(isGrappledToBack);

                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(serverPlayer, new S2C_PacketGrappleSync(player.getId(), targetId, isGrappling));
                }
            }
        });
    }
}
