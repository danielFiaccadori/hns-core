package net.dndats.hackersandslashers.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.FlashInfo;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class DamageFlashGeoLayer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {

    public DamageFlashGeoLayer(GeoEntityRenderer<T> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(PoseStack poseStack, T entity, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (!ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get()) {
            return;
        }

        if (!(entity instanceof LivingEntity livingEntity)) {
            return;
        }

        FlashInfo info = DamageFlashManager.getFlashInfo(livingEntity);
        if (info == null) {
            return;
        }

        long duration = info.durationMs() > 0 ? info.durationMs() : 50L;
        long age = System.currentTimeMillis() - info.spawnTime();
        if (age >= duration) {
            DamageFlashManager.clearFlash(livingEntity);
            return;
        }

        int color = info.color();
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        float a;
        if (duration > 50L) {
            float progress = (float) age / (float) duration;
            float remaining = 1.0f - progress;
            a = remaining * remaining;
        } else {
            a = 1.0f;
        }

        int finalPackedColor = ((int)(a * 255) << 24) | ((int)(r * 255) << 16) | ((int)(g * 255) << 8) | (int)(b * 255);

        ResourceLocation textureResource = this.getTextureResource(entity);
        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();
        RenderType customRenderType = ModRenderTypes.entityDamageFlash(textureResource);
        VertexConsumer customConsumer;
        if (shadersActive) {
            customConsumer = DistortionDirectMeshHelper.createAfterimageRecordingConsumer(textureResource, 1.0f);
        } else {
            customConsumer = bufferSource.getBuffer(customRenderType);
        }

        this.getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, customRenderType, customConsumer, partialTick, packedLight, OverlayTexture.NO_OVERLAY, finalPackedColor);
    }
}
