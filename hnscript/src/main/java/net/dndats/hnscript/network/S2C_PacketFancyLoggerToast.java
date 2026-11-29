package net.dndats.hnscript.network;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Server-to-client payload that delivers structured exception and datapack diagnostic
 * notifications to operators for rendering in the animated top-left 9-slice toast overlay.
 */
public record S2C_PacketFancyLoggerToast(
        ToastKind kind,
        String signature,
        FancyLogger.IssueSeverity severity,
        String headerTitle,
        String wittyComment,
        String compactSummary,
        List<ToastEntry> entries
) implements CustomPacketPayload {

    /**
     * Category of toast notification.
     */
    public enum ToastKind {
        EXCEPTION,
        DATAPACK_REPORT
    }

    /**
     * A single inspectable line item displayed when the toast is expanded.
     *
     * @param severity       Severity level coloring the entry badge.
     * @param badge          Short category or field label (e.g. "CONTEXT", "LOCATION", "MOVE").
     * @param primaryText    Primary identifier or value (e.g. file ID, class/method, error message).
     * @param detailText     Optional explanation or secondary detail line.
     * @param suggestionText Optional actionable recommendation line.
     * @param copyPayload    Clipboard string copied when the operator clicks this entry in chat mode.
     */
    public record ToastEntry(
            FancyLogger.IssueSeverity severity,
            String badge,
            String primaryText,
            String detailText,
            String suggestionText,
            String copyPayload
    ) {
    }

    public static final Type<S2C_PacketFancyLoggerToast> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "fancy_logger_toast"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_PacketFancyLoggerToast> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeEnum(msg.kind() != null ? msg.kind() : ToastKind.EXCEPTION);
                        buf.writeUtf(msg.signature() != null ? msg.signature() : "");
                        buf.writeEnum(msg.severity() != null ? msg.severity() : FancyLogger.IssueSeverity.ERROR);
                        buf.writeUtf(msg.headerTitle() != null ? msg.headerTitle() : "");
                        buf.writeUtf(msg.wittyComment() != null ? msg.wittyComment() : "");
                        buf.writeUtf(msg.compactSummary() != null ? msg.compactSummary() : "");
                        List<ToastEntry> safeEntries = msg.entries() != null ? msg.entries() : List.of();
                        buf.writeVarInt(safeEntries.size());
                        for (ToastEntry entry : safeEntries) {
                            buf.writeEnum(entry.severity() != null ? entry.severity() : FancyLogger.IssueSeverity.ERROR);
                            buf.writeUtf(entry.badge() != null ? entry.badge() : "");
                            buf.writeUtf(entry.primaryText() != null ? entry.primaryText() : "");
                            buf.writeUtf(entry.detailText() != null ? entry.detailText() : "");
                            buf.writeUtf(entry.suggestionText() != null ? entry.suggestionText() : "");
                            buf.writeUtf(entry.copyPayload() != null ? entry.copyPayload() : "");
                        }
                    },
                    buf -> {
                        ToastKind kind = buf.readEnum(ToastKind.class);
                        String signature = buf.readUtf();
                        FancyLogger.IssueSeverity severity = buf.readEnum(FancyLogger.IssueSeverity.class);
                        String headerTitle = buf.readUtf();
                        String wittyComment = buf.readUtf();
                        String compactSummary = buf.readUtf();
                        int count = buf.readVarInt();
                        List<ToastEntry> entries = new ArrayList<>(Math.max(0, count));
                        for (int i = 0; i < count; i++) {
                            FancyLogger.IssueSeverity entrySeverity = buf.readEnum(FancyLogger.IssueSeverity.class);
                            String badge = buf.readUtf();
                            String primary = buf.readUtf();
                            String detail = buf.readUtf();
                            String suggestion = buf.readUtf();
                            String copyPayload = buf.readUtf();
                            entries.add(new ToastEntry(entrySeverity, badge, primary, detail, suggestion, copyPayload));
                        }
                        return new S2C_PacketFancyLoggerToast(
                                kind,
                                signature,
                                severity,
                                headerTitle,
                                wittyComment,
                                compactSummary,
                                List.copyOf(entries)
                        );
                    }
            );

    public static void handleData(final S2C_PacketFancyLoggerToast message, final IPayloadContext context) {
        if (context.flow().isClientbound() && message != null) {
            context.enqueueWork(() -> HnsClientToastBridge.applyOnClient(message));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Client-side consumer bridge populated on {@code Dist.CLIENT} so server classloading stays isolated.
     */
    public static final class HnsClientToastBridge {
        private static volatile Consumer<S2C_PacketFancyLoggerToast> handler;

        private HnsClientToastBridge() {
        }

        public static void register(Consumer<S2C_PacketFancyLoggerToast> clientHandler) {
            handler = clientHandler;
        }

        public static void applyOnClient(S2C_PacketFancyLoggerToast message) {
            var active = handler;
            if (active != null && message != null) {
                active.accept(message);
            }
        }
    }
}
