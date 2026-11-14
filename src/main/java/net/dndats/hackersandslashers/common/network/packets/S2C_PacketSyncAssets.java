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

import java.util.HashMap;
import java.util.Map;

/**
 * Server-to-Client network packet synchronizing raw dynamic assets (sounds and textures)
 * from datapacks to the client's in-memory AssetCache and VirtualPackResources.
 */
public record S2C_PacketSyncAssets(
        int batchIndex,
        int totalBatches,
        Map<ResourceLocation, byte[]> sounds,
        Map<ResourceLocation, byte[]> textures
) implements CustomPacketPayload {

    public S2C_PacketSyncAssets(Map<ResourceLocation, byte[]> sounds, Map<ResourceLocation, byte[]> textures) {
        this(0, 1, sounds, textures);
    }

    public static final Type<S2C_PacketSyncAssets> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "sync_assets"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncAssets> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeVarInt(msg.batchIndex);
                        buf.writeVarInt(msg.totalBatches);

                        // Write sounds
                        buf.writeInt(msg.sounds.size());
                        for (Map.Entry<ResourceLocation, byte[]> entry : msg.sounds.entrySet()) {
                            buf.writeResourceLocation(entry.getKey());
                            buf.writeByteArray(entry.getValue());
                        }

                        // Write textures
                        buf.writeInt(msg.textures.size());
                        for (Map.Entry<ResourceLocation, byte[]> entry : msg.textures.entrySet()) {
                            buf.writeResourceLocation(entry.getKey());
                            buf.writeByteArray(entry.getValue());
                        }
                    },
                    (buf) -> {
                        int batchIndex = buf.readVarInt();
                        int totalBatches = buf.readVarInt();

                        // Read sounds
                        int soundCount = buf.readInt();
                        Map<ResourceLocation, byte[]> sounds = new HashMap<>(soundCount);
                        for (int i = 0; i < soundCount; i++) {
                            ResourceLocation id = buf.readResourceLocation();
                            byte[] bytes = buf.readByteArray();
                            sounds.put(id, bytes);
                        }

                        // Read textures
                        int textureCount = buf.readInt();
                        Map<ResourceLocation, byte[]> textures = new HashMap<>(textureCount);
                        for (int i = 0; i < textureCount; i++) {
                            ResourceLocation id = buf.readResourceLocation();
                            byte[] bytes = buf.readByteArray();
                            textures.put(id, bytes);
                        }

                        return new S2C_PacketSyncAssets(batchIndex, totalBatches, sounds, textures);
                    }
            );

    public static void handleData(final S2C_PacketSyncAssets message, final IPayloadContext context) {
        if (context.flow().isClientbound()) {
            context.enqueueWork(() -> ClientPayloadHandler.handle(message))
                    .exceptionally(e -> {
                        context.connection().disconnect(Component.literal(e.getMessage()));
                        return null;
                    });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

