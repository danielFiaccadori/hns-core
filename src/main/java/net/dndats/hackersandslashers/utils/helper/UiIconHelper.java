package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager.DynamicIconTexture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Stateless utility helper centralizing UI icon resolution and anti-aliased rendering across HUDs and tooltips.
 * Preserves crisp pixel art on magnification while enabling continuous mipmap minification for high-resolution icons.
 */
@OnlyIn(Dist.CLIENT)
public final class UiIconHelper {

    private UiIconHelper() {
    }

    /**
     * Resolves a texture reference into a cached GPU {@link DynamicIconTexture} with gradual mipmaps.
     *
     * @param texture Registered dynamic texture or static asset {@link ResourceLocation}.
     * @return Resolved {@link DynamicIconTexture}, or null if unavailable.
     */
    public static DynamicIconTexture resolveIconTexture(ResourceLocation texture) {
        if (texture == null) {
            return null;
        }
        DynamicIconTexture registered = DynamicTextureManager.getMetadataByLocation(texture);
        return registered != null ? registered : DynamicTextureManager.resolveStaticResourceIcon(texture, true);
    }

    /**
     * Draws a UI icon at the target position and dimensions using smooth mipmap minification when applicable.
     *
     * @param guiGraphics Target {@link GuiGraphics} context.
     * @param texture     Icon {@link ResourceLocation}.
     * @param x           Screen X coordinate.
     * @param y           Screen Y coordinate.
     * @param width       Rendered width in GUI pixels.
     * @param height      Rendered height in GUI pixels.
     */
    public static void drawIcon(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height) {
        drawIcon(guiGraphics, texture, x, y, width, height, false);
    }

    /**
     * Draws a UI icon with optional horizontal mirroring and smooth mipmap minification when applicable.
     *
     * @param guiGraphics      Target {@link GuiGraphics} context.
     * @param texture          Icon {@link ResourceLocation}.
     * @param x                Screen X coordinate.
     * @param y                Screen Y coordinate.
     * @param width            Rendered width in GUI pixels.
     * @param height           Rendered height in GUI pixels.
     * @param mirrorHorizontal True to flip the texture horizontally.
     */
    public static void drawIcon(GuiGraphics guiGraphics, ResourceLocation texture,
                                int x, int y, int width, int height, boolean mirrorHorizontal) {
        if (guiGraphics == null || texture == null) {
            return;
        }

        DynamicIconTexture resolved = resolveIconTexture(texture);
        ResourceLocation targetLoc = resolved != null ? resolved.location() : texture;
        int texW = resolved != null ? resolved.width() : width;
        int texH = resolved != null ? resolved.height() : height;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        blitQuad(guiGraphics, targetLoc, x, y, width, height, texW, texH, mirrorHorizontal, 1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }

    /**
     * Draws a square UI icon with bottom-up cooldown/charge scissor fill over a darkened base layer.
     *
     * @param guiGraphics Target {@link GuiGraphics} context.
     * @param texture     Icon {@link ResourceLocation}.
     * @param x           Screen X coordinate.
     * @param y           Screen Y coordinate.
     * @param size        Rendered square diameter in GUI pixels.
     * @param texWidth    Native texture width in pixels.
     * @param texHeight   Native texture height in pixels.
     * @param progress    Normalized fill progress between 0.0f and 1.0f.
     */
    public static void drawFilledIcon(GuiGraphics guiGraphics, ResourceLocation texture,
                                      int x, int y, int size, int texWidth, int texHeight, float progress) {
        if (guiGraphics == null || texture == null) {
            return;
        }

        float clamped = Math.clamp(progress, 0.0f, 1.0f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (clamped < 1.0f) {
            blitQuad(guiGraphics, texture, x, y, size, size, texWidth, texHeight, false, 0.30f, 0.30f, 0.30f, 1.0f);

            int fillHeight = Math.round(size * clamped);
            if (fillHeight > 0) {
                int yOffset = size - fillHeight;
                guiGraphics.enableScissor(x, y + yOffset, x + size, y + size);
                blitQuad(guiGraphics, texture, x, y, size, size, texWidth, texHeight, false, 1.0f, 1.0f, 1.0f, 1.0f);
                guiGraphics.disableScissor();
            }
        } else {
            blitQuad(guiGraphics, texture, x, y, size, size, texWidth, texHeight, false, 1.0f, 1.0f, 1.0f, 1.0f);
        }

        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }

    /**
     * Executes the actual textured quad blit with color tinting and optional horizontal UV flip.
     *
     * @param guiGraphics      Target {@link GuiGraphics} context.
     * @param texture          Texture {@link ResourceLocation}.
     * @param x                Screen X coordinate.
     * @param y                Screen Y coordinate.
     * @param width            Target quad width.
     * @param height           Target quad height.
     * @param texWidth         Texture pixel width.
     * @param texHeight        Texture pixel height.
     * @param mirrorHorizontal True to mirror horizontally via negative U span.
     * @param red              Red tint factor (0..1).
     * @param green            Green tint factor (0..1).
     * @param blue             Blue tint factor (0..1).
     * @param alpha            Alpha factor (0..1).
     */
    private static void blitQuad(GuiGraphics guiGraphics, ResourceLocation texture,
                                 int x, int y, int width, int height,
                                 int texWidth, int texHeight, boolean mirrorHorizontal,
                                 float red, float green, float blue, float alpha) {
        guiGraphics.setColor(red, green, blue, alpha);
        float uOffset = mirrorHorizontal ? (float) texWidth : 0.0f;
        int uWidth = mirrorHorizontal ? -texWidth : texWidth;
        guiGraphics.blit(texture, x, y, width, height, uOffset, 0.0f, uWidth, texHeight, texWidth, texHeight);
    }
}
