package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/**
 * Helper class for rendering dynamic custom textures onto RuneItem stacks with full alpha blending support.
 */
public class RuneItemRendererHelper {

    /**
     * Attempts to render a custom item texture for the given rune item stack.
     *
     * @param stack         The rune item stack.
     * @param poseStack     The active PoseStack.
     * @param buffer        The MultiBufferSource.
     * @param packedLight   Packed light coordinates.
     * @param packedOverlay Packed overlay coordinates.
     * @return True if a custom texture was rendered, false if default model should render.
     */
    public static boolean renderCustomRuneTexture(ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        RuneData data = stack.get(ModDataComponents.RUNE_DATA.get());
        if (data == null || data.runeId() == null) {
            return false;
        }

        RuneDefinition def = RuneDefinitionLoader.INSTANCE.getRune(data.runeId());
        if (def == null || def.itemTexture() == null || def.itemTexture().isBlank()) {
            return false;
        }

        ResourceLocation texture = DynamicTextureManager.resolveOrRegister("rune_icon_" + def.id(), def.itemTexture());
        if (texture == null) {
            return false;
        }

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentCull(texture));
        Matrix4f matrix = poseStack.last().pose();

        // Render front face (facing +Z in [0, 1] unit space)
        renderQuad(consumer, matrix, 0f, 0f, 1f, 1f, 0.501f, 0f, 1f, 1f, 0f, packedLight, packedOverlay, 0f, 0f, 1f);
        // Render back face (facing -Z in [0, 1] unit space)
        renderQuad(consumer, matrix, 1f, 0f, 0f, 1f, 0.499f, 0f, 1f, 1f, 0f, packedLight, packedOverlay, 0f, 0f, -1f);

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
