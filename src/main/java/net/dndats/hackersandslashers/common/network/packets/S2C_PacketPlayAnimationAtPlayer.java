package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketPlayAnimationAtPlayer(
        String animationName,
        int entityId,
        float speed,
        boolean shouldMirror,
        String layer
) implements CustomPacketPayload {

    public S2C_PacketPlayAnimationAtPlayer(String animationName, int entityId, float speed, boolean shouldMirror) {
        this(animationName, entityId, speed, shouldMirror, "");
    }

    public S2C_PacketPlayAnimationAtPlayer {
        layer = layer != null ? layer : "";
    }

    public static final Type<S2C_PacketPlayAnimationAtPlayer> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_clients_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPlayAnimationAtPlayer> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> {
                buf.writeUtf(msg.animationName);
                buf.writeInt(msg.entityId);
                buf.writeFloat(msg.speed);
                buf.writeBoolean(msg.shouldMirror);
                buf.writeUtf(msg.layer);
            }, buf -> new S2C_PacketPlayAnimationAtPlayer(
                    buf.readUtf(), buf.readInt(), buf.readFloat(), buf.readBoolean(), buf.readUtf()
            ));

    public static void handleData(final S2C_PacketPlayAnimationAtPlayer message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                HackersAndSlashers.LOGGER.error("Error handling ohAttack packet: {}", e.getMessage());
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
