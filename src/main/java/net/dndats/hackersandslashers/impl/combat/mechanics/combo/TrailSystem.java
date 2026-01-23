package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TrailSystem {

    private static final Map<Integer, Deque<TrailPoint>> entityTrails = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> entityStartTimes = new ConcurrentHashMap<>();

    private static final long TRAIL_LIFETIME_MS = 75;
    private static final float TRAIL_FADE_IN_DURATION = 60.0f;
    private static final float TRAIL_START_DELAY = 90.0f;

    private static final float MIN_DISTANCE_SQR = 0.2f * 0.2f;

    private static long currentSequenceStartTime = -1;

    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos) {
        Deque<TrailPoint> points = entityTrails.computeIfAbsent(entityId, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();

        if (points.isEmpty()) {
            entityStartTimes.put(entityId, now);
            points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
        } else {
            TrailPoint last = points.getFirst();
            float distSqr = last.tip().distanceSquared(tipWorldPos);

            if (distSqr > MIN_DISTANCE_SQR) {
                points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
            }
        }

        if (points.size() > 60) points.removeLast();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;

        var iterator = entityTrails.entrySet().iterator();

        while (iterator.hasNext()) {
            var entry = iterator.next();
            int entityId = entry.getKey();
            Deque<TrailPoint> points = entry.getValue();

            long now = System.currentTimeMillis();

            points.removeIf(p -> (now - p.timestamp()) > TRAIL_LIFETIME_MS);

            if (points.isEmpty()) {
                iterator.remove();
                entityStartTimes.remove(entityId);
                continue;
            }

            if (points.size() < 4) continue;

            Minecraft mc = Minecraft.getInstance();
            Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);

            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder buffer = tesselator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

            var pointList = new java.util.ArrayList<>(points);

            long startTime = entityStartTimes.getOrDefault(entityId, now);
            float timeSinceStart = (float) (now - startTime);
            float effectiveTime = timeSinceStart - TRAIL_START_DELAY;

            float globalFadeIn = Math.clamp(effectiveTime / TRAIL_FADE_IN_DURATION, 0.0f, 0.5f);

            int subdivisions = 5;

            for (int i = 0; i < pointList.size() - 3; i++) {
                TrailPoint p0 = pointList.get(i);
                TrailPoint p1 = pointList.get(i + 1);
                TrailPoint p2 = pointList.get(i + 2);
                TrailPoint p3 = pointList.get(i + 3);

                float age1 = now - p1.timestamp();
                float age2 = now - p2.timestamp();

                for (int j = 0; j <= subdivisions; j++) {
                    float t = (float) j / subdivisions;

                    Vector3f smoothBase = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                    Vector3f smoothTip = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                    float currentAge = Mth.lerp(t, age1, age2);
                    float fadeOut = 1.0f - (currentAge / TRAIL_LIFETIME_MS);
                    if (fadeOut < 0) fadeOut = 0;

                    float finalAlpha = fadeOut * globalFadeIn;

                    // Cor branca com alpha
                    buffer.addVertex(poseStack.last().pose(), smoothBase.x, smoothBase.y, smoothBase.z)
                            .setColor(0.0f, 1.0f, 1.0f, finalAlpha);

                    buffer.addVertex(poseStack.last().pose(), smoothTip.x, smoothTip.y, smoothTip.z)
                            .setColor(0.0f, 1.0f, 1.0f, finalAlpha);
                }
            }

            try {
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            } catch (Exception e) {
                FancyLogger.log(e);
            }

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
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
