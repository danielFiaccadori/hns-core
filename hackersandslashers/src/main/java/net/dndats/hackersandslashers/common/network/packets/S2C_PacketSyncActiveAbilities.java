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

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client packet synchronizing the ordered list of currently active timed abilities
 * so client-side input hooks (such as {@code onAttackInput}) resolve active ability state in multiplayer.
 */
public record S2C_PacketSyncActiveAbilities(List<ResourceLocation> activeAbilityIds) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncActiveAbilities> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_active_abilities"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncActiveAbilities> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.collection(ArrayList::new)),
                    S2C_PacketSyncActiveAbilities::activeAbilityIds,
                    S2C_PacketSyncActiveAbilities::new
            );

    public static void handleData(final S2C_PacketSyncActiveAbilities message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
