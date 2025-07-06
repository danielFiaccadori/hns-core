package net.dndats.hackersandslashers.client.effects.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

public class MarkedTargetLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public MarkedTargetLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight, @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!MarkedTargetsManager.isMarked(entity)) {
            return;
        }

        float alphaFactor = MarkedTargetsManager.getRemainingAlpha(entity);
        if (alphaFactor <= 0.0f) {
            return;
        }

        int red = 255;
        int green = 100;
        int blue = 100;
        int alphaByte = (int)(alphaFactor * 150);
        int finalPackedColor = (alphaByte << 24) | (red << 16) | (green << 8) | blue;

        M entityModel = this.getParentModel();
        ResourceLocation textureLocation = this.getTextureLocation(entity);

        RenderType renderType = ModRenderTypes.entityMarked(textureLocation);
        VertexConsumer vertexConsumer = buffer.getBuffer(renderType);

        ColorChangingVertexConsumer colorConsumer = new ColorChangingVertexConsumer(vertexConsumer, finalPackedColor);

        entityModel.renderToBuffer(poseStack, colorConsumer, packedLight, OverlayTexture.NO_OVERLAY);
    }

}
