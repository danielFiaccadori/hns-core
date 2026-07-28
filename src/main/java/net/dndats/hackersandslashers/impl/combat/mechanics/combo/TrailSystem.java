package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TrailSystem {

    private static final Map<Integer, List<TrailInstance>> entityTrails = new ConcurrentHashMap<>();

    private static int currentRenderFrame = 0;
    private static final Map<Integer, Integer> lastRecordFrame = new ConcurrentHashMap<>();

    public static final ResourceLocation TRAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_base.png");


    private static class TrailInstance {
        final Deque<TrailPoint> points = new ArrayDeque<>();
        final int color;
        final boolean isMirrored;
        final long startTime;
        final long lifetime;

        public TrailInstance(int color, boolean isMirrored, long startTime, long lifetime) {
            this.color = color;
            this.isMirrored = isMirrored;
            this.startTime = startTime;
            this.lifetime = lifetime;
        }
    }

    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int color, boolean isMirrored, long lifetimeMs) {
        int lastFrame = lastRecordFrame.getOrDefault(entityId, -1);
        if (lastFrame == currentRenderFrame) {
            return;
        }
        lastRecordFrame.put(entityId, currentRenderFrame);

        // Defensive copies — prevents external mutation from corrupting stored trail points
        Vector3f baseCopy = new Vector3f(baseWorldPos);
        Vector3f tipCopy = new Vector3f(tipWorldPos);

        float scale = 1.0f;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            net.minecraft.world.entity.Entity entity = mc.level.getEntity(entityId);
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                scale = (float) living.getAttributeValue(Attributes.SCALE);
            }
        }

        float scaledMinDistSqr = (0.4f * scale) * (0.4f * scale);
        float scaledMaxJumpSqr = (2.0f * scale) * (2.0f * scale);

        List<TrailInstance> instances = entityTrails.computeIfAbsent(entityId, k -> new ArrayList<>());
        long now = System.currentTimeMillis();

        TrailInstance currentInstance = null;

        if (!instances.isEmpty()) {
            currentInstance = instances.getLast();
        }

        boolean shouldStartNewTrail = false;

        if (currentInstance == null) {
            shouldStartNewTrail = true;
        } else {
            if (currentInstance.isMirrored != isMirrored) shouldStartNewTrail = true;
            if (currentInstance.color != color) shouldStartNewTrail = true;
            if (currentInstance.points.isEmpty()) shouldStartNewTrail = true;

            if (!currentInstance.points.isEmpty()) {
                float jumpDist = currentInstance.points.getFirst().tip().distanceSquared(tipCopy);

                if (jumpDist > scaledMaxJumpSqr) shouldStartNewTrail = true;
            }
        }

        if (shouldStartNewTrail) {
            currentInstance = new TrailInstance(color, isMirrored, now, lifetimeMs);
            instances.add(currentInstance);
        }

        Deque<TrailPoint> points = currentInstance.points;
        if (points.isEmpty()) {
            points.addFirst(new TrailPoint(baseCopy, tipCopy, now));
        } else {
            TrailPoint last = points.getFirst();
            float distSqr = last.tip().distanceSquared(tipCopy);

            if (distSqr > scaledMinDistSqr) {
                points.addFirst(new TrailPoint(baseCopy, tipCopy, now));
            }
        }

        if (points.size() > 1000) points.removeLast();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            currentRenderFrame++;
            if (currentRenderFrame % 2000 == 0) lastRecordFrame.clear();
        }

        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        RenderType renderType = ModRenderTypes.TRAIL_TRANSLUCENT;
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();

        var entityIterator = entityTrails.entrySet().iterator();
        while (entityIterator.hasNext()) {
            var entry = entityIterator.next();
            List<TrailInstance> instances = entry.getValue();

            for (int k = instances.size() - 1; k >= 0; k--) {
                TrailInstance instance = instances.get(k);
                Deque<TrailPoint> points = instance.points;

                long dynamicLifetime = instance.lifetime;
                int packedColor = instance.color;

                float red = ((packedColor >> 16) & 0xFF) / 255.0f;
                float green = ((packedColor >> 8) & 0xFF) / 255.0f;
                float blue = (packedColor & 0xFF) / 255.0f;

                long now = System.currentTimeMillis();
                points.removeIf(p -> (now - p.timestamp()) > dynamicLifetime);

                if (points.isEmpty()) {
                    instances.remove(k);
                    continue;
                }

                // Need at least 2 real points (virtual endpoints bring it to 4 for Catmull-Rom)
                if (points.size() < 2) continue;

                var rawPoints = new java.util.ArrayList<>(points);

                // Build the extended point list with virtual control points at both ends.
                // Catmull-Rom interpolates between p1→p2, using p0 and p3 only as control points.
                // Without virtual endpoints, the FIRST and LAST real points are never rendered,
                // causing the trail to start/end AWAY from the weapon instead of AT the weapon.
                var pointList = new java.util.ArrayList<TrailPoint>();

                // Virtual leading point: extrapolate from the first two real points
                TrailPoint first = rawPoints.get(0);
                if (rawPoints.size() >= 2) {
                    TrailPoint second = rawPoints.get(1);
                    Vector3f vBase = new Vector3f(first.base()).add(new Vector3f(first.base()).sub(second.base()));
                    Vector3f vTip = new Vector3f(first.tip()).add(new Vector3f(first.tip()).sub(second.tip()));
                    pointList.add(new TrailPoint(vBase, vTip, first.timestamp()));
                } else {
                    pointList.add(first);
                }

                // All real points
                pointList.addAll(rawPoints);

                // Virtual trailing point: extrapolate from the last two real points
                int lastIdx = rawPoints.size() - 1;
                TrailPoint last = rawPoints.get(lastIdx);
                if (rawPoints.size() >= 2) {
                    TrailPoint secondLast = rawPoints.get(lastIdx - 1);
                    Vector3f vBase = new Vector3f(last.base()).add(new Vector3f(last.base()).sub(secondLast.base()));
                    Vector3f vTip = new Vector3f(last.tip()).add(new Vector3f(last.tip()).sub(secondLast.tip()));
                    pointList.add(new TrailPoint(vBase, vTip, last.timestamp()));
                } else {
                    pointList.add(last);
                }

                // totalPoints counts only REAL points (for UV mapping)
                int totalPoints = rawPoints.size();

                int subdivisions = 5;

                for (int i = 0; i < pointList.size() - 3; i++) {
                    TrailPoint p0 = pointList.get(i);
                    TrailPoint p1 = pointList.get(i + 1);
                    TrailPoint p2 = pointList.get(i + 2);
                    TrailPoint p3 = pointList.get(i + 3);

                    float age1 = now - p1.timestamp();
                    float age2 = now - p2.timestamp();

                    float uStartGlobal = (float) i / (float) totalPoints;
                    float uEndGlobal = (float) (i + 1) / (float) totalPoints;

                    for (int j = 0; j < subdivisions; j++) {
                        float t = (float) j / subdivisions;
                        float tNext = (float) (j + 1) / subdivisions;

                        // Direct interpolation: trace the actual path each point of the weapon took
                        Vector3f base1 = safeCatmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                        Vector3f tip1 = safeCatmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                        Vector3f base2 = safeCatmullRom(p0.base(), p1.base(), p2.base(), p3.base(), tNext);
                        Vector3f tip2 = safeCatmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), tNext);

                        float currentAge1 = Mth.lerp(t, age1, age2);
                        float currentAge2 = Mth.lerp(tNext, age1, age2);
                        
                        // Tapering (Afinamento da cauda)
                        float taper1 = Math.clamp(currentAge1 / (float) dynamicLifetime, 0.0f, 1.0f);
                        Vector3f center1 = new Vector3f(base1).add(tip1).mul(0.5f);
                        base1.lerp(center1, taper1 * 0.9f);
                        tip1.lerp(center1, taper1 * 0.9f);

                        float taper2 = Math.clamp(currentAge2 / (float) dynamicLifetime, 0.0f, 1.0f);
                        Vector3f center2 = new Vector3f(base2).add(tip2).mul(0.5f);
                        base2.lerp(center2, taper2 * 0.9f);
                        tip2.lerp(center2, taper2 * 0.9f);

                        float b1x = base1.x - (float)cameraPos.x; float b1y = base1.y - (float)cameraPos.y; float b1z = base1.z - (float)cameraPos.z;
                        float tp1x = tip1.x - (float)cameraPos.x; float tp1y = tip1.y - (float)cameraPos.y; float tp1z = tip1.z - (float)cameraPos.z;

                        float b2x = base2.x - (float)cameraPos.x; float b2y = base2.y - (float)cameraPos.y; float b2z = base2.z - (float)cameraPos.z;
                        float tp2x = tip2.x - (float)cameraPos.x; float tp2y = tip2.y - (float)cameraPos.y; float tp2z = tip2.z - (float)cameraPos.z;

                        float rawProgress1 = Mth.lerp(t, uStartGlobal, uEndGlobal);
                        float rawProgress2 = Mth.lerp(tNext, uStartGlobal, uEndGlobal);

                        float u1 = 1.0f - rawProgress1;
                        float u2 = 1.0f - rawProgress2;

                        float vBase = 1.0f;
                        float vTip  = 0.0f;

                        // Fade-Out individual por vértice
                        float alpha1 = 1.0f - Math.clamp(currentAge1 / (float) dynamicLifetime, 0.0f, 1.0f);
                        float alpha2 = 1.0f - Math.clamp(currentAge2 / (float) dynamicLifetime, 0.0f, 1.0f);
                        
                        // Opcional: Curva ease-out para o fade sumir mais suave
                        alpha1 = alpha1 * alpha1;
                        alpha2 = alpha2 * alpha2;

                        consumer.addVertex(poseStack.last().pose(), b1x, b1y, b1z)
                                .setColor(red, green, blue, alpha1)
                                .setUv(u1, vBase);

                        consumer.addVertex(poseStack.last().pose(), tp1x, tp1y, tp1z)
                                .setColor(red, green, blue, alpha1)
                                .setUv(u1, vTip);

                        consumer.addVertex(poseStack.last().pose(), tp2x, tp2y, tp2z)
                                .setColor(red, green, blue, alpha2)
                                .setUv(u2, vTip);

                        consumer.addVertex(poseStack.last().pose(), b2x, b2y, b2z)
                                .setColor(red, green, blue, alpha2)
                                .setUv(u2, vBase);
                    }
                }
            }

            // Se a entidade não tem mais trails ativas, remove do mapa principal
            if (instances.isEmpty()) {
                entityIterator.remove();
            }
        }

        bufferSource.endBatch(renderType);

        poseStack.popPose();
    }


    /**
     * Catmull-Rom with overshoot guard.
     * If the spline result deviates more than 2x the linear segment distance
     * from the linear interpolation, it falls back to linear to prevent
     * wild overshoots during rapid direction changes.
     */
    private static Vector3f safeCatmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
        Vector3f splineResult = catmullRom(p0, p1, p2, p3, t);

        // Linear interpolation as reference
        Vector3f linearResult = new Vector3f(p1).lerp(new Vector3f(p2), t);

        float segmentLength = p1.distance(p2);
        float maxDeviation = segmentLength * 2.0f;

        float deviation = splineResult.distance(linearResult);
        if (deviation > maxDeviation && maxDeviation > 0.001f) {
            // Blend back toward linear proportionally to how far the overshoot is
            float blend = maxDeviation / deviation;
            return new Vector3f(linearResult).lerp(splineResult, blend);
        }

        return splineResult;
    }

    private static Vector3f catmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;

        float f0 = -0.5f * t3 + t2 - 0.5f * t;
        float f1 =  1.5f * t3 - 2.5f * t2 + 1.0f;
        float f2 = -1.5f * t3 + 2.0f * t2 + 0.5f * t;
        float f3 =  0.5f * t3 - 0.5f * t2;

        return new Vector3f(
                (p0.x * f0) + (p1.x * f1) + (p2.x * f2) + (p3.x * f3),
                (p0.y * f0) + (p1.y * f1) + (p2.y * f2) + (p3.y * f3),
                (p0.z * f0) + (p1.z * f1) + (p2.z * f2) + (p3.z * f3)
        );
    }
}