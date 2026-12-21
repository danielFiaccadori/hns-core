package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.ArtifactManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketUnequipPlayerArtifact(int slotIndex, boolean quickMove) implements CustomPacketPayload {

    public C2S_PacketUnequipPlayerArtifact(int slotIndex) {
        this(slotIndex, false);
    }

    public static final Type<C2S_PacketUnequipPlayerArtifact> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "unequip_player_artifact"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketUnequipPlayerArtifact> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketUnequipPlayerArtifact message) -> {
                buffer.writeInt(message.slotIndex());
                buffer.writeBoolean(message.quickMove());
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketUnequipPlayerArtifact(
                    buffer.readInt(),
                    buffer.readBoolean()
            ));

    public static void handleData(final C2S_PacketUnequipPlayerArtifact message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player != null) {
                    ArtifactManager.handleUnequipRequest(player, message.slotIndex(), message.quickMove());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketUnequipPlayerArtifact: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
