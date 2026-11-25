package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Server-to-client network packet synchronizing raw dynamic assets (sounds, textures, and Bedrock models/animations)
 * from datapacks to the client's in-memory {@code AssetCache} and {@code VirtualPackResources}.
 */
public record S2C_PacketSyncAssets(
        int batchIndex,
        int totalBatches,
        Map<ResourceLocation, byte[]> sounds,
        Map<ResourceLocation, byte[]> textures,
        Map<ResourceLocation, byte[]> models
) implements CustomPacketPayload {

    public S2C_PacketSyncAssets(Map<ResourceLocation, byte[]> sounds, Map<ResourceLocation, byte[]> textures) {
        this(0, 1, sounds, textures, Map.of());
    }

    public S2C_PacketSyncAssets(int batchIndex, int totalBatches, Map<ResourceLocation, byte[]> sounds, Map<ResourceLocation, byte[]> textures) {
        this(batchIndex, totalBatches, sounds, textures, Map.of());
    }

    public static final Type<S2C_PacketSyncAssets> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "sync_assets"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncAssets> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeVarInt(msg.batchIndex);
                        buf.writeVarInt(msg.totalBatches);

                        writeAssetMap(buf, msg.sounds);
                        writeAssetMap(buf, msg.textures);
                        writeAssetMap(buf, msg.models);
                    },
                    buf -> {
                        int batchIndex = buf.readVarInt();
                        int totalBatches = buf.readVarInt();

                        Map<ResourceLocation, byte[]> sounds = readAssetMap(buf);
                        Map<ResourceLocation, byte[]> textures = readAssetMap(buf);
                        Map<ResourceLocation, byte[]> models = readAssetMap(buf);

                        return new S2C_PacketSyncAssets(batchIndex, totalBatches, sounds, textures, models);
                    }
            );

    private static final List<Runnable> CLIENT_POST_SYNC_HOOKS = new CopyOnWriteArrayList<>();

    /**
     * Registers a client-side callback invoked after all asset batches are applied.
     */
    public static void registerClientPostSyncHook(Runnable hook) {
        if (hook != null) {
            CLIENT_POST_SYNC_HOOKS.add(hook);
        }
    }

    private static void writeAssetMap(RegistryFriendlyByteBuf buf, Map<ResourceLocation, byte[]> map) {
        Map<ResourceLocation, byte[]> safeMap = map != null ? map : Map.of();
        buf.writeInt(safeMap.size());
        for (Map.Entry<ResourceLocation, byte[]> entry : safeMap.entrySet()) {
            buf.writeResourceLocation(entry.getKey());
            buf.writeByteArray(entry.getValue());
        }
    }

    private static Map<ResourceLocation, byte[]> readAssetMap(RegistryFriendlyByteBuf buf) {
        int count = buf.readInt();
        Map<ResourceLocation, byte[]> map = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            ResourceLocation id = buf.readResourceLocation();
            byte[] bytes = buf.readByteArray();
            map.put(id, bytes);
        }
        return map;
    }

    public static void handleData(final S2C_PacketSyncAssets message, final IPayloadContext context) {
        if (context.flow().isClientbound() && message != null) {
            context.enqueueWork(() -> HnsClientAssetSyncBridge.applyOnClient(message, CLIENT_POST_SYNC_HOOKS))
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

    /**
     * Holder populated on {@code Dist.CLIENT} so dedicated servers never load client-only asset cache classes.
     */
    public static final class HnsClientAssetSyncBridge {
        private static volatile BiConsumer<S2C_PacketSyncAssets, List<Runnable>> handler;

        private HnsClientAssetSyncBridge() {
        }

        public static void register(BiConsumer<S2C_PacketSyncAssets, List<Runnable>> clientHandler) {
            handler = clientHandler;
        }

        static void applyOnClient(S2C_PacketSyncAssets packet, List<Runnable> hooks) {
            BiConsumer<S2C_PacketSyncAssets, List<Runnable>> active = handler;
            if (active != null) {
                active.accept(packet, hooks);
            }
        }
    }
}
