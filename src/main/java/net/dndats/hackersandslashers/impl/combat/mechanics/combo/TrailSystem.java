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

    private static final float TRAIL_FADE_IN_DURATION = 130.0f;
    private static final float TRAIL_START_DELAY = 120.0f;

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

        float scale = 1.0f;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            net.minecraft.world.entity.Entity entity = mc.level.getEntity(entityId);
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                scale = (float) living.getAttributeValue(Attributes.SCALE);
            }
        }

        float scaledMinDistSqr = (0.5f * scale) * (0.5f * scale);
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
                float jumpDist = currentInstance.points.getFirst().tip().distanceSquared(tipWorldPos);

                // 2. Aplica a distância máxima dinâmica
                if (jumpDist > scaledMaxJumpSqr) shouldStartNewTrail = true;
            }
        }

        if (shouldStartNewTrail) {
            currentInstance = new TrailInstance(color, isMirrored, now, lifetimeMs);
            instances.add(currentInstance);
        }

        Deque<TrailPoint> points = currentInstance.points;
        if (points.isEmpty()) {
            points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
        } else {
            TrailPoint last = points.getFirst();
            float distSqr = last.tip().distanceSquared(tipWorldPos);

            // 3. Aplica a distância mínima dinâmica
            if (distSqr > scaledMinDistSqr) {
                points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
            }
        }

        if (points.size() > 300) points.removeLast();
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

        RenderType renderType = ModRenderTypes.TRAIL;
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

                if (points.size() < 4) continue;

                var pointList = new java.util.ArrayList<>(points);
                int totalPoints = pointList.size();
                long startTime = instance.startTime;
                float timeSinceStart = (float) (now - startTime);
                float effectiveTime = timeSinceStart - TRAIL_START_DELAY;
                float globalFadeIn = Math.clamp(effectiveTime / TRAIL_FADE_IN_DURATION, 0.0f, 1.0f);

                int subdivisions = 5;

                for (int i = 0; i < pointList.size() - 3; i++) {
                    TrailPoint p0 = pointList.get(i);
                    TrailPoint p1 = pointList.get(i + 1);
                    TrailPoint p2 = pointList.get(i + 2);
                    TrailPoint p3 = pointList.get(i + 3);

                    float segmentDistSq = p1.tip().distanceSquared(p2.tip());

                    if (segmentDistSq < (0.05f * 0.05f)) {
                        continue;
                    }

                    float age1 = now - p1.timestamp();
                    float age2 = now - p2.timestamp();

                    float uStartGlobal = (float) i / (float) totalPoints;
                    float uEndGlobal = (float) (i + 1) / (float) totalPoints;

                    for (int j = 0; j < subdivisions; j++) {
                        float t = (float) j / subdivisions;
                        float tNext = (float) (j + 1) / subdivisions;

                        Vector3f base1 = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                        Vector3f tip1 = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                        Vector3f base2 = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), tNext);
                        Vector3f tip2 = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), tNext);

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

                        float currentAge = Mth.lerp(t, age1, age2);
                        float fadeOut = 1.2f - (currentAge / (float) dynamicLifetime);

                        if (fadeOut < 0) fadeOut = 0;
                        float finalAlpha = fadeOut * globalFadeIn;

                        consumer.addVertex(poseStack.last().pose(), b1x, b1y, b1z)
                                .setColor(red, green, blue, finalAlpha)
                                .setUv(u1, vBase);

                        consumer.addVertex(poseStack.last().pose(), tp1x, tp1y, tp1z)
                                .setColor(red, green, blue, finalAlpha)
                                .setUv(u1, vTip);

                        consumer.addVertex(poseStack.last().pose(), tp2x, tp2y, tp2z)
                                .setColor(red, green, blue, finalAlpha)
                                .setUv(u2, vTip);

                        consumer.addVertex(poseStack.last().pose(), b2x, b2y, b2z)
                                .setColor(red, green, blue, finalAlpha)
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