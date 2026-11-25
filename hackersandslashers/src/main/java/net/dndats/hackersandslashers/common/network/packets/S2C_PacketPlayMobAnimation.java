package net.dndats.hackersandslashers.common.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2C_PacketPlayMobAnimation(int entityId, ResourceLocation animationId, float haste) implements CustomPacketPayload {

    public static final Type<S2C_PacketPlayMobAnimation> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "play_mob_animation"));

    public static final StreamCodec<FriendlyByteBuf, S2C_PacketPlayMobAnimation> STREAM_CODEC = StreamCodec.ofMember(
            S2C_PacketPlayMobAnimation::write, S2C_PacketPlayMobAnimation::new
    );

    public S2C_PacketPlayMobAnimation(FriendlyByteBuf buf) {
        this(buf.readInt(), buf.readResourceLocation(), buf.readFloat());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeResourceLocation(animationId);
        buf.writeFloat(haste);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handleData(IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientPayloadHandler.handlePlayMobAnimation(this);
        });
    }
}
