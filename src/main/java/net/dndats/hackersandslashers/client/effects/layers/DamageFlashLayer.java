package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.FlashInfo;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

public class DamageFlashLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public DamageFlashLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight, T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.hurtTime <= 0 || !HackersAndSlashersClient.config.enable_custom_damage_flash) {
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

        M entityModel = this.getParentModel();
        ResourceLocation textureLocation = this.getTextureLocation(entity);

        RenderType renderType = ModRenderTypes.entityDamageFlash(textureLocation);
        VertexConsumer vertexConsumer = buffer.getBuffer(renderType);

        ColorChangingVertexConsumer colorConsumer = new ColorChangingVertexConsumer(vertexConsumer, finalPackedColor);

        entityModel.renderToBuffer(poseStack, colorConsumer, packedLight, OverlayTexture.NO_OVERLAY);
    }

}
