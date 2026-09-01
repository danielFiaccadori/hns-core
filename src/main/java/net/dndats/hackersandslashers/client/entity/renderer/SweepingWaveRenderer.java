package net.dndats.hackersandslashers.client.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailPoint;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.impl.extras.rework.sweeping.SweepingWaveEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.player.Player;


public class SweepingWaveRenderer extends EntityRenderer<SweepingWaveEntity> {

    private static final Map<Integer, TrailSystem.TrailInstance> cachedTrails = new HashMap<>();

    public SweepingWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SweepingWaveEntity entity, float entityYaw, float partialTick, PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        if (entity.getOwner() == null) return;

        if (!cachedTrails.containsKey(entity.getId())) {
            boolean isLeft = net.dndats.hackersandslashers.utils.helper.PlayerHelper.wasLastAttackLeftHanded((Player)entity.getOwner());
            TrailSystem.TrailInstance trail = TrailSystem.cloneLastTrail(entity.getOwner().getId(), isLeft);
            if (trail != null && !trail.points.isEmpty()) {
                cachedTrails.put(entity.getId(), trail);
            } else {
                return;
            }
        }

        TrailSystem.TrailInstance trail = cachedTrails.get(entity.getId());
        List<TrailPoint> points = new ArrayList<>(trail.points);
        if (points.size() < 2) return;

        poseStack.pushPose();

        float lifeRatio = entity.getLifeRatio(partialTick);
        float alpha = 1.0f - (lifeRatio * lifeRatio); // ease out

        float expansion = entity.getCurrentWidth();

        Vec3 startPos = entity.getStartPos();

        // Calculate center of the trail to apply scale/expansion around it
        Vector3f center = new Vector3f(0,0,0);
        for (TrailPoint p : points) {
            center.add(p.base());
            center.add(p.tip());
        }
        center.mul(1.0f / (points.size() * 2));

        for (TrailSystem.LayerState layer : trail.layers) {
            RenderType renderType = ModRenderTypes.getTrailRenderType(layer.texture(), layer.blendMode());
            VertexConsumer consumer = buffer.getBuffer(renderType);

            int packedColor = layer.color();
            float red = ((packedColor >> 16) & 0xFF) / 255.0f;
            float green = ((packedColor >> 8) & 0xFF) / 255.0f;
            float blue = (packedColor & 0xFF) / 255.0f;

            for (int i = 0; i < points.size() - 1; i++) {
                TrailPoint p1 = points.get(i);
                TrailPoint p2 = points.get(i + 1);

                float u1 = 1.0f - ((float) i / (points.size() - 1));
                float u2 = 1.0f - ((float) (i + 1) / (points.size() - 1));

                Vector3f b1 = new Vector3f(p1.base());
                Vector3f t1 = new Vector3f(p1.tip());
                Vector3f b2 = new Vector3f(p2.base());
                Vector3f t2 = new Vector3f(p2.tip());

                // Expand outward from center
                b1.add(new Vector3f(b1).sub(center).normalize().mul(expansion / 2.0f));
                t1.add(new Vector3f(t1).sub(center).normalize().mul(expansion / 2.0f));
                b2.add(new Vector3f(b2).sub(center).normalize().mul(expansion / 2.0f));
                t2.add(new Vector3f(t2).sub(center).normalize().mul(expansion / 2.0f));

                // Transform to local space (poseStack origin is at entity current pos)
                // LocalPos = WorldPoint - StartPos (because entity moves by CurrentPos - StartPos, and rendering is at CurrentPos)
                float b1x = (float) (b1.x - startPos.x); float b1y = (float) (b1.y - startPos.y); float b1z = (float) (b1.z - startPos.z);
                float t1x = (float) (t1.x - startPos.x); float t1y = (float) (t1.y - startPos.y); float t1z = (float) (t1.z - startPos.z);
                float b2x = (float) (b2.x - startPos.x); float b2y = (float) (b2.y - startPos.y); float b2z = (float) (b2.z - startPos.z);
                float t2x = (float) (t2.x - startPos.x); float t2y = (float) (t2.y - startPos.y); float t2z = (float) (t2.z - startPos.z);

                consumer.addVertex(poseStack.last().pose(), b1x, b1y, b1z).setColor(red, green, blue, alpha).setUv(u1, 1.0f);
                consumer.addVertex(poseStack.last().pose(), t1x, t1y, t1z).setColor(red, green, blue, alpha).setUv(u1, 0.0f);
                consumer.addVertex(poseStack.last().pose(), t2x, t2y, t2z).setColor(red, green, blue, alpha).setUv(u2, 0.0f);
                consumer.addVertex(poseStack.last().pose(), b2x, b2y, b2z).setColor(red, green, blue, alpha).setUv(u2, 1.0f);
            }
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull SweepingWaveEntity entity) {
        return TrailSystem.TRAIL_TEXTURE;
    }

    public static void cleanCache(int entityId) {
        cachedTrails.remove(entityId);
    }
}
