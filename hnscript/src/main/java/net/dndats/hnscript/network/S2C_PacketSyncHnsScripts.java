package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-to-client packet carrying GZIP-compressed raw datapack {@code .hns} and legacy {@code .json}
 * script sources so remote multiplayer clients recompile all registered script domains automatically.
 */
public record S2C_PacketSyncHnsScripts(byte[] compressedBundle) implements CustomPacketPayload {

    public static final Type<S2C_PacketSyncHnsScripts> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "sync_hns_scripts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncHnsScripts> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeByteArray(packet.compressedBundle() != null ? packet.compressedBundle() : new byte[0]),
                    buf -> new S2C_PacketSyncHnsScripts(buf.readByteArray())
            );

    private static final List<Runnable> CLIENT_POST_SYNC_HOOKS = new CopyOnWriteArrayList<>();

    /**
     * Registers a client-side callback invoked after a synced script bundle is applied.
     */
    public static void registerClientPostSyncHook(Runnable hook) {
        if (hook != null) {
            CLIENT_POST_SYNC_HOOKS.add(hook);
        }
    }

    public static void handleData(final S2C_PacketSyncHnsScripts message, final IPayloadContext context) {
        if (!context.flow().isClientbound() || message == null) {
            return;
        }
        context.enqueueWork(() -> HnsClientSyncBridge.applyOnRemoteClient(message.compressedBundle(), CLIENT_POST_SYNC_HOOKS));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Holder populated on {@code Dist.CLIENT} so server-side classloading never touches client classes.
     */
    public static final class HnsClientSyncBridge {
        private static volatile java.util.function.BiConsumer<byte[], List<Runnable>> handler;

        private HnsClientSyncBridge() {
        }

        public static void register(java.util.function.BiConsumer<byte[], List<Runnable>> clientHandler) {
            handler = clientHandler;
        }

        static void applyOnRemoteClient(byte[] compressedBundle, List<Runnable> hooks) {
            var active = handler;
            if (active != null) {
                active.accept(compressedBundle, hooks);
            } else {
                ScriptSyncHelper.SyncBundle bundle = ScriptSyncHelper.decompressBundle(compressedBundle);
                ScriptSyncHelper.applySyncedBundle(bundle);
            }
        }
    }
}
