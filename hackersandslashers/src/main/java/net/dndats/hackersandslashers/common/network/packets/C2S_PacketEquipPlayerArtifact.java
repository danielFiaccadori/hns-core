package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.ArtifactManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record C2S_PacketEquipPlayerArtifact(int slotIndex, int sourceInvSlot, ItemStack stack) implements CustomPacketPayload {

    public C2S_PacketEquipPlayerArtifact(int slotIndex, ItemStack stack) {
        this(slotIndex, -1, stack);
    }

    public static final Type<C2S_PacketEquipPlayerArtifact> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "equip_player_artifact"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketEquipPlayerArtifact> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketEquipPlayerArtifact message) -> {
                buffer.writeInt(message.slotIndex());
                buffer.writeInt(message.sourceInvSlot());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, message.stack());
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketEquipPlayerArtifact(
                    buffer.readInt(),
                    buffer.readInt(),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)
            ));

    public static void handleData(final C2S_PacketEquipPlayerArtifact message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player != null) {
                    ArtifactManager.handleEquipRequest(player, message.slotIndex(), message.sourceInvSlot(), message.stack());
                }
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketEquipPlayerArtifact: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
