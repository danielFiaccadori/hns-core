package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2C_PacketGrappleSync(int grapplerId, int targetId, boolean isGrappling) implements CustomPacketPayload {

    public static final Type<S2C_PacketGrappleSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "s2c_grapple_sync"));

    public static final StreamCodec<FriendlyByteBuf, S2C_PacketGrappleSync> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                buf.writeInt(pkt.grapplerId());
                buf.writeInt(pkt.targetId());
                buf.writeBoolean(pkt.isGrappling());
            },
            buf -> new S2C_PacketGrappleSync(buf.readInt(), buf.readInt(), buf.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.flow().isClientbound()) {
                handleClient();
            }
        });
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient() {
        if (Minecraft.getInstance().level != null) {
            Entity grappler = Minecraft.getInstance().level.getEntity(grapplerId);
            if (grappler instanceof Player player) {
                var data = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
                data.setGrappling(isGrappling);
                data.setGrappledTargetId(targetId);
            }
        }
    }
}
