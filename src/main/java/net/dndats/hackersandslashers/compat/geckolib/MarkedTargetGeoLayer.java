package net.dndats.hackersandslashers.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.dndats.hackersandslashers.client.effects.layers.ColorChangingVertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class MarkedTargetGeoLayer<T extends LivingEntity & GeoAnimatable> extends GeoRenderLayer<T> {

    public MarkedTargetGeoLayer(GeoEntityRenderer<T> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(PoseStack poseStack, T entity, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {

        if (!MarkedTargetsManager.isMarked(entity)) {
            return;
        }

        float alphaFactor = MarkedTargetsManager.getRemainingAlpha(entity);
        if (alphaFactor <= 0.0f) {
            return;
        }

        int red = 255, green = 20, blue = 20;
        int alphaByte = (int)(alphaFactor * 150);
        int finalPackedColor = (alphaByte << 24) | (red << 16) | (green << 8) | blue;

        RenderType customRenderType = ModRenderTypes.entityMarked(this.getTextureResource(entity));
        VertexConsumer customConsumer = bufferSource.getBuffer(customRenderType);

        ColorChangingVertexConsumer colorConsumer = new ColorChangingVertexConsumer(customConsumer, finalPackedColor);

        this.getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, customRenderType, colorConsumer, partialTick, packedLight, packedOverlay, 0x00000000);
    }
}
