package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import java.util.ArrayList;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ProjectileTrailSystem {

    private static final Map<Integer, ProjectileTrailInstance> entityTrails = new ConcurrentHashMap<>();

    private static int currentRenderFrame = 0;
    private static final Map<Integer, Integer> lastRecordFrame = new ConcurrentHashMap<>();

    public record ProjectileTrailPoint(Vector3f position, long timestamp) {}

    private static class ProjectileTrailInstance {
        final Deque<ProjectileTrailPoint> points = new ArrayDeque<>();
        final int color;
        final long lifetime;
        final float thickness;

        public ProjectileTrailInstance(int color, long lifetime, float thickness) {
            this.color = color;
            this.lifetime = lifetime;
            this.thickness = thickness;
        }
    }

    public static void recordPoint(int entityId, Vector3f position, int color, long lifetimeMs, float thickness) {
        int lastFrame = lastRecordFrame.getOrDefault(entityId, -1);
        if (lastFrame == currentRenderFrame) {
            return;
        }
        lastRecordFrame.put(entityId, currentRenderFrame);

        long now = System.currentTimeMillis();

        ProjectileTrailInstance currentInstance = entityTrails.computeIfAbsent(entityId, k -> new ProjectileTrailInstance(color, lifetimeMs, thickness));

        Deque<ProjectileTrailPoint> points = currentInstance.points;
        if (points.isEmpty()) {
            points.addFirst(new ProjectileTrailPoint(position, now));
        } else {
            ProjectileTrailPoint last = points.getFirst();
            float distSqr = last.position().distanceSquared(position);
            
            if (distSqr > 0.005f) {
                points.addFirst(new ProjectileTrailPoint(position, now));
            }
        }

        if (points.size() > 500) points.removeLast();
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

        RenderType renderType = ModRenderTypes.PROJECTILE_TRAIL;
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();

        var entityIterator = entityTrails.entrySet().iterator();
        while (entityIterator.hasNext()) {
            var entry = entityIterator.next();
            ProjectileTrailInstance instance = entry.getValue();
            Deque<ProjectileTrailPoint> points = instance.points;

            long dynamicLifetime = instance.lifetime;
            int packedColor = instance.color;

            float red = ((packedColor >> 16) & 0xFF) / 255.0f;
            float green = ((packedColor >> 8) & 0xFF) / 255.0f;
            float blue = (packedColor & 0xFF) / 255.0f;

            long now = System.currentTimeMillis();
            points.removeIf(p -> (now - p.timestamp()) > dynamicLifetime);

            if (points.isEmpty()) {
                entityIterator.remove();
                continue;
            }

            var rawPoints = new ArrayList<>(points);

            Entity entity = mc.level.getEntity(entry.getKey());
            if (entity != null) {
                float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
                Vector3f currentPos = new Vector3f(
                        (float) Mth.lerp(pt, entity.xo, entity.getX()),
                        (float) Mth.lerp(pt, entity.yo, entity.getY()),
                        (float) Mth.lerp(pt, entity.zo, entity.getZ())
                );
                rawPoints.set(0, new ProjectileTrailPoint(currentPos, now));
            }

            if (rawPoints.size() < 2) continue;

            var pointList = new ArrayList<ProjectileTrailPoint>();

            Vector3f vFirst = new Vector3f(rawPoints.get(0).position()).add(
                    new Vector3f(rawPoints.get(0).position()).sub(rawPoints.get(1).position())
            );
            pointList.add(new ProjectileTrailPoint(vFirst, rawPoints.get(0).timestamp()));

            pointList.addAll(rawPoints);

            int lastIdx = rawPoints.size() - 1;
            Vector3f vLast = new Vector3f(rawPoints.get(lastIdx).position()).add(
                    new Vector3f(rawPoints.get(lastIdx).position()).sub(rawPoints.get(lastIdx - 1).position())
            );
            pointList.add(new ProjectileTrailPoint(vLast, rawPoints.get(lastIdx).timestamp()));

            long oldestRenderedAge = Math.max(1, now - rawPoints.get(lastIdx).timestamp());
            float fadeLifetime = Math.min(dynamicLifetime, oldestRenderedAge);

            int subdivisions = 3;

            for (int i = 0; i < pointList.size() - 3; i++) {
                ProjectileTrailPoint p0 = pointList.get(i);
                ProjectileTrailPoint p1 = pointList.get(i + 1);
                ProjectileTrailPoint p2 = pointList.get(i + 2);
                ProjectileTrailPoint p3 = pointList.get(i + 3);

                float age1 = now - p1.timestamp();
                float age2 = now - p2.timestamp();

                for (int j = 0; j < subdivisions; j++) {
                    float t = (float) j / subdivisions;
                    float tNext = (float) (j + 1) / subdivisions;

                    Vector3f pos1 = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), t);
                    Vector3f pos2 = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), tNext);

                    // Central difference for smooth tangents, works at t=0 and t=1 smoothly connecting segments
                    Vector3f t1_prev = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), t - 0.01f);
                    Vector3f t1_next = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), t + 0.01f);
                    Vector3f tangent1 = new Vector3f(t1_next).sub(t1_prev);
                    if (tangent1.lengthSquared() < 0.0001f) tangent1.set(0, 1, 0); else tangent1.normalize();

                    Vector3f t2_prev = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), tNext - 0.01f);
                    Vector3f t2_next = catmullRom(p0.position(), p1.position(), p2.position(), p3.position(), tNext + 0.01f);
                    Vector3f tangent2 = new Vector3f(t2_next).sub(t2_prev);
                    if (tangent2.lengthSquared() < 0.0001f) tangent2.set(0, 1, 0); else tangent2.normalize();

                    Vector3f dirToCam1 = new Vector3f((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z).sub(pos1).normalize();
                    Vector3f dirToCam2 = new Vector3f((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z).sub(pos2).normalize();

                    Vector3f up1 = new Vector3f();
                    dirToCam1.cross(tangent1, up1).normalize();

                    Vector3f up2 = new Vector3f();
                    dirToCam2.cross(tangent2, up2).normalize();

                    float currentAge1 = Mth.lerp(t, age1, age2);
                    float currentAge2 = Mth.lerp(tNext, age1, age2);

                    float tailTaper1 = 1.0f - Math.clamp(currentAge1 / fadeLifetime, 0.0f, 1.0f);
                    float tailTaper2 = 1.0f - Math.clamp(currentAge2 / fadeLifetime, 0.0f, 1.0f);

                    float headTaper1 = Math.clamp(currentAge1 / 30.0f, 0.0f, 1.0f);
                    float headTaper2 = Math.clamp(currentAge2 / 30.0f, 0.0f, 1.0f);

                    float taper1 = tailTaper1 * headTaper1;
                    float taper2 = tailTaper2 * headTaper2;
                    
                    taper1 = taper1 * taper1;
                    taper2 = taper2 * taper2;

                    float halfWidth1 = (instance.thickness * taper1) / 2.0f;
                    float halfWidth2 = (instance.thickness * taper2) / 2.0f;

                    Vector3f base1 = new Vector3f(pos1).add(new Vector3f(up1).mul(halfWidth1));
                    Vector3f tip1 = new Vector3f(pos1).sub(new Vector3f(up1).mul(halfWidth1));

                    Vector3f base2 = new Vector3f(pos2).add(new Vector3f(up2).mul(halfWidth2));
                    Vector3f tip2 = new Vector3f(pos2).sub(new Vector3f(up2).mul(halfWidth2));

                    float b1x = base1.x - (float)cameraPos.x; float b1y = base1.y - (float)cameraPos.y; float b1z = base1.z - (float)cameraPos.z;
                    float tp1x = tip1.x - (float)cameraPos.x; float tp1y = tip1.y - (float)cameraPos.y; float tp1z = tip1.z - (float)cameraPos.z;

                    float b2x = base2.x - (float)cameraPos.x; float b2y = base2.y - (float)cameraPos.y; float b2z = base2.z - (float)cameraPos.z;
                    float tp2x = tip2.x - (float)cameraPos.x; float tp2y = tip2.y - (float)cameraPos.y; float tp2z = tip2.z - (float)cameraPos.z;

                    float alpha1 = taper1;
                    float alpha2 = taper2;

                    consumer.addVertex(poseStack.last().pose(), b1x, b1y, b1z)
                            .setColor(red, green, blue, alpha1);

                    consumer.addVertex(poseStack.last().pose(), tp1x, tp1y, tp1z)
                            .setColor(red, green, blue, alpha1);

                    consumer.addVertex(poseStack.last().pose(), tp2x, tp2y, tp2z)
                            .setColor(red, green, blue, alpha2);

                    consumer.addVertex(poseStack.last().pose(), b2x, b2y, b2z)
                            .setColor(red, green, blue, alpha2);
                }
            }
        }

        bufferSource.endBatch(renderType);
        poseStack.popPose();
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
