package net.dndats.hackersandslashers.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.FlashInfo;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
        if (!(entity instanceof LivingEntity livingEntity)) {
            return;
        }

        FlashInfo info = DamageFlashManager.getFlashInfo(livingEntity);
        if (info == null) {
            return;
        }

        long age = System.currentTimeMillis() - info.spawnTime();
        if (age > 50) {
            DamageFlashManager.clearFlash(livingEntity);
            return;
        }

        int color = info.color();
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        if (a <= 0.01f) {
            a = 1.0f;
        } else {
            a = 1.0f;
        }

        int finalPackedColor = ((int)(a * 255) << 24) | ((int)(r * 255) << 16) | ((int)(g * 255) << 8) | (int)(b * 255);

        RenderType customRenderType = ModRenderTypes.entityDamageFlash(this.getTextureResource(entity));
        VertexConsumer customConsumer = bufferSource.getBuffer(customRenderType);

        this.getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, customRenderType, customConsumer, partialTick, packedLight, OverlayTexture.NO_OVERLAY, finalPackedColor);
    }
}
