package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight, @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        FlashInfo info = DamageFlashManager.getFlashInfo(entity);
        if (info == null) {
            return;
        }

        // Se o tempo desde o hit for maior que 50ms (exatamente 1 tick), o flash some instantaneamente
        long age = System.currentTimeMillis() - info.spawnTime();
        if (age > 50) {
            DamageFlashManager.clearFlash(entity);
            return;
        }

        int color = info.color();
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;

        if (a <= 0.01f) {
            a = 1.0f; // Ignorar fade, opacidade sempre 100% no único tick que durar
        } else {
            a = 1.0f; // Força opacidade máxima de qualquer forma para ser apenas um blink rápido e seco
        }

        int finalPackedColor = ((int)(a * 255) << 24) | ((int)(r * 255) << 16) | ((int)(g * 255) << 8) | (int)(b * 255);

        M entityModel = this.getParentModel();
        ResourceLocation textureLocation = this.getTextureLocation(entity);

        RenderType renderType = ModRenderTypes.entityDamageFlash(textureLocation);
        VertexConsumer vertexConsumer = buffer.getBuffer(renderType);

        entityModel.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, finalPackedColor);
    }
}
