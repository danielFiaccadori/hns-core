package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.FlashInfo;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.Minecraft;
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
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight, @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get()) {
            return;
        }

        // Only render the custom flash on the local player if in third-person view
        if (entity == Minecraft.getInstance().player) {
            if (Minecraft.getInstance().options.getCameraType().isFirstPerson() || FirstPersonMode.isFirstPersonPass()) {
                return;
            }
        }

        FlashInfo info = DamageFlashManager.getFlashInfo(entity);
        if (info == null) {
            return;
        }

        long duration = info.durationMs() > 0 ? info.durationMs() : 50L;
        long age = System.currentTimeMillis() - info.spawnTime();
        if (age >= duration) {
            DamageFlashManager.clearFlash(entity);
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
            a = 1.0f; // Sharp instant blink for normal 1-tick damage flash
        }

        int finalPackedColor = ((int)(a * 255) << 24) | ((int)(r * 255) << 16) | ((int)(g * 255) << 8) | (int)(b * 255);

        M entityModel = this.getParentModel();
        ResourceLocation textureLocation = this.getTextureLocation(entity);

        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();
        VertexConsumer vertexConsumer;
        if (shadersActive) {
            vertexConsumer = DistortionDirectMeshHelper.createAfterimageRecordingConsumer(textureLocation, 1.0f);
        } else {
            RenderType renderType = ModRenderTypes.entityDamageFlash(textureLocation);
            vertexConsumer = buffer.getBuffer(renderType);
        }

        entityModel.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, finalPackedColor);
    }
}
