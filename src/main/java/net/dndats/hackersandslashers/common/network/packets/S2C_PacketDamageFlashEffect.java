package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketDamageFlashEffect(int targetEntityId, String damageTag, boolean isCritical, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) implements CustomPacketPayload {

    public static final Type<S2C_PacketDamageFlashEffect> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "damage_flash_effect_message"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketDamageFlashEffect> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketDamageFlashEffect message) -> {
                buffer.writeInt(message.targetEntityId);
                buffer.writeUtf(message.damageTag);
                buffer.writeBoolean(message.isCritical);
                buffer.writeUtf(message.hitType.name());
                buffer.writeFloat(message.squashRatio);
                buffer.writeBoolean(message.isLethal);
                buffer.writeFloat(message.moveDirX);
                buffer.writeFloat(message.moveDirY);
                buffer.writeFloat(message.moveDirZ);
            }, (RegistryFriendlyByteBuf buffer) -> new S2C_PacketDamageFlashEffect(buffer.readInt(), buffer.readUtf(), buffer.readBoolean(), HitType.fromString(buffer.readUtf()), buffer.readFloat(), buffer.readBoolean(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat()));

    public static void handleData(final S2C_PacketDamageFlashEffect message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketDamageFlashEffect: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}