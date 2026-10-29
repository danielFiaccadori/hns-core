package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;

public record S2C_PacketPutShadowFormTimeout(UUID observerUUID, UUID attackerUUID) implements CustomPacketPayload {

    public static final Type<S2C_PacketPutShadowFormTimeout> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "shadow_form_timeout"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketPutShadowFormTimeout> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketPutShadowFormTimeout message) -> {
                        buffer.writeUUID(message.observerUUID);
                        buffer.writeUUID(message.attackerUUID);
                    },
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketPutShadowFormTimeout(buffer.readUUID(), buffer.readUUID())
            );

    public static void handleData(final S2C_PacketPutShadowFormTimeout message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error while trying to process S2C_PacketPutShadowFormTimeout: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
