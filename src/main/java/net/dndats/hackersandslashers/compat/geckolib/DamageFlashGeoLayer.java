package net.dndats.hackersandslashers.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.FlashInfo;
import net.dndats.hackersandslashers.client.effects.layers.ColorChangingVertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class DamageFlashGeoLayer<T extends LivingEntity & GeoAnimatable> extends GeoRenderLayer<T> {

    public DamageFlashGeoLayer(GeoRenderer<T> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(PoseStack poseStack, T entity, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (entity.hurtTime <= 0  || !HackersAndSlashersClient.config.enable_custom_damage_flash) {
            DamageFlashManager.clearFlash(entity);
            return;
        }

        FlashInfo flashInfo = DamageFlashManager.getFlashInfo(entity);
        if (flashInfo == null) return;


        final int VIRTUAL_DURATION_TICKS = 4;

        if (entity.hurtTime <= entity.hurtDuration - VIRTUAL_DURATION_TICKS) {
            return;
        }

        float virtualTimeLeft = entity.hurtTime - (entity.hurtDuration - VIRTUAL_DURATION_TICKS);

        final float fadeStartTick = VIRTUAL_DURATION_TICKS / 2.0F;

        float alphaFactor;

        if (virtualTimeLeft > fadeStartTick) {
            alphaFactor = 1F;
        } else {
            alphaFactor = virtualTimeLeft / fadeStartTick;
        }

        int baseColorRGB = flashInfo.color();
        int alphaByte = (int) (alphaFactor * 255);
        int finalPackedColor = (alphaByte << 24) | baseColorRGB;

        RenderType customRenderType = ModRenderTypes.entityDamageFlash(this.getTextureResource(entity));
        VertexConsumer customConsumer = bufferSource.getBuffer(customRenderType);

        ColorChangingVertexConsumer colorConsumer = new ColorChangingVertexConsumer(customConsumer, finalPackedColor);

        this.getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, customRenderType, colorConsumer, partialTick, packedLight, packedOverlay, 0x00000000);
    }

}
