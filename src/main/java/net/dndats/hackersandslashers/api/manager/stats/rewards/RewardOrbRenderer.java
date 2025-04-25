package net.dndats.hackersandslashers.api.manager.stats.rewards;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class RewardOrbRenderer extends EntityRenderer<RewardOrbEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/entity/reward_orb.png");
    private static final RenderType RENDER_TYPE = RenderType.energySwirl(TEXTURE, 0.0F, 0.0F);

    public RewardOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.15F;
        this.shadowStrength = 0.75F;
    }

    @Override
    public void render(RewardOrbEntity orb, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {

        poseStack.pushPose();

        float time = (orb.tickCount + partialTicks) / 10.0f;
        float pulse = 0.95f + 0.25f * Mth.sin(time);
        float bobOffset = Mth.sin(time) * 0.1F;

        poseStack.translate(0.0F, 0.2F + bobOffset, 0.0F);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(0.3F, 0.3F, 0.3F);

        Vec3 baseColor = orb.getRgbColor();

        double mixWith = 0.1;
        double rMix = Mth.clamp(baseColor.x * pulse, 0.0, 1.0) * (1.0 - mixWith) + mixWith;
        double gMix = Mth.clamp(baseColor.y * pulse, 0.0, 1.0) * (1.0 - mixWith) + mixWith;
        double bMix = Mth.clamp(baseColor.z * pulse, 0.0, 1.0) * (1.0 - mixWith) + mixWith;

        int r = (int) (Mth.clamp(rMix, 0.5, 1.0) * 255);
        int g = (int) (Mth.clamp(gMix, 0.5, 1.0) * 255);
        int b = (int) (Mth.clamp(bMix, 0.5, 1.0) * 255);

        VertexConsumer consumer = buffer.getBuffer(RENDER_TYPE);
        PoseStack.Pose matrix = poseStack.last();

        int fullLight = 0xF000F0;

        vertex(consumer, matrix, -0.5F, -0.25F, r, g, b, 0f, 1f, fullLight);
        vertex(consumer, matrix,  0.5F, -0.25F, r, g, b, 1f, 1f, fullLight);
        vertex(consumer, matrix,  0.5F,  0.75F, r, g, b, 1f, 0f, fullLight);
        vertex(consumer, matrix, -0.5F,  0.75F, r, g, b, 0f, 0f, fullLight);

        poseStack.popPose();
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, int r, int g, int b,
                               float u, float v, int light) {
        consumer.addVertex(pose, x, y, 0.0F)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull RewardOrbEntity orb) {
        return TEXTURE;
    }
}