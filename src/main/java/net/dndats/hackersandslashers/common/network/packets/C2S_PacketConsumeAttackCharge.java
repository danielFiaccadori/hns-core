package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;


public record C2S_PacketConsumeAttackCharge() implements CustomPacketPayload {

    public static final Type<C2S_PacketConsumeAttackCharge> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "consume_attack_charge"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketConsumeAttackCharge> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, C2S_PacketConsumeAttackCharge message) -> {
                    },
                    (RegistryFriendlyByteBuf buffer) -> new C2S_PacketConsumeAttackCharge()
            );

    public static void handleData(final C2S_PacketConsumeAttackCharge message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> TemporaryAttributeManager.consumeAttackCharge(context.player())).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketConsumeAttackCharge: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
