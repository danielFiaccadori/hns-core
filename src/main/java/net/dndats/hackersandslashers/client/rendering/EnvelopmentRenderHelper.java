package net.dndats.hackersandslashers.client.rendering;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.utils.ClientVfxRenderHelper;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.EnvelopmentManager;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Utility helper for setting up and wrapping render buffers with active weapon envelopments.
 */
public class EnvelopmentRenderHelper {

    private static final ResourceLocation FALLBACK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/sharpness_envelopment.png");

    public static MultiBufferSource wrapBufferIfNeeded(LivingEntity entity, ItemStack stack, boolean isLeftHand, MultiBufferSource originalBuffer) {
        if (originalBuffer instanceof EnvelopmentBufferSource) {
            return originalBuffer;
        }

        if (entity == null || stack == null || stack.isEmpty() || originalBuffer == null) {
            return originalBuffer;
        }

        EnvelopmentManager.EnvelopmentInstance instance = EnvelopmentManager.getActiveEnvelopment(entity, isLeftHand);
        if (instance == null || instance.isFinished() || instance.layer == null) {
            return originalBuffer;
        }

        if (!instance.weapon.isEmpty() && instance.weapon.getItem() != stack.getItem()) {
            return originalBuffer;
        }

        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getTimer() != null ? mc.getTimer().getGameTimeDeltaPartialTick(true) : 1.0f;
        float progress = instance.getProgress(partialTick);

        TrailRenderingHelper.SpriteSheetUV uvCoords = TrailRenderingHelper.calculateSpriteSheetUV(
                progress, instance.layer.getAnimation(), false
        );

        ResourceLocation texture = (instance.layer.getTextures() != null && !instance.layer.getTextures().isEmpty())
                ? instance.layer.getTextures().get(0)
                : FALLBACK_TEXTURE;

        VfxRenderParameters renderParams = instance.layer.getRenderParameters();
        RenderType envelopmentRenderType = ModRenderTypes.getEnvelopmentRenderType(
                texture, renderParams, progress
        );

        int colorRgb = ClientVfxRenderHelper.sampleColorRgb(renderParams, progress, 0.5f, 0xFFFFFF);
        int r = (colorRgb >> 16) & 0xFF;
        int g = (colorRgb >> 8) & 0xFF;
        int b = colorRgb & 0xFF;
        int a = (int) (Mth.clamp(renderParams.computeProgressAlpha(progress), 0.0f, 1.0f) * 255);

        float sampledAdditive = renderParams.sampleAdditive(progress);
        float sampledGlow = renderParams.sampleGlow(progress);
        int packedChannelOverlay = ClientVfxRenderHelper.resolvePackedOverlay(envelopmentRenderType, sampledAdditive, sampledGlow);
        boolean fullBright = Math.max(sampledAdditive, sampledGlow) > 0.1f;

        BakedModel model = mc.getItemRenderer().getModel(stack, entity.level(), entity, 0);
        TextureAtlasSprite sprite = model != null ? model.getParticleIcon() : null;
        float spriteU0 = (sprite != null) ? sprite.getU0() : 0.0f;
        float spriteU1 = (sprite != null) ? sprite.getU1() : 1.0f;
        float spriteV0 = (sprite != null) ? sprite.getV0() : 0.0f;
        float spriteV1 = (sprite != null) ? sprite.getV1() : 1.0f;

        return new EnvelopmentBufferSource(
                originalBuffer, envelopmentRenderType, uvCoords,
                spriteU0, spriteU1, spriteV0, spriteV1,
                r, g, b, a, packedChannelOverlay, fullBright
        );
    }

    public static void finishRender() {
    }
}
