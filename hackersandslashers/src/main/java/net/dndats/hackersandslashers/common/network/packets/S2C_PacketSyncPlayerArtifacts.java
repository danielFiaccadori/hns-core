package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.network.ClientPayloadHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record S2C_PacketSyncPlayerArtifacts(List<ItemStack> artifacts) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncPlayerArtifacts> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_player_artifacts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncPlayerArtifacts> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, S2C_PacketSyncPlayerArtifacts message) -> {
                buffer.writeInt(message.artifacts().size());
                for (ItemStack stack : message.artifacts()) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
                }
            }, (RegistryFriendlyByteBuf buffer) -> {
                int size = buffer.readInt();
                List<ItemStack> list = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    list.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
                }
                return new S2C_PacketSyncPlayerArtifacts(list);
            });

    public static void handleData(final S2C_PacketSyncPlayerArtifacts message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message)).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling S2C_PacketSyncPlayerArtifacts: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
