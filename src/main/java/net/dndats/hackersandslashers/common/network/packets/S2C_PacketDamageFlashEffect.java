package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.Minecraft;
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

import net.dndats.hackersandslashers.datapacks.enums.HitType;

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
            context.enqueueWork(() -> handleClientData(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketDamageFlashEffect: " + e.getMessage()));
                return null;
            });
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClientData(S2C_PacketDamageFlashEffect message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity targetEntity = mc.level.getEntity(message.targetEntityId());
        if (targetEntity != null) {
            int finalColor;

            if (message.isCritical()) {
                finalColor = ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get();

                // Reuses the packet to start the hit-stop feature
                HitStopManager.trigger(targetEntity, 4);
                
            } else if (message.damageTag().contains("fire")) {
                finalColor = ClientConfig.DAMAGE_FLASH_FIRE.get();
            } else if (message.damageTag().contains("magic")) {
                finalColor = ClientConfig.DAMAGE_FLASH_MAGIC.get();
            } else {
                finalColor = ClientConfig.DAMAGE_FLASH_DEFAULT.get();
            }

            DamageFlashManager.setFlash(targetEntity, finalColor, message.hitType(), message.squashRatio(), message.isLethal(), message.moveDirX(), message.moveDirY(), message.moveDirZ());
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}