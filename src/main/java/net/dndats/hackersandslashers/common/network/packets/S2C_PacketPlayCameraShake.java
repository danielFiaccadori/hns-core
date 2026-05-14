package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record S2C_PacketPlayCameraShake(int duration, float intensity) implements CustomPacketPayload {

    public static final Type<S2C_PacketPlayCameraShake> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_camera_shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPlayCameraShake> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketPlayCameraShake message) -> {
                buffer.writeInt(message.duration);
                buffer.writeFloat(message.intensity);
            }, (RegistryFriendlyByteBuf buffer) -> new S2C_PacketPlayCameraShake(buffer.readInt(), buffer.readFloat()));

    public static void handleData(final S2C_PacketPlayCameraShake message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });

        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketPlayCameraShake message) {
        if (HackersAndSlashersClient.config != null && HackersAndSlashersClient.config.combat_particles.enable_critical_burst) {
            CameraEffects.triggerCameraShake(message.duration, message.intensity);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

}
