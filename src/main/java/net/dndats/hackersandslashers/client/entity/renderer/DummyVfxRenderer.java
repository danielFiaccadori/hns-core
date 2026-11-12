package net.dndats.hackersandslashers.client.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

/**
 * Client-side renderer for DummyVfxEntity.
 * Renders custom textured planes, ground slashes, or billboard visual effects
 * with rotation, scaling, and lifecycle fade animations.
 */
public class DummyVfxRenderer extends EntityRenderer<DummyVfxEntity> {

    private static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/entity/sweeping_wave.png");

    public DummyVfxRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(@NotNull DummyVfxEntity entity, float entityYaw, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        float scale = entity.getVfxScale();
        float lifeRatio = entity.getLifeRatio(partialTick);
        float alpha = Math.max(0.0f, Math.min(1.0f, 1.0f - lifeRatio));

        // Center on entity position
        poseStack.translate(0.0, 0.05, 0.0);

        String orientation = entity.getOrientation();
        if ("billboard".equalsIgnoreCase(orientation)) {
            poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        } else if ("upright".equalsIgnoreCase(orientation) || "vertical".equalsIgnoreCase(orientation) || "wall".equalsIgnoreCase(orientation)) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
            if (entity.getVfxPitch() != 0.0f) {
                poseStack.mulPose(Axis.XP.rotationDegrees(entity.getVfxPitch()));
            }
            if (entity.getVfxRoll() != 0.0f) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getVfxRoll()));
            }
        } else {
            // Default: "ground" (flat on ground)
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0f + entity.getVfxPitch()));
            if (entity.getVfxRoll() != 0.0f) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getVfxRoll()));
            }
        }

        poseStack.scale(scale, scale, scale);

        ResourceLocation texture = getTextureLocation(entity);
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityTranslucent(texture));
        Matrix4f pose = poseStack.last().pose();

        int a = (int) (alpha * 255.0f);
        int r = 255, g = 255, b = 255;

        // Render quad [-1, -1] to [1, 1]
        vertex(vertexConsumer, pose, -1.0f, -1.0f, 0.0f, 0.0f, 0.0f, r, g, b, a, packedLight);
        vertex(vertexConsumer, pose, 1.0f, -1.0f, 0.0f, 1.0f, 0.0f, r, g, b, a, packedLight);
        vertex(vertexConsumer, pose, 1.0f, 1.0f, 0.0f, 1.0f, 1.0f, r, g, b, a, packedLight);
        vertex(vertexConsumer, pose, -1.0f, 1.0f, 0.0f, 0.0f, 1.0f, r, g, b, a, packedLight);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void vertex(VertexConsumer consumer, Matrix4f pose, float x, float y, float z,
                        float u, float v, int r, int g, int b, int a, int packedLight) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0.0f, 0.0f, 1.0f);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull DummyVfxEntity entity) {
        String modelId = entity.getModelId();
        if (modelId != null && !modelId.isBlank()) {
            ResourceLocation parsed = ResourceLocation.tryParse(modelId);
            if (parsed != null) {
                String path = parsed.getPath();
                if (!path.startsWith("textures/")) {
                    path = "textures/" + path;
                }
                if (!path.endsWith(".png")) {
                    path = path + ".png";
                }
                return ResourceLocation.fromNamespaceAndPath(parsed.getNamespace(), path);
            }
        }
        return DEFAULT_TEXTURE;
    }
}

