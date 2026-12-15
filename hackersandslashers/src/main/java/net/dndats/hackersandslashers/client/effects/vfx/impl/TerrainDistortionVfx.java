package net.dndats.hackersandslashers.client.effects.vfx.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.afterimage.TranslucentAlphaVertexConsumer;
import net.dndats.hackersandslashers.client.effects.vfx.IWorldVfx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

import java.util.List;

/**
 * Client-side 3D world VFX rendering distorted copies of terrain surface blocks without mutating
 * world block data. Supports radial wave propagation, inward/outward tilt with per-block rotational
 * variation, surface-above packed lighting, biome tinting, and smooth alpha fade-out.
 */
@OnlyIn(Dist.CLIENT)
public class TerrainDistortionVfx implements IWorldVfx {

    /**
     * Immutable snapshot of one distorted surface block and its target displacement/rotation.
     */
    public record DistortedBlockEntry(
            BlockPos pos,
            BlockState state,
            int packedLight,
            int delayTicks,
            float targetLiftY,
            float targetPullX,
            float targetPullZ,
            float targetRotXRad,
            float targetRotYRad,
            float targetRotZRad
    ) {}

    private final List<DistortedBlockEntry> entries;
    private final int inTicks;
    private final int holdTicks;
    private final int fadeOutTicks;
    private final int totalMaxTicks;

    private int ageTicks = 0;

    /**
     * Constructs a new terrain distortion visual effect instance.
     *
     * @param entries       Sampled surface blocks with precomputed lighting and transforms.
     * @param inTicks       Ticks to pop/tilt into peak distortion.
     * @param holdTicks     Ticks to hold peak distortion before fading.
     * @param fadeOutTicks  Ticks to smoothly fade alpha out while relaxing back.
     */
    public TerrainDistortionVfx(
            List<DistortedBlockEntry> entries,
            int inTicks,
            int holdTicks,
            int fadeOutTicks
    ) {
        this.entries = entries;
        this.inTicks = Math.max(1, inTicks);
        this.holdTicks = Math.max(0, holdTicks);
        this.fadeOutTicks = Math.max(1, fadeOutTicks);

        int maxDelay = 0;
        for (DistortedBlockEntry entry : entries) {
            if (entry.delayTicks() > maxDelay) {
                maxDelay = entry.delayTicks();
            }
        }
        this.totalMaxTicks = maxDelay + this.inTicks + this.holdTicks + this.fadeOutTicks;
    }

    @Override
    public String getId() {
        return "terrain_distortion";
    }

    @Override
    public void onStart() {
    }

    @Override
    public void tick() {
        ageTicks++;
    }

    @Override
    public boolean isFinished() {
        return entries.isEmpty() || ageTicks >= totalMaxTicks;
    }

    @Override
    public void renderWorld(PoseStack poseStack, Camera camera, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || entries.isEmpty()) {
            return;
        }

        Vec3 camPos = camera.getPosition();
        float elapsedTicks = ageTicks + partialTick;

        BlockRenderDispatcher blockDispatcher = mc.getBlockRenderer();
        ModelBlockRenderer modelRenderer = blockDispatcher.getModelRenderer();
        BlockColors blockColors = mc.getBlockColors();

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        RenderType renderType = RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer rawConsumer = bufferSource.getBuffer(renderType);

        int lifecycleDuration = inTicks + holdTicks + fadeOutTicks;

        for (DistortedBlockEntry entry : entries) {
            float localTime = elapsedTicks - entry.delayTicks();
            if (localTime < 0.0f || localTime >= lifecycleDuration) {
                continue;
            }

            float alpha = computeAlpha(localTime);
            if (alpha <= 0.01f) {
                continue;
            }

            float transformWeight = computeTransformWeight(localTime);
            float liftY = entry.targetLiftY() * transformWeight;
            float pullX = entry.targetPullX() * transformWeight;
            float pullZ = entry.targetPullZ() * transformWeight;

            Quaternionf rotation = new Quaternionf().rotateXYZ(
                    entry.targetRotXRad() * transformWeight,
                    entry.targetRotYRad() * transformWeight,
                    entry.targetRotZRad() * transformWeight
            );

            BakedModel model = blockDispatcher.getBlockModel(entry.state());
            int tintColor = blockColors.getColor(entry.state(), level, entry.pos(), 0);
            float red = tintColor != -1 ? ((tintColor >> 16) & 0xFF) / 255.0f : 1.0f;
            float green = tintColor != -1 ? ((tintColor >> 8) & 0xFF) / 255.0f : 1.0f;
            float blue = tintColor != -1 ? (tintColor & 0xFF) / 255.0f : 1.0f;

            VertexConsumer consumer = new TranslucentAlphaVertexConsumer(rawConsumer, alpha);

            poseStack.pushPose();
            poseStack.translate(
                    entry.pos().getX() - camPos.x + 0.5 + pullX,
                    entry.pos().getY() - camPos.y + 0.5 + liftY,
                    entry.pos().getZ() - camPos.z + 0.5 + pullZ
            );
            poseStack.mulPose(rotation);
            poseStack.translate(-0.5, -0.5, -0.5);

            modelRenderer.renderModel(
                    poseStack.last(),
                    consumer,
                    entry.state(),
                    model,
                    red,
                    green,
                    blue,
                    entry.packedLight(),
                    OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    renderType
            );

            poseStack.popPose();
        }

        bufferSource.endBatch(renderType);
    }

    private float computeTransformWeight(float localTime) {
        if (localTime < inTicks) {
            float t = Mth.clamp(localTime / inTicks, 0.0f, 1.0f);
            float inv = 1.0f - t;
            return 1.0f - (inv * inv * inv);
        }
        if (localTime < inTicks + holdTicks) {
            return 1.0f;
        }
        float fadeT = Mth.clamp((localTime - inTicks - holdTicks) / fadeOutTicks, 0.0f, 1.0f);
        // Settle slightly downward during fade-out without snapping flat
        return Mth.lerp(fadeT * fadeT, 1.0f, 0.45f);
    }

    private float computeAlpha(float localTime) {
        if (localTime < inTicks) {
            // Quick 1-tick fade-in so overlapping chunk renders do not pop harshly
            return Mth.clamp(localTime / Math.min(1.5f, (float) inTicks), 0.0f, 1.0f);
        }
        if (localTime < inTicks + holdTicks) {
            return 1.0f;
        }
        float fadeT = Mth.clamp((localTime - inTicks - holdTicks) / fadeOutTicks, 0.0f, 1.0f);
        float smooth = fadeT * fadeT * (3.0f - 2.0f * fadeT);
        return 1.0f - smooth;
    }
}
