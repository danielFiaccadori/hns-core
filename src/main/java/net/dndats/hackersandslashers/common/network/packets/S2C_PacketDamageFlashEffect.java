package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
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

public record S2C_PacketDamageFlashEffect(int targetEntityId, String damageTag, boolean isCritical) implements CustomPacketPayload {

    public static final Type<S2C_PacketDamageFlashEffect> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "damage_flash_effect_message"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketDamageFlashEffect> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketDamageFlashEffect message) -> {
                buffer.writeInt(message.targetEntityId);
                buffer.writeUtf(message.damageTag);
                buffer.writeBoolean(message.isCritical);
            }, (RegistryFriendlyByteBuf buffer) -> new S2C_PacketDamageFlashEffect(buffer.readInt(), buffer.readUtf(), buffer.readBoolean()));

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
            ClientConfig.DamageFlashColors flashConfig = HackersAndSlashersClient.config.damage_flash_colors;
            int finalColor;

            if (message.isCritical()) {
                finalColor = flashConfig.CRITICAL_HIT;
            } else if (message.damageTag().contains("fire")) {
                finalColor = flashConfig.FIRE;
            } else if (message.damageTag().contains("magic")) {
                finalColor = flashConfig.MAGIC;
            } else {
                finalColor = flashConfig.DEFAULT;
            }

            DamageFlashManager.setFlash(targetEntity, finalColor);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}