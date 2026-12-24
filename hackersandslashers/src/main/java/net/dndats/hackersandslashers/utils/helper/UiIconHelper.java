package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.dndats.hnscript.client.utils.DynamicTextureManager.DynamicIconTexture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class UiIconHelper {

    private UiIconHelper() {
    }

    public static DynamicIconTexture resolveIconTexture(ResourceLocation texture) {
        if (texture == null) {
            return null;
        }
        DynamicIconTexture registered = DynamicTextureManager.getMetadataByLocation(texture);
        return registered != null ? registered : DynamicTextureManager.resolveStaticResourceIcon(texture, true);
    }

    public static void drawIcon(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height) {
        drawIcon(guiGraphics, texture, x, y, width, height, false);
    }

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
