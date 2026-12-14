package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Server-to-client packet synchronizing remaining cooldown ticks for a specific ability
 * (using {@code 0} to clear an active cooldown immediately).
 */
public record S2C_PacketSyncAbilityCooldown(ResourceLocation abilityId, int remainingTicks) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncAbilityCooldown> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_ability_cooldown"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncAbilityCooldown> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC,
                    S2C_PacketSyncAbilityCooldown::abilityId,
                    ByteBufCodecs.VAR_INT,
                    S2C_PacketSyncAbilityCooldown::remainingTicks,
                    S2C_PacketSyncAbilityCooldown::new
            );

    public static void handleData(final S2C_PacketSyncAbilityCooldown message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
