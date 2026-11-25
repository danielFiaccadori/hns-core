package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.data.PlayerScriptData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Server-to-client packet synchronizing {@link PlayerScriptData} variables ({@code local var} and
 * {@code persistent var}) automatically on login/respawn snapshots and post-event delta flushes.
 */
public record S2C_PacketSyncScriptVars(
        boolean fullSnapshot,
        List<VarEntry> entries
) implements CustomPacketPayload {

    private static final byte TYPE_NULL = 0;
    private static final byte TYPE_DOUBLE = 1;
    private static final byte TYPE_BOOLEAN = 2;
    private static final byte TYPE_STRING = 3;
    private static final byte TYPE_LONG = 4;

    /**
     * Typed variable update entry carried across the network.
     *
     * @param key        Scoped or unscoped variable key.
     * @param persistent {@code true} for {@code persistent var}, {@code false} for transient {@code local var}.
     * @param value      Updated value, or {@code null} to remove the variable on the client.
     */
    public record VarEntry(String key, boolean persistent, @Nullable Object value) {
    }

    public static final Type<S2C_PacketSyncScriptVars> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "sync_script_vars"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketSyncScriptVars> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeBoolean(msg.fullSnapshot());
                        List<VarEntry> safeEntries = msg.entries() != null ? msg.entries() : List.of();
                        buf.writeVarInt(safeEntries.size());
                        for (VarEntry entry : safeEntries) {
                            buf.writeUtf(entry.key() != null ? entry.key() : "");
                            buf.writeBoolean(entry.persistent());
                            writeTypedValue(buf, entry.value());
                        }
                    },
                    buf -> {
                        boolean fullSnapshot = buf.readBoolean();
                        int count = buf.readVarInt();
                        List<VarEntry> entries = new ArrayList<>(Math.max(0, count));
                        for (int i = 0; i < count; i++) {
                            String key = buf.readUtf();
                            boolean persistent = buf.readBoolean();
                            Object value = readTypedValue(buf);
                            if (!key.isEmpty()) {
                                entries.add(new VarEntry(key, persistent, value));
                            }
                        }
                        return new S2C_PacketSyncScriptVars(fullSnapshot, List.copyOf(entries));
                    }
            );

    /**
     * Builds a full-state snapshot packet from the player's current {@link PlayerScriptData}.
     */
    public static S2C_PacketSyncScriptVars snapshotFrom(@Nullable PlayerScriptData data) {
        if (data == null) {
            return new S2C_PacketSyncScriptVars(true, List.of());
        }
        Map<String, Object> persistent = data.getPersistentVariables();
        Map<String, Object> transientVars = data.getTransientVariables();
        List<VarEntry> entries = new ArrayList<>(persistent.size() + transientVars.size());
        for (Map.Entry<String, Object> e : persistent.entrySet()) {
            entries.add(new VarEntry(e.getKey(), true, e.getValue()));
        }
        for (Map.Entry<String, Object> e : transientVars.entrySet()) {
            entries.add(new VarEntry(e.getKey(), false, e.getValue()));
        }
        return new S2C_PacketSyncScriptVars(true, List.copyOf(entries));
    }

    /**
     * Builds an incremental delta packet containing only variables changed during an event execution.
     */
    public static S2C_PacketSyncScriptVars delta(@Nullable Collection<VarEntry> changes) {
        if (changes == null || changes.isEmpty()) {
            return new S2C_PacketSyncScriptVars(false, List.of());
        }
        return new S2C_PacketSyncScriptVars(false, List.copyOf(changes));
    }

    private static void writeTypedValue(RegistryFriendlyByteBuf buf, @Nullable Object value) {
        if (value == null) {
            buf.writeByte(TYPE_NULL);
        } else if (value instanceof Boolean b) {
            buf.writeByte(TYPE_BOOLEAN);
            buf.writeBoolean(b);
        } else if (value instanceof Long || value instanceof Integer) {
            buf.writeByte(TYPE_LONG);
            buf.writeLong(((Number) value).longValue());
        } else if (value instanceof Number n) {
            buf.writeByte(TYPE_DOUBLE);
            buf.writeDouble(n.doubleValue());
        } else {
            buf.writeByte(TYPE_STRING);
            buf.writeUtf(String.valueOf(value));
        }
    }

    @Nullable
    private static Object readTypedValue(RegistryFriendlyByteBuf buf) {
        byte tag = buf.readByte();
        return switch (tag) {
            case TYPE_NULL -> null;
            case TYPE_DOUBLE -> buf.readDouble();
            case TYPE_BOOLEAN -> buf.readBoolean();
            case TYPE_STRING -> buf.readUtf();
            case TYPE_LONG -> buf.readLong();
            default -> null;
        };
    }

    public static void handleData(final S2C_PacketSyncScriptVars message, final IPayloadContext context) {
        if (context.flow().isClientbound() && message != null) {
            context.enqueueWork(() -> HnsClientVarSyncBridge.applyOnClient(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Holder populated on {@code Dist.CLIENT} so server-side classloading never touches client classes.
     */
    public static final class HnsClientVarSyncBridge {
        private static volatile Consumer<S2C_PacketSyncScriptVars> handler;

        private HnsClientVarSyncBridge() {
        }

        public static void register(Consumer<S2C_PacketSyncScriptVars> clientHandler) {
            handler = clientHandler;
        }

        static void applyOnClient(S2C_PacketSyncScriptVars message) {
            var active = handler;
            if (active != null) {
                active.accept(message);
            }
        }
    }
}
