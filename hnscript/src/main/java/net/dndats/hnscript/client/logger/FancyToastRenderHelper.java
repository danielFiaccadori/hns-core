package net.dndats.hnscript.client.logger;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.settings.KeyModifier;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Stateless rendering and animation math helper for the FancyLogger 9-slice toast overlay.
 */
@OnlyIn(Dist.CLIENT)
public final class FancyToastRenderHelper {

    public static final ResourceLocation LOGGER_BG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "textures/logger/logger_background.png");
    public static final ResourceLocation LOGGER_MSG_BG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "textures/logger/logger_message_background.png");
    public static final ResourceLocation CLOSE_LOG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "textures/logger/close_log.png");
    public static final ResourceLocation COPY_LOG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "textures/logger/copy_log.png");
    public static final ResourceLocation KEYBOARD_KEY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "textures/logger/keyboard_key.png");

    private static final int KEYCAP_SRC_X = 3;
    private static final int KEYCAP_SRC_Y = 3;
    private static final int KEYCAP_SRC_W = 11;
    private static final int KEYCAP_SRC_H = 11;
    private static final int KEYCAP_SLICE_BORDER = 3;
    private static final int KEYCAP_TEXT_COLOR = 0xFFF0F2FA;

    private static final Map<String, String> KEY_ABBREVIATIONS = Map.ofEntries(
            Map.entry("key.keyboard.left.alt", "ALT"),
            Map.entry("key.keyboard.right.alt", "ALT"),
            Map.entry("key.keyboard.left.shift", "SHF"),
            Map.entry("key.keyboard.right.shift", "SHF"),
            Map.entry("key.keyboard.left.control", "CTL"),
            Map.entry("key.keyboard.right.control", "CTL"),
            Map.entry("key.keyboard.space", "SPC"),
            Map.entry("key.keyboard.tab", "TAB"),
            Map.entry("key.keyboard.caps.lock", "CAP"),
            Map.entry("key.keyboard.enter", "ENT"),
            Map.entry("key.keyboard.keypad.enter", "ENT"),
            Map.entry("key.keyboard.backspace", "BSP"),
            Map.entry("key.keyboard.escape", "ESC"),
            Map.entry("key.keyboard.delete", "DEL"),
            Map.entry("key.keyboard.insert", "INS"),
            Map.entry("key.keyboard.home", "HOM"),
            Map.entry("key.keyboard.end", "END"),
            Map.entry("key.keyboard.page.up", "PGU"),
            Map.entry("key.keyboard.page.down", "PGD"),
            Map.entry("key.keyboard.up", "UP"),
            Map.entry("key.keyboard.down", "DN"),
            Map.entry("key.keyboard.left", "LT"),
            Map.entry("key.keyboard.right", "RT"),
            Map.entry("key.mouse.left", "LMB"),
            Map.entry("key.mouse.right", "RMB"),
            Map.entry("key.mouse.middle", "MMB"),
            Map.entry("key.mouse.4", "M4"),
            Map.entry("key.mouse.5", "M5")
    );

    public static final ResourceLocation FONT_HEADER =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "quinquefive");
    public static final ResourceLocation FONT_SANS_BOLD =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "pixeloidsansbold");
    public static final ResourceLocation FONT_SANS =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "pixeloidsans");
    public static final ResourceLocation FONT_MONO =
            ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "pixeloidmono");

    public static final int TEX_WIDTH = 15;
    public static final int TEX_HEIGHT = 14;
    public static final int CORNER_SIZE = 4;

    public static final int MSG_TEX_WIDTH = 13;
    public static final int MSG_TEX_HEIGHT = 13;
    public static final int MSG_CORNER_SIZE = 2;

    public static final int ICON_TEX_SIZE = 17;

    public static final float SCALE_HEADER = 0.68f;
    public static final float SCALE_SUBTITLE = 0.72f;
    public static final float SCALE_BODY = 0.70f;
    public static final float SCALE_HINT = 0.65f;

    private FancyToastRenderHelper() {
    }

    /**
     * Builds a literal component styled with one of HnScript's custom pixel fonts.
     */
    public static Component styled(String text, ResourceLocation fontLocation) {
        return Component.literal(text != null ? text : "").withStyle(Style.EMPTY.withFont(fontLocation));
    }

    /**
     * Measures the rendered pixel width of a component when scaled by {@code scale}.
     */
    public static int measureScaledWidth(Font font, Component component, float scale) {
        return Mth.ceil(font.width(component) * scale);
    }

    /**
     * Splits a component into wrapped lines that fit within {@code maxPixelWidth} when rendered at {@code scale}.
     */
    public static List<FormattedCharSequence> splitScaled(Font font, Component component, int maxPixelWidth, float scale) {
        int unscaledWidth = Math.max(30, Mth.floor(maxPixelWidth / Math.max(0.1f, scale)));
        return font.split(component, unscaledWidth);
    }

    /**
     * Renders a {@link Component} at a fractional scale using the PoseStack.
     */
    public static void drawScaledComponent(
            GuiGraphics guiGraphics,
            Font font,
            Component text,
            float x,
            float y,
            float scale,
            int argbColor,
            boolean shadow
    ) {
        if ((argbColor >>> 24) <= 4) {
            return;
        }
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, text, 0, 0, argbColor, shadow);
        pose.popPose();
    }

    /**
     * Renders a wrapped {@link FormattedCharSequence} line at a fractional scale using the PoseStack.
     */
    public static void drawScaledSequence(
            GuiGraphics guiGraphics,
            Font font,
            FormattedCharSequence sequence,
            float x,
            float y,
            float scale,
            int argbColor,
            boolean shadow
    ) {
        if ((argbColor >>> 24) <= 4) {
            return;
        }
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, sequence, 0, 0, argbColor, shadow);
        pose.popPose();
    }

    /**
     * Renders a dynamically sized 9-slice background box with alpha blending.
     */
    public static void drawNineSlice(
            GuiGraphics guiGraphics,
            ResourceLocation texture,
            int x,
            int y,
            int width,
            int height,
            int texWidth,
            int texHeight,
            int cLeft,
            int cTop,
            int cRight,
            int cBottom,
            float alpha
    ) {
        drawNineSlice(guiGraphics, texture, x, y, width, height, texWidth, texHeight, cLeft, cTop, cRight, cBottom, 1.0f, 1.0f, 1.0f, alpha);
    }

    /**
     * Renders a dynamically sized 9-slice background box with RGB tint and alpha blending.
     */
    public static void drawNineSlice(
            GuiGraphics guiGraphics,
            ResourceLocation texture,
            int x,
            int y,
            int width,
            int height,
            int texWidth,
            int texHeight,
            int cLeft,
            int cTop,
            int cRight,
            int cBottom,
            float r,
            float g,
            float b,
            float alpha
    ) {
        if (alpha <= 0.01f || width <= cLeft + cRight || height <= cTop + cBottom) {
            return;
        }
        int centerW = width - cLeft - cRight;
        int centerH = height - cTop - cBottom;
        int texCenterW = texWidth - cLeft - cRight;
        int texCenterH = texHeight - cTop - cBottom;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, g, b, Mth.clamp(alpha, 0.0f, 1.0f));

        // 4 Corners
        guiGraphics.blit(texture, x, y, 0, 0, cLeft, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y, texWidth - cRight, 0, cRight, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x, y + height - cBottom, 0, texHeight - cBottom, cLeft, cBottom, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y + height - cBottom, texWidth - cRight, texHeight - cBottom, cRight, cBottom, texWidth, texHeight);

        // 4 Edges
        guiGraphics.blit(texture, x + cLeft, y, centerW, cTop, (float) cLeft, 0f, texCenterW, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x + cLeft, y + height - cBottom, centerW, cBottom, (float) cLeft, (float) (texHeight - cBottom), texCenterW, cBottom, texWidth, texHeight);
        guiGraphics.blit(texture, x, y + cTop, cLeft, centerH, 0f, (float) cTop, cLeft, texCenterH, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y + cTop, cRight, centerH, (float) (texWidth - cRight), (float) cTop, cRight, texCenterH, texWidth, texHeight);

        // Center fill
        guiGraphics.blit(texture, x + cLeft, y + cTop, centerW, centerH, (float) cLeft, (float) cTop, texCenterW, texCenterH, texWidth, texHeight);

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }

    /**
     * Renders a centered, tinted, and smoothly scaled icon texture around exact screen center coordinates.
     */
    public static void drawTintedIconCentered(
            GuiGraphics guiGraphics,
            ResourceLocation texture,
            float centerX,
            float centerY,
            int texWidth,
            int texHeight,
            float scale,
            float r,
            float g,
            float b,
            float alpha
    ) {
        if (alpha <= 0.01f) {
            return;
        }
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 0.0f);
        pose.scale(scale, scale, 1.0f);
        pose.translate(-texWidth * 0.5f, -texHeight * 0.5f, 0.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, g, b, Mth.clamp(alpha, 0.0f, 1.0f));
        guiGraphics.blit(texture, 0, 0, 0, 0, texWidth, texHeight, texWidth, texHeight);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();

        pose.popPose();
    }

    /**
     * Resolves a concise uppercase label matching the Combat HUD keycap formatting for a {@link KeyMapping}.
     */
    public static String formatKeyLabel(@Nullable KeyMapping keyMapping, String fallback) {
        if (keyMapping == null || keyMapping.isUnbound()) {
            return fallback;
        }
        InputConstants.Key key = keyMapping.getKey();
        String keyName = key.getName();

        String baseLabel = KEY_ABBREVIATIONS.get(keyName);
        if (baseLabel == null) {
            if (key.getType() == InputConstants.Type.MOUSE) {
                baseLabel = "M" + (key.getValue() + 1);
            } else {
                String translated = keyMapping.getTranslatedKeyMessage().getString().trim().toUpperCase(Locale.ROOT);
                baseLabel = translated.length() > 4 ? translated.substring(0, 4) : translated;
                if (baseLabel.isBlank()) {
                    baseLabel = fallback;
                }
            }
        }

        String modPrefix = switch (keyMapping.getKeyModifier()) {
            case SHIFT -> "S+";
            case CONTROL -> "C+";
            case ALT -> "A+";
            default -> "";
        };
        return modPrefix + baseLabel;
    }

    /**
     * Computes the rendered width of a 3-slice keyboard keycap badge for the given label and target height.
     */
    public static float measureKeycapWidth(Font font, String label, float targetHeight) {
        Component styledLabel = styled(label, FONT_HEADER);
        int rawAdvanceWidth = font.width(styledLabel);
        int visibleInkWidth = Math.max(1, rawAdvanceWidth - 1);
        float innerTextScale = visibleInkWidth <= 6 ? 1.0f : 0.72f;
        int scaledInkWidth = Math.round(visibleInkWidth * innerTextScale);
        int unscaledKeyWidth = Math.max(KEYCAP_SRC_W, scaledInkWidth + 6);
        float badgeScale = targetHeight / KEYCAP_SRC_H;
        return unscaledKeyWidth * badgeScale;
    }

    /**
     * Renders a scaled 3-slice keyboard keycap badge (matching the Combat HUD keybind style) with alpha support.
     *
     * @return The rendered width in GUI pixels.
     */
    public static float drawKeycapBadge(
            GuiGraphics guiGraphics,
            Font font,
            float x,
            float centerY,
            float targetHeight,
            String label,
            float alpha
    ) {
        Component styledLabel = styled(label, FONT_HEADER);
        int rawAdvanceWidth = font.width(styledLabel);
        int visibleInkWidth = Math.max(1, rawAdvanceWidth - 1);
        float innerTextScale = visibleInkWidth <= 6 ? 1.0f : 0.72f;
        int scaledInkWidth = Math.round(visibleInkWidth * innerTextScale);
        int unscaledKeyWidth = Math.max(KEYCAP_SRC_W, scaledInkWidth + 6);

        float badgeScale = targetHeight / KEYCAP_SRC_H;
        float renderedWidth = unscaledKeyWidth * badgeScale;
        if (alpha <= 0.02f) {
            return renderedWidth;
        }

        float drawY = centerY - (targetHeight / 2.0f);

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(x, drawY, 0.0f);
        pose.scale(badgeScale, badgeScale, 1.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, Mth.clamp(alpha, 0.0f, 1.0f));
        drawThreeSlice(
                guiGraphics,
                KEYBOARD_KEY_TEXTURE,
                0, 0,
                unscaledKeyWidth, KEYCAP_SRC_H,
                KEYCAP_SRC_X, KEYCAP_SRC_Y, KEYCAP_SRC_W, KEYCAP_SRC_H,
                ICON_TEX_SIZE, ICON_TEX_SIZE,
                KEYCAP_SLICE_BORDER, KEYCAP_SLICE_BORDER
        );
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();

        int textColor = withAlpha(KEYCAP_TEXT_COLOR, alpha);
        if ((textColor >>> 24) > 4) {
            float localCenterX = unscaledKeyWidth / 2.0f;
            float localTextX = localCenterX - ((visibleInkWidth * innerTextScale) / 2.0f);
            float localTextY = 5.5f - (3.0f * innerTextScale) - 2.5f;

            pose.pushPose();
            pose.translate(localTextX, localTextY, 0.0f);
            pose.scale(innerTextScale, innerTextScale, 1.0f);
            guiGraphics.drawString(font, styledLabel, 0, 0, textColor, false);
            pose.popPose();
        }

        pose.popPose();
        return renderedWidth;
    }

    /**
     * Renders a horizontally stretchable 3-slice sprite region.
     */
    public static void drawThreeSlice(
            GuiGraphics guiGraphics,
            ResourceLocation texture,
            int x,
            int y,
            int width,
            int height,
            int srcX,
            int srcY,
            int srcWidth,
            int srcHeight,
            int texWidth,
            int texHeight,
            int cLeft,
            int cRight
    ) {
        int centerW = width - cLeft - cRight;
        int texCenterW = srcWidth - cLeft - cRight;

        guiGraphics.blit(texture, x, y, cLeft, height, (float) srcX, (float) srcY, cLeft, srcHeight, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y, cRight, height,
                (float) (srcX + srcWidth - cRight), (float) srcY, cRight, srcHeight, texWidth, texHeight);

        if (centerW > 0 && texCenterW > 0) {
            guiGraphics.blit(texture, x + cLeft, y, centerW, height,
                    (float) (srcX + cLeft), (float) srcY, texCenterW, srcHeight, texWidth, texHeight);
        }
    }

    /**
     * Frame-rate independent exponential damping towards a target value.
     */
    public static float smoothDamp(float current, float target, float speed, float deltaSeconds) {
        if (Math.abs(target - current) < 0.0005f) {
            return target;
        }
        float factor = 1.0f - (float) Math.exp(-speed * Math.max(0.0f, deltaSeconds));
        return current + (target - current) * factor;
    }

    /**
     * Smooth deceleration easing curve.
     */
    public static float easeOutCubic(float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        float inv = 1.0f - clamped;
        return 1.0f - inv * inv * inv;
    }

    /**
     * Smooth acceleration easing curve.
     */
    public static float easeInCubic(float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        return clamped * clamped * clamped;
    }

    /**
     * Smooth overshoot easing curve for tactile slide-in animations.
     */
    public static float easeOutBack(float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        float c1 = 1.35f;
        float c3 = c1 + 1.0f;
        float p = clamped - 1.0f;
        return 1.0f + c3 * p * p * p + c1 * p * p;
    }

    /**
     * Applies a normalized alpha multiplier (`0..1`) to an RGB or ARGB color integer.
     */
    public static int withAlpha(int rgbOrArgb, float alphaMultiplier) {
        int baseAlpha = (rgbOrArgb >>> 24) & 0xFF;
        if (baseAlpha == 0) {
            baseAlpha = 0xFF;
        }
        int finalAlpha = Mth.clamp(Math.round(baseAlpha * Mth.clamp(alphaMultiplier, 0.0f, 1.0f)), 0, 255);
        return (finalAlpha << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    /**
     * Returns the primary accent color associated with an {@link FancyLogger.IssueSeverity}.
     */
    public static int severityAccentColor(FancyLogger.IssueSeverity severity) {
        if (severity == null) {
            return 0xFFFF5252;
        }
        return switch (severity) {
            case ERROR -> 0xFFFF5252;
            case WARN -> 0xFFFFB74D;
            case INFO -> 0xFF4DD0E1;
        };
    }
}
