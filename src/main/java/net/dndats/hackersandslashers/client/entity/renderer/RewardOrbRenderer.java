package net.dndats.hackersandslashers.client.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.reward.RewardOrbEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;

/**
 * Renders the RewardOrb as a billboard quad facing the camera.
 * Applies color tint from the player's combat role, pulse animation,
 * and a subtle vertical bobbing effect.
 */
public class RewardOrbRenderer extends EntityRenderer<RewardOrbEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/entity/reward_orb_sprite.png");

    private static final float BASE_SIZE = 0.75f;

    public RewardOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.15f;
        this.shadowStrength = 0.75f;
    }

    @Override
    public void render(@NotNull RewardOrbEntity entity, float entityYaw, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {

        poseStack.pushPose();

        // Vertical bobbing
        float age = entity.getAge() + partialTick;
        float bob = (float) Math.sin(age * 0.1) * 0.08f;
        poseStack.translate(0.0, 0.25 + bob, 0.0);

        // Pulse effect and scale by participation
        float pulse = 1.0f + (float) Math.sin(age * 0.15) * 0.12f;
        // The scale goes from roughly 0.4x to 1.2x based on participation (0.0 to 1.0)
        float participationScale = 0.4f + (entity.getOrbScale() * 0.8f);
        float size = BASE_SIZE * pulse * participationScale;

        // Billboard rotation — face the camera
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        // Flip because the default camera orientation renders mirrored
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));

        // Color tint from combat role
        float r = entity.getOrbRed();
        float g = entity.getOrbGreen();
        float b = entity.getOrbBlue();

        // Boost brightness so it doesn't look too dark
        float maxComponent = Math.max(r, Math.max(g, b));
        if (maxComponent > 0 && maxComponent < 0.6f) {
            float boost = 0.6f / maxComponent;
            r = Math.min(1.0f, r * boost);
            g = Math.min(1.0f, g * boost);
            b = Math.min(1.0f, b * boost);
        }

        float alpha = 0.9f;

        // Render the billboard quad
        VertexConsumer consumer = buffer.getBuffer(ModRenderTypes.entityAdditiveEmissive(TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();

        // Sprite animation (4 frames horizontal, 256x64)
        int frameCount = 4;
        int ticksPerFrame = 3;
        int currentFrame = ((int) entity.getAge() / ticksPerFrame) % frameCount;

        float minU = currentFrame * (1.0f / frameCount);
        float maxU = (currentFrame + 1) * (1.0f / frameCount);
        float minV = 0.0f;
        float maxV = 1.0f;

        // Quad vertices (centered)
        float halfSize = size / 2.0f;
        consumer.addVertex(matrix, -halfSize, -halfSize, 0.0f)
                .setColor(r, g, b, alpha)
                .setUv(minU, maxV)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880) // Full brightness
                .setNormal(pose, 0.0f, 1.0f, 0.0f);

        consumer.addVertex(matrix, halfSize, -halfSize, 0.0f)
                .setColor(r, g, b, alpha)
                .setUv(maxU, maxV)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);

        consumer.addVertex(matrix, halfSize, halfSize, 0.0f)
                .setColor(r, g, b, alpha)
                .setUv(maxU, minV)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);

        consumer.addVertex(matrix, -halfSize, halfSize, 0.0f)
                .setColor(r, g, b, alpha)
                .setUv(minU, minV)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);

        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull RewardOrbEntity entity) {
        return TEXTURE;
    }
}
