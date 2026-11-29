package net.dndats.hnscript.client.logger;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hnscript.network.S2C_PacketFancyLoggerToast;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side manager that orchestrates the lifecycle, animations, dynamic 9-slice expansion,
 * and interactive clipboard actions of FancyLogger top-left diagnostic toasts.
 */
@OnlyIn(Dist.CLIENT)
public final class FancyToastManager {

    private static final int MAX_VISIBLE_TOASTS = 3;
    private static final int MARGIN_X = 8;
    private static final int MARGIN_Y = 8;
    private static final int TOAST_GAP = 5;

    private static final int MIN_COMPACT_WIDTH = 152;
    private static final int MAX_COMPACT_WIDTH = 205;
    private static final int MIN_EXPANDED_WIDTH = 215;
    private static final int MAX_EXPANDED_WIDTH = 275;

    private static final int COMPACT_HEIGHT = 40;
    private static final float KEYCAP_HINT_HEIGHT = 7.0f;
    private static final int MAX_EXPANDED_SCROLL_VIEW_HEIGHT = 135;

    private static final float ENTER_DURATION_SEC = 0.38f;
    private static final float EXIT_DURATION_SEC = 0.26f;
    private static final float EXCEPTION_LIFETIME_SEC = 7.5f;
    private static final float DATAPACK_LIFETIME_SEC = 9.5f;

    private static final List<ActiveToast> ACTIVE_TOASTS = new ArrayList<>();
    private static final Deque<S2C_PacketFancyLoggerToast> QUEUED_TOASTS = new ArrayDeque<>();
    private static long lastFrameTimeMs = 0L;

    private FancyToastManager() {
    }

    /**
     * Enqueues or deduplicates an incoming diagnostic toast packet on the client thread.
     */
    public static void enqueueToast(S2C_PacketFancyLoggerToast packet) {
        if (packet == null) {
            return;
        }
        String sig = packet.signature() != null ? packet.signature() : "";
        if (!sig.isEmpty()) {
            for (ActiveToast active : ACTIVE_TOASTS) {
                if (!active.dismissing && sig.equals(active.signature)) {
                    active.onDuplicateReceived(packet);
                    return;
                }
            }
        }

        if (ACTIVE_TOASTS.size() < MAX_VISIBLE_TOASTS) {
            ACTIVE_TOASTS.add(new ActiveToast(packet));
        } else {
            QUEUED_TOASTS.addLast(packet);
        }
    }

    /**
     * Renders and advances all active toasts.
     */
    public static void render(GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        long now = Util.getMillis();
        float dt = (lastFrameTimeMs == 0L) ? 0.016f : Mth.clamp((now - lastFrameTimeMs) / 1000.0f, 0.001f, 0.1f);
        lastFrameTimeMs = now;

        while (ACTIVE_TOASTS.size() < MAX_VISIBLE_TOASTS && !QUEUED_TOASTS.isEmpty()) {
            S2C_PacketFancyLoggerToast next = QUEUED_TOASTS.pollFirst();
            if (next != null) {
                ACTIVE_TOASTS.add(new ActiveToast(next));
            }
        }

        if (ACTIVE_TOASTS.isEmpty()) {
            return;
        }

        FancyToastBlurHelper.captureBackdrop(guiGraphics);

        boolean chatOpen = mc.screen instanceof ChatScreen;
        Font font = mc.font;

        int targetY = MARGIN_Y;
        Iterator<ActiveToast> iterator = ACTIVE_TOASTS.iterator();
        while (iterator.hasNext()) {
            ActiveToast toast = iterator.next();
            toast.update(font, dt, chatOpen, targetY, mouseX, mouseY);
            if (toast.isFinished()) {
                iterator.remove();
                continue;
            }
            toast.render(guiGraphics, font, mouseX, mouseY);
            targetY += Math.round(toast.currentHeight) + TOAST_GAP;
        }
    }

    /**
     * Handles mouse clicks when the chat screen is open, allowing operators to copy locations/issues or dismiss toasts.
     */
    public static boolean onMouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || ACTIVE_TOASTS.isEmpty()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ChatScreen)) {
            return false;
        }

        for (ActiveToast toast : ACTIVE_TOASTS) {
            if (toast.handleMouseClick(mc, mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Handles mouse wheel scrolling inside expanded toasts when many datapack issues are present.
     */
    public static boolean onMouseScrolled(double mouseX, double mouseY, double scrollDeltaY) {
        if (ACTIVE_TOASTS.isEmpty() || scrollDeltaY == 0.0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ChatScreen)) {
            return false;
        }

        for (ActiveToast toast : ACTIVE_TOASTS) {
            if (toast.handleMouseScroll(mouseX, mouseY, scrollDeltaY)) {
                return true;
            }
        }
        return false;
    }

    private static final class RenderedEntryRow {
        private final S2C_PacketFancyLoggerToast.ToastEntry entry;
        private List<FormattedCharSequence> primaryLines = List.of();
        private List<FormattedCharSequence> detailLines = List.of();
        private List<FormattedCharSequence> suggestionLines = List.of();
        private int rowHeight;
        private float hoverProgress = 0.0f;
        private float copiedFeedbackTimer = 0.0f;
        private int lastRenderedTopY;
        private int lastRenderedBottomY;

        private RenderedEntryRow(S2C_PacketFancyLoggerToast.ToastEntry entry) {
            this.entry = entry;
        }
    }

    private static final class ActiveToast {
        private final S2C_PacketFancyLoggerToast.ToastKind kind;
        private final String signature;
        private FancyLogger.IssueSeverity severity;
        private String headerTitle;
        private String wittyComment;
        private String compactSummary;
        private final List<RenderedEntryRow> rows = new ArrayList<>();

        private int occurrenceCount = 1;
        private final float totalDurationSec;
        private float remainingSec;

        private float enterProgress = 0.0f;
        private float exitProgress = 0.0f;
        private boolean dismissing = false;

        private float expandProgress = 0.0f;
        private float pulseTimer = 0.0f;
        private float liveTimeSec = 0.0f;

        private int compactWidth = MIN_COMPACT_WIDTH;
        private int expandedWidth = MIN_EXPANDED_WIDTH;
        private int expandedHeight = COMPACT_HEIGHT;
        private int totalEntriesContentHeight = 0;
        private int entriesViewportHeight = 0;

        private float currentWidth;
        private float currentHeight;
        private float currentY = -1.0f;

        private float targetScrollY = 0.0f;
        private float currentScrollY = 0.0f;
        private float closeBtnHoverProgress = 0.0f;
        private boolean layoutDirty = true;

        private ActiveToast(S2C_PacketFancyLoggerToast packet) {
            this.kind = packet.kind() != null ? packet.kind() : S2C_PacketFancyLoggerToast.ToastKind.EXCEPTION;
            this.signature = packet.signature() != null ? packet.signature() : "";
            this.severity = packet.severity() != null ? packet.severity() : FancyLogger.IssueSeverity.ERROR;
            this.headerTitle = packet.headerTitle() != null ? packet.headerTitle() : "HNSCRIPT";
            this.wittyComment = packet.wittyComment() != null ? packet.wittyComment() : "";
            this.compactSummary = packet.compactSummary() != null ? packet.compactSummary() : "";
            if (packet.entries() != null) {
                for (S2C_PacketFancyLoggerToast.ToastEntry entry : packet.entries()) {
                    this.rows.add(new RenderedEntryRow(entry));
                }
            }
            this.totalDurationSec = (this.kind == S2C_PacketFancyLoggerToast.ToastKind.DATAPACK_REPORT)
                    ? DATAPACK_LIFETIME_SEC
                    : EXCEPTION_LIFETIME_SEC;
            this.remainingSec = this.totalDurationSec;
            this.currentWidth = MIN_COMPACT_WIDTH;
            this.currentHeight = COMPACT_HEIGHT;
        }

        private void onDuplicateReceived(S2C_PacketFancyLoggerToast packet) {
            this.occurrenceCount++;
            this.remainingSec = this.totalDurationSec;
            this.pulseTimer = 1.0f;
            if (packet.wittyComment() != null && !packet.wittyComment().isBlank()) {
                this.wittyComment = packet.wittyComment();
            }
            if (packet.compactSummary() != null && !packet.compactSummary().isBlank()) {
                this.compactSummary = packet.compactSummary();
            }
            if (packet.severity() != null) {
                this.severity = packet.severity();
            }
            if (packet.entries() != null && !packet.entries().isEmpty()) {
                this.rows.clear();
                for (S2C_PacketFancyLoggerToast.ToastEntry entry : packet.entries()) {
                    this.rows.add(new RenderedEntryRow(entry));
                }
            }
            this.layoutDirty = true;
        }

        private String resolveChatKeyLabel() {
            Minecraft mc = Minecraft.getInstance();
            return FancyToastRenderHelper.formatKeyLabel(mc.options.keyChat, "T");
        }

        private void recomputeLayoutMetrics(Font font) {
            Component headerComp = FancyToastRenderHelper.styled("! " + this.headerTitle, FancyToastRenderHelper.FONT_HEADER);
            Component summaryComp = FancyToastRenderHelper.styled(this.compactSummary, FancyToastRenderHelper.FONT_MONO);
            String chatKeyLabel = resolveChatKeyLabel();
            Component hintPrefix = FancyToastRenderHelper.styled("Press", FancyToastRenderHelper.FONT_SANS);
            Component hintSuffix = FancyToastRenderHelper.styled("to expand", FancyToastRenderHelper.FONT_SANS);

            int headerW = FancyToastRenderHelper.measureScaledWidth(font, headerComp, FancyToastRenderHelper.SCALE_HEADER) + 28;
            int summaryW = FancyToastRenderHelper.measureScaledWidth(font, summaryComp, FancyToastRenderHelper.SCALE_BODY) + 18;
            int hintW = FancyToastRenderHelper.measureScaledWidth(font, hintPrefix, FancyToastRenderHelper.SCALE_HINT)
                    + Math.round(FancyToastRenderHelper.measureKeycapWidth(font, chatKeyLabel, KEYCAP_HINT_HEIGHT))
                    + FancyToastRenderHelper.measureScaledWidth(font, hintSuffix, FancyToastRenderHelper.SCALE_HINT)
                    + 24;

            this.compactWidth = Mth.clamp(Math.max(headerW, Math.max(summaryW, hintW)), MIN_COMPACT_WIDTH, MAX_COMPACT_WIDTH);

            int desiredExpandedW = Math.max(this.compactWidth + 45, MIN_EXPANDED_WIDTH);
            if (!this.wittyComment.isBlank()) {
                Component commentComp = FancyToastRenderHelper.styled("// \"" + this.wittyComment + "\"", FancyToastRenderHelper.FONT_SANS);
                int commentW = FancyToastRenderHelper.measureScaledWidth(font, commentComp, FancyToastRenderHelper.SCALE_HINT) + 20;
                desiredExpandedW = Math.max(desiredExpandedW, commentW);
            }
            for (RenderedEntryRow row : this.rows) {
                String headText = "[" + row.entry.badge() + "] " + row.entry.primaryText();
                Component rowHead = FancyToastRenderHelper.styled(headText, FancyToastRenderHelper.FONT_MONO);
                int rowW = FancyToastRenderHelper.measureScaledWidth(font, rowHead, FancyToastRenderHelper.SCALE_BODY) + 26;
                desiredExpandedW = Math.max(desiredExpandedW, rowW);
            }
            this.expandedWidth = Mth.clamp(desiredExpandedW, MIN_EXPANDED_WIDTH, MAX_EXPANDED_WIDTH);

            int innerTextWidth = this.expandedWidth - 36;
            int entriesHeightSum = 0;

            for (RenderedEntryRow row : this.rows) {
                String headText = "[" + row.entry.badge() + "] " + row.entry.primaryText();
                Component primaryComp = FancyToastRenderHelper.styled(headText, FancyToastRenderHelper.FONT_MONO);
                row.primaryLines = FancyToastRenderHelper.splitScaled(font, primaryComp, innerTextWidth, FancyToastRenderHelper.SCALE_BODY);

                if (row.entry.detailText() != null && !row.entry.detailText().isBlank()) {
                    Component detailComp = FancyToastRenderHelper.styled("→ " + row.entry.detailText(), FancyToastRenderHelper.FONT_SANS);
                    row.detailLines = FancyToastRenderHelper.splitScaled(font, detailComp, innerTextWidth - 6, FancyToastRenderHelper.SCALE_HINT);
                } else {
                    row.detailLines = List.of();
                }

                if (row.entry.suggestionText() != null && !row.entry.suggestionText().isBlank()) {
                    Component sugComp = FancyToastRenderHelper.styled("* " + row.entry.suggestionText(), FancyToastRenderHelper.FONT_SANS);
                    row.suggestionLines = FancyToastRenderHelper.splitScaled(font, sugComp, innerTextWidth - 6, FancyToastRenderHelper.SCALE_HINT);
                } else {
                    row.suggestionLines = List.of();
                }

                int lineCount = row.primaryLines.size() + row.detailLines.size() + row.suggestionLines.size();
                row.rowHeight = Math.max(17, lineCount * 8 + 7);
                entriesHeightSum += row.rowHeight + 3;
            }

            this.totalEntriesContentHeight = Math.max(0, entriesHeightSum);
            this.entriesViewportHeight = Math.min(this.totalEntriesContentHeight, MAX_EXPANDED_SCROLL_VIEW_HEIGHT);

            int commentBlockH = this.wittyComment.isBlank() ? 0 : 11;
            this.expandedHeight = 25 + commentBlockH + this.entriesViewportHeight + 7;
            this.layoutDirty = false;
        }

        private void update(Font font, float dt, boolean chatOpen, int targetStackY, double mouseX, double mouseY) {
            if (this.layoutDirty) {
                recomputeLayoutMetrics(font);
                if (this.currentY < 0.0f) {
                    this.currentY = targetStackY;
                    this.currentWidth = this.compactWidth;
                    this.currentHeight = COMPACT_HEIGHT;
                }
            }

            this.liveTimeSec += dt;

            if (this.enterProgress < 1.0f) {
                this.enterProgress = Math.min(1.0f, this.enterProgress + dt / ENTER_DURATION_SEC);
            }

            if (this.pulseTimer > 0.0f) {
                this.pulseTimer = Math.max(0.0f, this.pulseTimer - dt * 2.6f);
            }

            float targetExpand = (chatOpen && !this.dismissing) ? 1.0f : 0.0f;
            this.expandProgress = FancyToastRenderHelper.smoothDamp(this.expandProgress, targetExpand, 14.0f, dt);

            float targetW = Mth.lerp(targetExpand, this.compactWidth, this.expandedWidth);
            float targetH = Mth.lerp(targetExpand, COMPACT_HEIGHT, this.expandedHeight);

            this.currentWidth = FancyToastRenderHelper.smoothDamp(this.currentWidth, targetW, 15.0f, dt);
            this.currentHeight = FancyToastRenderHelper.smoothDamp(this.currentHeight, targetH, 15.0f, dt);
            this.currentY = FancyToastRenderHelper.smoothDamp(this.currentY, targetStackY, 16.0f, dt);

            int maxScroll = Math.max(0, this.totalEntriesContentHeight - this.entriesViewportHeight);
            this.targetScrollY = Mth.clamp(this.targetScrollY, 0.0f, maxScroll);
            this.currentScrollY = FancyToastRenderHelper.smoothDamp(this.currentScrollY, this.targetScrollY, 18.0f, dt);

            if (!chatOpen && !this.dismissing) {
                this.remainingSec -= dt;
                if (this.remainingSec <= 0.0f) {
                    this.remainingSec = 0.0f;
                    this.dismissing = true;
                }
            }

            if (this.dismissing) {
                this.exitProgress = Math.min(1.0f, this.exitProgress + dt / EXIT_DURATION_SEC);
            }

            // Update hover states when expanded
            int drawX = computeDrawX();
            int drawY = Math.round(this.currentY);
            int drawW = Math.round(this.currentWidth);

            boolean closeHovered = chatOpen && isCloseButtonHovered(mouseX, mouseY, drawX, drawY, drawW);
            this.closeBtnHoverProgress = FancyToastRenderHelper.smoothDamp(
                    this.closeBtnHoverProgress, closeHovered ? 1.0f : 0.0f, 18.0f, dt);

            for (RenderedEntryRow row : this.rows) {
                if (row.copiedFeedbackTimer > 0.0f) {
                    row.copiedFeedbackTimer = Math.max(0.0f, row.copiedFeedbackTimer - dt);
                }
                boolean rowHovered = chatOpen && this.expandProgress > 0.6f
                        && mouseX >= drawX + 6 && mouseX <= drawX + drawW - 6
                        && mouseY >= row.lastRenderedTopY && mouseY < row.lastRenderedBottomY;
                row.hoverProgress = FancyToastRenderHelper.smoothDamp(
                        row.hoverProgress, rowHovered ? 1.0f : 0.0f, 18.0f, dt);
            }
        }

        private boolean isFinished() {
            return this.dismissing && this.exitProgress >= 1.0f;
        }

        private int computeDrawX() {
            int w = Math.round(this.currentWidth);
            int hiddenX = -w - 14;
            float slideIn = FancyToastRenderHelper.easeOutBack(this.enterProgress);
            float x = Mth.lerp(slideIn, hiddenX, MARGIN_X);
            if (this.dismissing) {
                float slideOut = FancyToastRenderHelper.easeInCubic(this.exitProgress);
                x = Mth.lerp(slideOut, MARGIN_X, hiddenX);
            }
            return Math.round(x);
        }

        private float computeAlpha() {
            float inAlpha = FancyToastRenderHelper.easeOutCubic(this.enterProgress);
            float outAlpha = 1.0f - FancyToastRenderHelper.easeInCubic(this.exitProgress);
            return Mth.clamp(inAlpha * outAlpha, 0.0f, 1.0f);
        }

        private void render(GuiGraphics guiGraphics, Font font, double mouseX, double mouseY) {
            float alpha = computeAlpha();
            if (alpha <= 0.02f) {
                return;
            }

            int x = computeDrawX();
            int y = Math.round(this.currentY);
            int w = Math.round(this.currentWidth);
            int h = Math.round(this.currentHeight);

            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            // Render strictly above vanilla ChatComponent (which translates its text to Z = 50)
            pose.translate(0.0f, 0.0f, 450.0f);

            // Subtle scale pulse when a duplicate error arrives
            if (this.pulseTimer > 0.001f) {
                float pulseScale = 1.0f + 0.035f * Mth.sin(this.pulseTimer * (float) Math.PI);
                float cx = x + w * 0.5f;
                float cy = y + h * 0.5f;
                pose.translate(cx, cy, 0.0f);
                pose.scale(pulseScale, pulseScale, 1.0f);
                pose.translate(-cx, -cy, 0.0f);
            }

            // 1. Frosted glass backdrop blur behind the 9-slice card
            FancyToastBlurHelper.drawBlurredBackdrop(
                    guiGraphics,
                    x + 1,
                    y + 1,
                    Math.max(0, w - 2),
                    Math.max(0, h - 2),
                    10.5f,
                    alpha
            );

            // 2. 9-slice background box (15x14 with 4px corners, balanced opacity for readable frosted glass)
            FancyToastRenderHelper.drawNineSlice(
                    guiGraphics,
                    FancyToastRenderHelper.LOGGER_BG_TEXTURE,
                    x, y, w, h,
                    FancyToastRenderHelper.TEX_WIDTH,
                    FancyToastRenderHelper.TEX_HEIGHT,
                    FancyToastRenderHelper.CORNER_SIZE,
                    FancyToastRenderHelper.CORNER_SIZE,
                    FancyToastRenderHelper.CORNER_SIZE,
                    FancyToastRenderHelper.CORNER_SIZE,
                    alpha * 0.80f
            );

            int accentColor = FancyToastRenderHelper.severityAccentColor(this.severity);

            // Pulse border flash overlay
            if (this.pulseTimer > 0.01f) {
                int flashAlphaColor = FancyToastRenderHelper.withAlpha(accentColor, alpha * this.pulseTimer * 0.25f);
                guiGraphics.fill(x + 4, y + 4, x + w - 4, y + h - 4, flashAlphaColor);
            }

            // 2. Bottom lifetime progress bar neatly inset above bottom border
            float lifeRatio = Mth.clamp(this.remainingSec / Math.max(0.1f, this.totalDurationSec), 0.0f, 1.0f);
            int barFullW = Math.max(0, w - 12);
            int barCurW = Math.round(barFullW * lifeRatio);
            int barTrackColor = FancyToastRenderHelper.withAlpha(0xFF1A1B24, alpha * 0.8f);
            int barFillColor = FancyToastRenderHelper.withAlpha(accentColor, alpha * 0.85f);
            guiGraphics.fill(x + 6, y + h - 5, x + 6 + barFullW, y + h - 4, barTrackColor);
            if (barCurW > 0) {
                guiGraphics.fill(x + 6, y + h - 5, x + 6 + barCurW, y + h - 4, barFillColor);
            }

            // Clip inner content to the current animated 9-slice rectangle
            guiGraphics.enableScissor(x + 4, y + 4, x + w - 4, y + h - 4);

            // 3. Header row
            Component headerComp = FancyToastRenderHelper.styled("! " + this.headerTitle, FancyToastRenderHelper.FONT_HEADER);
            FancyToastRenderHelper.drawScaledComponent(
                    guiGraphics, font, headerComp,
                    x + 8.0f, y + 7.0f,
                    FancyToastRenderHelper.SCALE_HEADER,
                    FancyToastRenderHelper.withAlpha(accentColor, alpha),
                    true
            );

            // Occurrence counter badge [x2], [x3]...
            if (this.occurrenceCount > 1) {
                String badgeStr = "x" + this.occurrenceCount;
                Component countComp = FancyToastRenderHelper.styled(badgeStr, FancyToastRenderHelper.FONT_SANS_BOLD);
                int badgeW = FancyToastRenderHelper.measureScaledWidth(font, countComp, FancyToastRenderHelper.SCALE_SUBTITLE) + 6;
                int rightOffset = (this.expandProgress > 0.1f) ? 18 : 7;
                int bx = x + w - rightOffset - badgeW;
                int by = y + 6;
                guiGraphics.fill(bx, by, bx + badgeW, by + 8, FancyToastRenderHelper.withAlpha(accentColor, alpha * 0.25f));
                FancyToastRenderHelper.drawScaledComponent(
                        guiGraphics, font, countComp,
                        bx + 3.0f, by + 1.5f,
                        FancyToastRenderHelper.SCALE_SUBTITLE,
                        FancyToastRenderHelper.withAlpha(0xFFFFFFFF, alpha),
                        false
                );
            }

            // Close button (close_log.png 17x17, visual button 11x11 scaled cleanly to match header)
            if (this.expandProgress > 0.05f) {
                float closeAlpha = alpha * FancyToastRenderHelper.easeOutCubic(this.expandProgress);
                float closeCx = x + w - 10.5f;
                float closeCy = y + 10.0f;
                float closeScale = 0.60f + 0.09f * this.closeBtnHoverProgress;
                float closeTint = 0.85f + 0.15f * this.closeBtnHoverProgress;
                FancyToastRenderHelper.drawTintedIconCentered(
                        guiGraphics,
                        FancyToastRenderHelper.CLOSE_LOG_TEXTURE,
                        closeCx,
                        closeCy,
                        FancyToastRenderHelper.ICON_TEX_SIZE,
                        FancyToastRenderHelper.ICON_TEX_SIZE,
                        closeScale,
                        closeTint, closeTint, closeTint,
                        closeAlpha
                );
            }

            // 5. Compact summary line (always visible below header)
            Component summaryComp = FancyToastRenderHelper.styled(this.compactSummary, FancyToastRenderHelper.FONT_MONO);
            FancyToastRenderHelper.drawScaledComponent(
                    guiGraphics, font, summaryComp,
                    x + 8.0f, y + 15.0f,
                    FancyToastRenderHelper.SCALE_BODY,
                    FancyToastRenderHelper.withAlpha(0xFFE4E6F0, alpha),
                    false
            );

            // 6. Compact bottom hint: "Press [ChatKey] to expand" (fades out cleanly as toast expands)
            if (this.expandProgress < 0.95f) {
                float compactHintAlpha = alpha * (1.0f - this.expandProgress);
                float pulseGlow = 0.78f + 0.22f * Mth.sin(this.liveTimeSec * 3.0f);
                float hintAlpha = compactHintAlpha * pulseGlow;

                String chatKeyLabel = resolveChatKeyLabel();
                Component hintPrefix = FancyToastRenderHelper.styled("Press", FancyToastRenderHelper.FONT_SANS);
                Component hintSuffix = FancyToastRenderHelper.styled("to expand", FancyToastRenderHelper.FONT_SANS);

                float hintTextY = y + 25.0f;
                int hintTextColor = FancyToastRenderHelper.withAlpha(0xFFA8B0CC, hintAlpha);

                float cursorX = x + 8.0f;
                FancyToastRenderHelper.drawScaledComponent(
                        guiGraphics, font, hintPrefix,
                        cursorX, hintTextY,
                        FancyToastRenderHelper.SCALE_HINT,
                        hintTextColor,
                        false
                );
                cursorX += FancyToastRenderHelper.measureScaledWidth(font, hintPrefix, FancyToastRenderHelper.SCALE_HINT) + 2.5f;

                float keycapW = FancyToastRenderHelper.drawKeycapBadge(
                        guiGraphics, font,
                        cursorX, hintTextY + 3.5f,
                        KEYCAP_HINT_HEIGHT,
                        chatKeyLabel,
                        hintAlpha
                );
                cursorX += keycapW + 2.5f;

                FancyToastRenderHelper.drawScaledComponent(
                        guiGraphics, font, hintSuffix,
                        cursorX, hintTextY,
                        FancyToastRenderHelper.SCALE_HINT,
                        hintTextColor,
                        false
                );
            }

            // 7. Expanded inspection section (fades and slides in smoothly as expandProgress -> 1)
            if (this.expandProgress > 0.04f) {
                float expAlpha = alpha * FancyToastRenderHelper.easeOutCubic(this.expandProgress);
                float contentY = y + 24.0f;

                if (!this.wittyComment.isBlank()) {
                    Component commentComp = FancyToastRenderHelper.styled("// \"" + this.wittyComment + "\"", FancyToastRenderHelper.FONT_SANS);
                    FancyToastRenderHelper.drawScaledComponent(
                            guiGraphics, font, commentComp,
                            x + 8.0f, contentY,
                            FancyToastRenderHelper.SCALE_HINT,
                            FancyToastRenderHelper.withAlpha(0xFF888EA8, expAlpha),
                            false
                    );
                    contentY += 9.0f;
                }

                // Divider line
                guiGraphics.fill(x + 8, Math.round(contentY), x + w - 8, Math.round(contentY) + 1,
                        FancyToastRenderHelper.withAlpha(0xFF2E3144, expAlpha * 0.85f));
                contentY += 3.0f;

                int listTopY = Math.round(contentY);
                int listBottomY = Math.min(y + h - 7, listTopY + this.entriesViewportHeight);

                if (listBottomY > listTopY) {
                    guiGraphics.enableScissor(x + 6, listTopY, x + w - 6, listBottomY);

                    float rowY = listTopY - this.currentScrollY;
                    int index = 0;
                    for (RenderedEntryRow row : this.rows) {
                        float stagger = Mth.clamp((this.expandProgress - index * 0.06f) / 0.75f, 0.0f, 1.0f);
                        float rowAlpha = alpha * FancyToastRenderHelper.easeOutCubic(stagger);
                        int rowTop = Math.round(rowY);
                        int rowBottom = rowTop + row.rowHeight;
                        row.lastRenderedTopY = Math.max(listTopY, rowTop);
                        row.lastRenderedBottomY = Math.min(listBottomY, rowBottom);

                        if (rowBottom >= listTopY && rowTop <= listBottomY && rowAlpha > 0.02f) {
                            renderEntryRow(guiGraphics, font, row, x + 7, rowTop, w - 14, rowAlpha);
                        }
                        rowY += row.rowHeight + 3.0f;
                        index++;
                    }

                    // Scrollbar indicator if content overflows viewport
                    if (this.totalEntriesContentHeight > this.entriesViewportHeight && this.entriesViewportHeight > 10) {
                        int trackH = listBottomY - listTopY;
                        int thumbH = Math.max(10, Math.round(trackH * (this.entriesViewportHeight / (float) this.totalEntriesContentHeight)));
                        int maxScroll = this.totalEntriesContentHeight - this.entriesViewportHeight;
                        float scrollRatio = Mth.clamp(this.currentScrollY / Math.max(1.0f, maxScroll), 0.0f, 1.0f);
                        int thumbY = listTopY + Math.round((trackH - thumbH) * scrollRatio);
                        guiGraphics.fill(x + w - 7, listTopY, x + w - 6, listBottomY,
                                FancyToastRenderHelper.withAlpha(0xFF1E202B, expAlpha * 0.7f));
                        guiGraphics.fill(x + w - 7, thumbY, x + w - 6, thumbY + thumbH,
                                FancyToastRenderHelper.withAlpha(accentColor, expAlpha * 0.85f));
                    }

                    guiGraphics.disableScissor();
                }
            }

            guiGraphics.disableScissor();
            guiGraphics.flush();
            pose.popPose();
        }

        private void renderEntryRow(
                GuiGraphics guiGraphics,
                Font font,
                RenderedEntryRow row,
                int rowX,
                int rowY,
                int rowW,
                float rowAlpha
        ) {
            int rowAccent = FancyToastRenderHelper.severityAccentColor(row.entry.severity());

            // 9-slice message background (13x13 with 2px rounded corners)
            float bgTint = 1.0f + 0.18f * row.hoverProgress;
            FancyToastRenderHelper.drawNineSlice(
                    guiGraphics,
                    FancyToastRenderHelper.LOGGER_MSG_BG_TEXTURE,
                    rowX,
                    rowY,
                    rowW,
                    row.rowHeight,
                    FancyToastRenderHelper.MSG_TEX_WIDTH,
                    FancyToastRenderHelper.MSG_TEX_HEIGHT,
                    FancyToastRenderHelper.MSG_CORNER_SIZE,
                    FancyToastRenderHelper.MSG_CORNER_SIZE,
                    FancyToastRenderHelper.MSG_CORNER_SIZE,
                    FancyToastRenderHelper.MSG_CORNER_SIZE,
                    bgTint, bgTint, bgTint,
                    rowAlpha * (0.94f + 0.06f * row.hoverProgress)
            );

            // Subtle severity indicator inset inside the rounded card
            guiGraphics.fill(rowX + 3, rowY + 3, rowX + 4, rowY + row.rowHeight - 3,
                    FancyToastRenderHelper.withAlpha(rowAccent, rowAlpha * (0.75f + 0.25f * row.hoverProgress)));

            float textShiftX = rowX + 7.0f + row.hoverProgress * 1.5f;
            float lineY = rowY + 3.5f;

            for (FormattedCharSequence seq : row.primaryLines) {
                FancyToastRenderHelper.drawScaledSequence(
                        guiGraphics, font, seq,
                        textShiftX, lineY,
                        FancyToastRenderHelper.SCALE_BODY,
                        FancyToastRenderHelper.withAlpha(0xFFF2F4FA, rowAlpha),
                        false
                );
                lineY += 8.0f;
            }

            for (FormattedCharSequence seq : row.detailLines) {
                FancyToastRenderHelper.drawScaledSequence(
                        guiGraphics, font, seq,
                        textShiftX + 3.0f, lineY,
                        FancyToastRenderHelper.SCALE_HINT,
                        FancyToastRenderHelper.withAlpha(0xFFB4B9CE, rowAlpha),
                        false
                );
                lineY += 7.5f;
            }

            for (FormattedCharSequence seq : row.suggestionLines) {
                FancyToastRenderHelper.drawScaledSequence(
                        guiGraphics, font, seq,
                        textShiftX + 3.0f, lineY,
                        FancyToastRenderHelper.SCALE_HINT,
                        FancyToastRenderHelper.withAlpha(0xFF7ED6DF, rowAlpha),
                        false
                );
                lineY += 7.5f;
            }

            // Copy icon (copy_log.png 17x17, visual 7x7 scaled cleanly to match row typography)
            float copyCx = rowX + rowW - 10.5f;
            float copyCy = rowY + row.rowHeight * 0.5f;
            float copyScale = 0.72f + 0.10f * row.hoverProgress;
            float copyAlpha = rowAlpha * (0.45f + 0.55f * row.hoverProgress);
            float copyR = 1.0f;
            float copyG = 1.0f;
            float copyB = 1.0f;

            if (row.copiedFeedbackTimer > 0.01f) {
                float flash = Mth.clamp(row.copiedFeedbackTimer / 1.6f, 0.0f, 1.0f);
                copyR = Mth.lerp(flash, 1.0f, 0.35f);
                copyG = 1.0f;
                copyB = Mth.lerp(flash, 1.0f, 0.62f);
                copyAlpha = rowAlpha;
                copyScale = 0.72f + 0.14f * Mth.sin(flash * (float) Math.PI);
            }

            FancyToastRenderHelper.drawTintedIconCentered(
                    guiGraphics,
                    FancyToastRenderHelper.COPY_LOG_TEXTURE,
                    copyCx,
                    copyCy,
                    FancyToastRenderHelper.ICON_TEX_SIZE,
                    FancyToastRenderHelper.ICON_TEX_SIZE,
                    copyScale,
                    copyR, copyG, copyB,
                    copyAlpha
            );
        }

        private boolean isCloseButtonHovered(double mouseX, double mouseY, int x, int y, int w) {
            float closeCx = x + w - 10.5f;
            float closeCy = y + 10.0f;
            return Math.abs(mouseX - closeCx) <= 5.5 && Math.abs(mouseY - closeCy) <= 5.5;
        }

        private boolean handleMouseClick(Minecraft mc, double mouseX, double mouseY) {
            if (this.dismissing || this.expandProgress < 0.4f) {
                return false;
            }
            int x = computeDrawX();
            int y = Math.round(this.currentY);
            int w = Math.round(this.currentWidth);
            int h = Math.round(this.currentHeight);

            if (mouseX < x || mouseX > x + w || mouseY < y || mouseY > y + h) {
                return false;
            }

            if (isCloseButtonHovered(mouseX, mouseY, x, y, w)) {
                this.dismissing = true;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }

            for (RenderedEntryRow row : this.rows) {
                if (mouseX >= x + 6 && mouseX <= x + w - 6
                        && mouseY >= row.lastRenderedTopY && mouseY < row.lastRenderedBottomY) {
                    String payload = row.entry.copyPayload();
                    if (payload != null && !payload.isBlank()) {
                        mc.keyboardHandler.setClipboard(payload);
                        row.copiedFeedbackTimer = 1.6f;
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15f));
                    }
                    return true;
                }
            }
            return true;
        }

        private boolean handleMouseScroll(double mouseX, double mouseY, double scrollDeltaY) {
            if (this.dismissing || this.expandProgress < 0.5f || this.totalEntriesContentHeight <= this.entriesViewportHeight) {
                return false;
            }
            int x = computeDrawX();
            int y = Math.round(this.currentY);
            int w = Math.round(this.currentWidth);
            int h = Math.round(this.currentHeight);

            if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h) {
                int maxScroll = Math.max(0, this.totalEntriesContentHeight - this.entriesViewportHeight);
                this.targetScrollY = Mth.clamp(this.targetScrollY - (float) scrollDeltaY * 14.0f, 0.0f, maxScroll);
                return true;
            }
            return false;
        }
    }
}
