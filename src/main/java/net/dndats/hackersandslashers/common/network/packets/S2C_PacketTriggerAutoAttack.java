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

/**
 * Server-to-Client packet that instructs the receiving client to trigger an attack swing.
 * Supports auto-attack counts, power attacks, combo index overrides, and arbitrary custom WeaponComboStep JSON payloads.
 */
public record S2C_PacketTriggerAutoAttack(int count, boolean isPowerAttack, int comboIndexOverride, String customStepJson) implements CustomPacketPayload {

    public S2C_PacketTriggerAutoAttack(int count, boolean isPowerAttack) {
        this(count, isPowerAttack, -1, "");
    }

    public S2C_PacketTriggerAutoAttack(String customStepJson) {
        this(1, false, -1, customStepJson != null ? customStepJson : "");
    }

    public static final Type<S2C_PacketTriggerAutoAttack> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trigger_auto_attack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketTriggerAutoAttack> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketTriggerAutoAttack message) -> {
                        buffer.writeVarInt(message.count());
                        buffer.writeBoolean(message.isPowerAttack());
                        buffer.writeVarInt(message.comboIndexOverride());
                        buffer.writeUtf(message.customStepJson() != null ? message.customStepJson() : "");
                    },
                    (RegistryFriendlyByteBuf buffer) -> {
                        int count = buffer.readVarInt();
                        boolean isPowerAttack = buffer.readBoolean();
                        int comboIndex = buffer.readVarInt();
                        String stepJson = buffer.readUtf();
                        return new S2C_PacketTriggerAutoAttack(count, isPowerAttack, comboIndex, stepJson);
                    }
            );

    public static void handleData(final S2C_PacketTriggerAutoAttack message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketTriggerAutoAttack: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
