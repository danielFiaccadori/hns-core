package net.dndats.hackersandslashers.client.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.extras.rework.sweeping.ShockwaveEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class ShockwaveRenderer extends EntityRenderer<ShockwaveEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/entity/shockwave.png");

    public ShockwaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ShockwaveEntity entity, float entityYaw, float partialTick, PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));

        float scale = entity.getScale(partialTick);
        poseStack.scale(scale, 1.0f, scale);

        poseStack.mulPose(Axis.XP.rotationDegrees(90));

        // 4. Alpha Fade
        float alpha = entity.getAlpha(partialTick);

        if (alpha > 0) {
            VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityTranslucent(this.getTextureLocation(entity)));

            PoseStack.Pose pose = poseStack.last();
            Matrix4f poseMatrix = pose.pose();
            Matrix3f normalMatrix = pose.normal();

            vertex(vertexConsumer, poseMatrix, normalMatrix, -0.5f, -0.5f, alpha, 0, 1);
            vertex(vertexConsumer, poseMatrix, normalMatrix, 0.5f, -0.5f, alpha, 1, 1);
            vertex(vertexConsumer, poseMatrix, normalMatrix, 0.5f, 0.5f, alpha, 1, 0);
            vertex(vertexConsumer, poseMatrix, normalMatrix, -0.5f, 0.5f, alpha, 0, 0);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void vertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, float x, float y, float alpha, float u, float v) {
        consumer.addVertex(pose, x, y, 0.0F)
                .setColor(1.0F, 1.0F, 1.0F, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880) // Luz Máxima
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull ShockwaveEntity entity) {
        return TEXTURE;
    }
}
