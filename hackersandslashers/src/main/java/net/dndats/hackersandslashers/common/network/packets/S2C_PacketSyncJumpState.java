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
 * Server-to-Client packet synchronizing a player's {@link net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpOrigin}
 * when an active jump is interrupted on the server (e.g., by knockback or external damage).
 */
public record S2C_PacketSyncJumpState(int originOrdinal) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncJumpState> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_jump_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncJumpState> STREAM_CODEC =
            StreamCodec.of(
                    (RegistryFriendlyByteBuf buffer, S2C_PacketSyncJumpState msg) -> buffer.writeVarInt(msg.originOrdinal()),
                    (RegistryFriendlyByteBuf buffer) -> new S2C_PacketSyncJumpState(buffer.readVarInt())
            );

    public static void handleData(final S2C_PacketSyncJumpState message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketSyncJumpState: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
