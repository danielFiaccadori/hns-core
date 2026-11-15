package net.dndats.hackersandslashers.client.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientVfxRenderHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

import java.util.List;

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
        VfxRenderParameters renderParams = entity.getRenderParameters();
        float lifeRatio = entity.getLifeRatio(partialTick);
        float ageTicks = entity.getAge() + partialTick;
        float alpha = renderParams.computeTickAlpha(ageTicks, Math.max(1, entity.getMaxLife()));
        if (alpha <= 0.001f) {
            super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
            return;
        }

        poseStack.pushPose();

        float scale = entity.getVfxScale() * renderParams.computeModelScale(lifeRatio);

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
        Matrix4f pose = poseStack.last().pose();

        int colorRgb = ClientVfxRenderHelper.sampleColorRgb(renderParams, lifeRatio, 0.5f, 0xFFFFFF);
        int a = (int) (alpha * 255.0f);
        int r = (colorRgb >> 16) & 0xFF;
        int g = (colorRgb >> 8) & 0xFF;
        int b = colorRgb & 0xFF;
        float sampledAdditive = renderParams.sampleAdditive(lifeRatio);
        float sampledGlow = renderParams.sampleGlow(lifeRatio);
        int renderLight = ClientVfxRenderHelper.resolvePackedLight(sampledAdditive, sampledGlow, packedLight);

        List<RenderType> renderTypes = ClientVfxRenderHelper.resolveRenderTypes(texture, renderParams, sampledAdditive, sampledGlow);
        for (RenderType renderType : renderTypes) {
            VertexConsumer vertexConsumer = buffer.getBuffer(renderType);
            int packedOverlay = ClientVfxRenderHelper.resolvePackedOverlay(renderType, sampledAdditive, sampledGlow);
            // Render quad [-1, -1] to [1, 1]
            vertex(vertexConsumer, pose, -1.0f, -1.0f, 0.0f, 0.0f, 0.0f, r, g, b, a, packedOverlay, renderLight);
            vertex(vertexConsumer, pose, 1.0f, -1.0f, 0.0f, 1.0f, 0.0f, r, g, b, a, packedOverlay, renderLight);
            vertex(vertexConsumer, pose, 1.0f, 1.0f, 0.0f, 1.0f, 1.0f, r, g, b, a, packedOverlay, renderLight);
            vertex(vertexConsumer, pose, -1.0f, 1.0f, 0.0f, 0.0f, 1.0f, r, g, b, a, packedOverlay, renderLight);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void vertex(VertexConsumer consumer, Matrix4f pose, float x, float y, float z,
                        float u, float v, int r, int g, int b, int a, int packedOverlay, int packedLight) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(packedOverlay)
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

