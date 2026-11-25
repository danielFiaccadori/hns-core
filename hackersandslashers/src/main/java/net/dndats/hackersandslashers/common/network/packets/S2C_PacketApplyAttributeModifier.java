package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;


public record S2C_PacketApplyAttributeModifier(
        ResourceLocation modifierId,
        ResourceLocation attributeId,
        double amount,
        int operationOrdinal,
        int charges,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<S2C_PacketApplyAttributeModifier> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "apply_attribute_modifier"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketApplyAttributeModifier> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketApplyAttributeModifier message) -> {
                        buffer.writeResourceLocation(message.modifierId());
                        buffer.writeResourceLocation(message.attributeId());
                        buffer.writeDouble(message.amount());
                        buffer.writeVarInt(message.operationOrdinal());
                        buffer.writeVarInt(message.charges());
                        buffer.writeVarInt(message.durationTicks());
                    },
                    (RegistryFriendlyByteBuf buffer) -> {
                        ResourceLocation modifierId = buffer.readResourceLocation();
                        ResourceLocation attributeId = buffer.readResourceLocation();
                        double amount = buffer.readDouble();
                        int operationOrdinal = buffer.readVarInt();
                        int charges = buffer.readVarInt();
                        int durationTicks = buffer.readVarInt();
                        return new S2C_PacketApplyAttributeModifier(modifierId, attributeId, amount, operationOrdinal, charges, durationTicks);
                    }
            );

    public static void handleData(final S2C_PacketApplyAttributeModifier message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketApplyAttributeModifier: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
