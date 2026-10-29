package net.dndats.hackersandslashers.client.rendering;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.EnvelopmentManager;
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

    /**
     * Checks if an active envelopment exists for the given entity and hand, wrapping the
     * {@link MultiBufferSource} if necessary.
     *
     * @param entity The entity holding the weapon.
     * @param stack The weapon ItemStack being rendered.
     * @param isLeftHand Whether this render pass is for the left/offhand.
     * @param originalBuffer The incoming buffer source.
     * @return The wrapped buffer source, or the original buffer if no envelopment is active.
     */
    public static MultiBufferSource wrapBufferIfNeeded(LivingEntity entity, ItemStack stack, boolean isLeftHand, MultiBufferSource originalBuffer) {
        if (entity == null || stack == null || stack.isEmpty() || originalBuffer == null) {
            return originalBuffer;
        }

        EnvelopmentManager.EnvelopmentInstance instance = EnvelopmentManager.getActiveEnvelopment(entity, isLeftHand);
        if (instance == null || instance.isFinished() || instance.layer == null) {
            return originalBuffer;
        }

        // Validate item matches active instance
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

        boolean isAdditive = "additive".equalsIgnoreCase(instance.layer.getBlendMode());
        RenderType envelopmentRenderType = isAdditive
                ? ModRenderTypes.envelopmentAdditive(texture)
                : ModRenderTypes.envelopmentTranslucent(texture);

        int r = 255;
        int g = 255;
        int b = 255;

        if (instance.layer.getColor() != null && instance.layer.getColor().getColors() != null && !instance.layer.getColor().getColors().isEmpty()) {
            int col = instance.layer.getColor().getColors().get(0);
            if (col != -1) {
                r = (col >> 16) & 0xFF;
                g = (col >> 8) & 0xFF;
                b = col & 0xFF;
            }
        }

        int a = (int) (Mth.clamp(instance.layer.getOpacity(), 0.0f, 1.0f) * 255);

        // Resolve item sprite UV bounds in the atlas for precise de-atlasing
        BakedModel model = mc.getItemRenderer().getModel(stack, entity.level(), entity, 0);
        TextureAtlasSprite sprite = model != null ? model.getParticleIcon() : null;
        float spriteU0 = (sprite != null) ? sprite.getU0() : 0.0f;
        float spriteU1 = (sprite != null) ? sprite.getU1() : 1.0f;
        float spriteV0 = (sprite != null) ? sprite.getV0() : 0.0f;
        float spriteV1 = (sprite != null) ? sprite.getV1() : 1.0f;

        return new EnvelopmentBufferSource(originalBuffer, envelopmentRenderType, uvCoords, spriteU0, spriteU1, spriteV0, spriteV1, r, g, b, a);
    }
}
