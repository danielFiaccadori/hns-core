package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Helper class for rendering dynamic custom textures (static or spritesheet-animated)
 * onto RuneItem stacks with full alpha blending support.
 */
public class RuneItemRendererHelper {

    public record ResolvedRuneTexture(ResourceLocation texture, TrailRenderingHelper.SpriteSheetUV uv) {
    }

    @Nullable
    public static ResolvedRuneTexture resolveRuneTexture(ItemStack stack) {
        RuneDefinition def = RuneManager.getRuneDefinition(stack);
        if (def == null || def.itemTexture() == null || def.itemTexture().isBlank()) {
            return null;
        }

        RuneDefinition.ItemTextureAnimationConfig anim = def.itemTextureAnimation();
        boolean animated = anim != null && (anim.totalFrames > 1 || anim.columns > 1 || anim.rows > 1);
        ResourceLocation texture = DynamicTextureManager.resolveOrRegister("rune_icon_" + def.id(), def.itemTexture(), !animated);
        if (texture == null) {
            return null;
        }

        TrailRenderingHelper.SpriteSheetUV uv;
        if (animated) {
            float fps = anim.fps > 0.0f ? anim.fps : 10.0f;
            int totalFrames = Math.max(1, anim.totalFrames);
            float cycleMs = Math.max(1.0f, (totalFrames / fps) * 1000.0f);
            float progress = (System.currentTimeMillis() % (long) cycleMs) / cycleMs;
            uv = TrailRenderingHelper.calculateSpriteSheetUV(progress, anim, false);
        } else {
            uv = new TrailRenderingHelper.SpriteSheetUV(0.0f, 1.0f, 0.0f, 1.0f);
        }

        return new ResolvedRuneTexture(texture, uv);
    }

    public static boolean renderCustomRuneTexture(ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ResolvedRuneTexture resolved = resolveRuneTexture(stack);
        if (resolved == null) {
            return false;
        }

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentCull(resolved.texture()));
        Matrix4f matrix = poseStack.last().pose();
        TrailRenderingHelper.SpriteSheetUV uv = resolved.uv();

        // Map top of cell (v0) to y=1 and bottom of cell (v1) to y=0 in 3D item space
        renderQuad(consumer, matrix, 0f, 0f, 1f, 1f, 0.501f, uv.u0(), uv.v1(), uv.u1(), uv.v0(), packedLight, packedOverlay, 0f, 0f, 1f);
        renderQuad(consumer, matrix, 1f, 0f, 0f, 1f, 0.499f, uv.u0(), uv.v1(), uv.u1(), uv.v0(), packedLight, packedOverlay, 0f, 0f, -1f);

        return true;
    }

    private static void renderQuad(VertexConsumer consumer, Matrix4f matrix,
                                   float x0, float y0, float x1, float y1, float z,
                                   float u0, float v0, float u1, float v1,
                                   int packedLight, int packedOverlay,
                                   float nx, float ny, float nz) {
        consumer.addVertex(matrix, x0, y0, z).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
        consumer.addVertex(matrix, x1, y0, z).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
        consumer.addVertex(matrix, x1, y1, z).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
        consumer.addVertex(matrix, x0, y1, z).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(packedOverlay).setLight(packedLight).setNormal(nx, ny, nz);
    }
}
