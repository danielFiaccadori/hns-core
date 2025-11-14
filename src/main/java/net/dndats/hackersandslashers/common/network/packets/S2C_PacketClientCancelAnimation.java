package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketClientCancelAnimation(int entityId) implements CustomPacketPayload {

    public static final Type<S2C_PacketClientCancelAnimation> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "cancel_animation_at_player"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketClientCancelAnimation> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> buf.writeInt(msg.entityId), buf -> new S2C_PacketClientCancelAnimation(buf.readInt()));

    public static void handleData(final S2C_PacketClientCancelAnimation message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                HackersAndSlashers.LOGGER.error("Error handling cancel animation packet: {}", e.getMessage());
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketClientCancelAnimation message) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof Player player) {
            PlayerAnimator.cancelAnimation(level, player);
        }
    }

    @Override
    public @NotNull Type<S2C_PacketClientCancelAnimation> type() {
        return TYPE;
    }

}
