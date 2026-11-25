package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reusable utility helper for Combat HUD rendering, 3-slice background blitting,
 * dynamic high-density circular mask application, and multi-layered cooldown slot drawing.
 */
public class CombatHudHelper {

    public static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/combat_hud_background.png");
    public static final ResourceLocation ABILITY_BG = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/ability_background.png");
    public static final ResourceLocation ABILITY_RING = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/ability_ring.png");
    public static final ResourceLocation ULTIMATE_BG = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/ultimate_background.png");
    public static final ResourceLocation ULTIMATE_RING = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/ultimate_ring.png");

    public static final String DEFAULT_POWER_ATTACK_ICON = "hackersandslashers:textures/gui/icons/power_attack.png";
    public static final String DEFAULT_BLOCK_ICON = "hackersandslashers:textures/gui/icons/block.png";

    /**
     * Container holding a registered masked OpenGL texture and its native pixel dimensions.
     *
     * @param location Registered ResourceLocation of the dynamic texture.
     * @param width    Native width in pixels.
     * @param height   Native height in pixels.
     */
    public record MaskedTexture(ResourceLocation location, int width, int height) {}

    private static final Map<String, MaskedTexture> MASKED_CACHE = new ConcurrentHashMap<>();

    /**
     * Applies a circular alpha mask from a background disk template to the source image,
     * maintaining the source image's full native pixel resolution and density.
     *
     * @param rawSource    Path to the source texture or Base64 image payload.
     * @param maskLocation ResourceLocation of the circular disk template used as alpha mask.
     * @return Resolved MaskedTexture containing ResourceLocation and native dimensions, or null if loading fails.
     */
    public static MaskedTexture getMaskedTexture(String rawSource, ResourceLocation maskLocation) {
        if (rawSource == null || rawSource.isBlank()) {
            return null;
        }

        String cacheKey = rawSource.trim() + "_" + maskLocation.toString();
        MaskedTexture cached = MASKED_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        try {
            byte[] srcBytes;
            if (ResourceHelper.isBase64Image(rawSource)) {
                srcBytes = Base64.getDecoder().decode(ResourceHelper.cleanBase64(rawSource));
            } else {
                ResourceLocation parsed = ResourceHelper.resolvePath(null, rawSource.trim());
                if (parsed == null) {
                    parsed = ResourceLocation.tryParse(rawSource.trim());
                }
                if (parsed == null) {
                    return null;
                }
                srcBytes = ResourceHelper.readBytes(Minecraft.getInstance().getResourceManager(), parsed);
            }

            if (srcBytes == null || srcBytes.length == 0) {
                return null;
            }

            byte[] maskBytes = ResourceHelper.readBytes(Minecraft.getInstance().getResourceManager(), maskLocation);
            if (maskBytes == null || maskBytes.length == 0) {
                return null;
            }

            NativeImage srcImage = NativeImage.read(srcBytes);
            NativeImage maskImage = NativeImage.read(maskBytes);

            int srcWidth = srcImage.getWidth();
            int srcHeight = srcImage.getHeight();
            int maskWidth = maskImage.getWidth();
            int maskHeight = maskImage.getHeight();

            NativeImage output = new NativeImage(srcWidth, srcHeight, false);

            for (int dy = 0; dy < srcHeight; dy++) {
                int my = (dy * maskHeight) / srcHeight;
                for (int dx = 0; dx < srcWidth; dx++) {
                    int mx = (dx * maskWidth) / srcWidth;
                    int maskPixel = maskImage.getPixelRGBA(mx, my);
                    int maskAlpha = (maskPixel >> 24) & 0xFF;

                    if (maskAlpha == 0) {
                        output.setPixelRGBA(dx, dy, 0);
                    } else {
                        int srcPixel = srcImage.getPixelRGBA(dx, dy);
                        int srcAlpha = (srcPixel >> 24) & 0xFF;

                        int combinedAlpha = (srcAlpha * maskAlpha) / 255;
                        if (combinedAlpha <= 0) {
                            output.setPixelRGBA(dx, dy, 0);
                        } else {
                            int finalPixel = (srcPixel & 0x00FFFFFF) | (combinedAlpha << 24);
                            output.setPixelRGBA(dx, dy, finalPixel);
                        }
                    }
                }
            }

            srcImage.close();
            maskImage.close();

            String dynIdentifier = "combat_hud_masked_" + Math.abs(cacheKey.hashCode());
            ResourceLocation registered = DynamicTextureManager.registerFromNativeImage(dynIdentifier, output, true);
            if (registered != null) {
                MaskedTexture result = new MaskedTexture(registered, srcWidth, srcHeight);
                MASKED_CACHE.put(cacheKey, result);
                return result;
            }
            return null;
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to mask combat HUD texture for '{}': {}", rawSource, e.getMessage());
            return null;
        }
    }

    /**
     * Renders a scalable 3-slice horizontal frame from the full HUD background texture,
     * leaving the left and right corners intact while stretching the center column.
     *
     * @param guiGraphics GuiGraphics render instance.
     * @param texture     ResourceLocation of the background sprite.
     * @param x           Top-left X coordinate on screen.
     * @param y           Top-left Y coordinate on screen.
     * @param width       Total frame width to draw.
     * @param height      Total frame height to draw.
     * @param texWidth    Atlas texture width.
     * @param texHeight   Atlas texture height.
     * @param cLeft       Left corner width in pixels.
     * @param cRight      Right corner width in pixels.
     */
    public static void drawThreeSlice(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y,
                                      int width, int height, int texWidth, int texHeight, int cLeft, int cRight) {
        drawThreeSlice(guiGraphics, texture, x, y, width, height, 0, 0, texWidth, height, texWidth, texHeight, cLeft, cRight);
    }

    /**
     * Renders a scalable 3-slice horizontal frame from a sub-region of a texture,
     * preserving left and right corners while stretching the horizontal center slice.
     *
     * @param guiGraphics GuiGraphics render instance.
     * @param texture     ResourceLocation of the source texture.
     * @param x           Top-left X coordinate on screen.
     * @param y           Top-left Y coordinate on screen.
     * @param width       Target frame width on screen.
     * @param height      Target frame height on screen.
     * @param srcX        Sub-region X origin in texture pixels.
     * @param srcY        Sub-region Y origin in texture pixels.
     * @param srcWidth    Sub-region width in texture pixels.
     * @param srcHeight   Sub-region height in texture pixels.
     * @param texWidth    Full texture atlas width.
     * @param texHeight   Full texture atlas height.
     * @param cLeft       Left corner cap width in pixels.
     * @param cRight      Right corner cap width in pixels.
     */
    public static void drawThreeSlice(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y,
                                      int width, int height, int srcX, int srcY, int srcWidth, int srcHeight,
                                      int texWidth, int texHeight, int cLeft, int cRight) {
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
     * Renders a single circular slot with 4 distinct layers:
     * 1. Background disk (blank fallback).
     * 2. Darkened icon (when in cooldown).
     * 3. Bright vertical swipe fill (smooth bottom-up wipe based on progress).
     * 4. Metallic outer ring.
     *
     * @param guiGraphics   GuiGraphics render instance.
     * @param x             X position on screen.
     * @param y             Y position on screen.
     * @param size          Slot diameter on screen (15 for ability, 21 for ultimate).
     * @param backgroundLoc ResourceLocation of the circular disk background.
     * @param ringLoc       ResourceLocation of the circular metallic frame ring.
     * @param icon          Resolved MaskedTexture container with native dimensions, or null if blank.
     * @param progress      Cooldown/charge progress between 0.0f and 1.0f (1.0f = ready).
     */
    public static void renderSlot(GuiGraphics guiGraphics, int x, int y, int size,
                                  ResourceLocation backgroundLoc, ResourceLocation ringLoc,
                                  MaskedTexture icon, float progress) {
        float clampedProgress = Math.clamp(progress, 0.0f, 1.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Layer 1: Background Disk (Blank)
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.blit(backgroundLoc, x, y, 0, 0, size, size, size, size);

        // Layer 2 & 3: Masked Icon with smooth vertical wipe preserving native pixel density
        if (icon != null && icon.location() != null) {
            UiIconHelper.drawFilledIcon(guiGraphics, icon.location(), x, y, size, icon.width(), icon.height(), clampedProgress);
        }

        // Layer 4: Metallic frame ring on top
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.blit(ringLoc, x, y, 0, 0, size, size, size, size);

        RenderSystem.disableBlend();
    }

    /**
     * Renders a static preview of the Combat HUD for the HUD configuration and repositioning screen.
     *
     * @param guiGraphics GuiGraphics render instance.
     * @param hudX        Top-left X coordinate of the HUD frame.
     * @param hudY        Top-left Y coordinate of the HUD frame.
     */
    public static void renderPreview(GuiGraphics guiGraphics, int hudX, int hudY) {
        MaskedTexture powerAttackIcon = getMaskedTexture(DEFAULT_POWER_ATTACK_ICON, ABILITY_BG);
        MaskedTexture blockIcon = getMaskedTexture(DEFAULT_BLOCK_ICON, ABILITY_BG);
        MaskedTexture ultIcon = getMaskedTexture("hackersandslashers:ultimates/katana_ultimate.png", ULTIMATE_BG);

        int trayX = hudX + 11;
        int trayWidth = 51;
        drawThreeSlice(guiGraphics, BACKGROUND, trayX, hudY, trayWidth, 17, 52, 17, 4, 6);

        renderSlot(guiGraphics, hudX + 24, hudY - 3, 15, ABILITY_BG, ABILITY_RING, powerAttackIcon, 1.0f);
        renderSlot(guiGraphics, hudX + 42, hudY - 3, 15, ABILITY_BG, ABILITY_RING, blockIcon, 1.0f);
        renderSlot(guiGraphics, hudX, hudY - 6, 21, ULTIMATE_BG, ULTIMATE_RING, ultIcon, 1.0f);

        float badgeCenterY = hudY + CombatHudKeybindHelper.DEFAULT_BADGE_ROW_OFFSET;
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 24, 15, badgeCenterY, "power_attack");
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX + 42, 15, badgeCenterY, "defense");
        CombatHudKeybindHelper.renderKeybindBadge(guiGraphics, hudX, 21, badgeCenterY, "ultimate");
    }

    /**
     * Clears cached masked dynamic textures upon client resource reload.
     */
    public static void clearCache() {
        MASKED_CACHE.clear();
    }
}
