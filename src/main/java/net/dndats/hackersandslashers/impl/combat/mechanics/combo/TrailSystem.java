package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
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
    private static final Map<Integer, Integer> entityColors = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> entityStartTimes = new ConcurrentHashMap<>();

    private static final ResourceLocation TRAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_base.png");

    private static final long TRAIL_LIFETIME_MS = 85;
    private static final float TRAIL_FADE_IN_DURATION = 60.0f;
    private static final float TRAIL_START_DELAY = 90.0f;

    private static final float MIN_DISTANCE_SQR = 0.2f * 0.2f;

    private static long currentSequenceStartTime = -1;

    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int color) {
        Deque<TrailPoint> points = entityTrails.computeIfAbsent(entityId, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        entityColors.put(entityId, color);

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

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);

        var iterator = entityTrails.entrySet().iterator();

        while (iterator.hasNext()) {
            var entry = iterator.next();
            int entityId = entry.getKey();
            Deque<TrailPoint> points = entry.getValue();

            int packedColor = entityColors.getOrDefault(entityId, 0xFFFFFFFF);

            float red = ((packedColor >> 16) & 0xFF) / 255.0f;
            float green = ((packedColor >> 8) & 0xFF) / 255.0f;
            float blue = (packedColor & 0xFF) / 255.0f;

            long now = System.currentTimeMillis();
            points.removeIf(p -> (now - p.timestamp()) > TRAIL_LIFETIME_MS);

            if (points.isEmpty()) {
                iterator.remove();
                entityStartTimes.remove(entityId);
                continue;
            }

            if (points.size() < 4) continue;

            RenderSystem.setShaderTexture(0, TRAIL_TEXTURE);

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);

            Minecraft mc = Minecraft.getInstance();

            Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            Tesselator tesselator = Tesselator.getInstance();

            BufferBuilder buffer = tesselator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);

            var pointList = new java.util.ArrayList<>(points);
            int totalPoints = pointList.size();

            long startTime = entityStartTimes.getOrDefault(entityId, now);
            float timeSinceStart = (float) (now - startTime);
            float effectiveTime = timeSinceStart - TRAIL_START_DELAY;

            float globalFadeIn = Math.clamp(effectiveTime / TRAIL_FADE_IN_DURATION, 0.0f, 1.0f);

            int subdivisions = 5;

            for (int i = 0; i < pointList.size() - 3; i++) {
                TrailPoint p0 = pointList.get(i);
                TrailPoint p1 = pointList.get(i + 1);
                TrailPoint p2 = pointList.get(i + 2);
                TrailPoint p3 = pointList.get(i + 3);

                float age1 = now - p1.timestamp();
                float age2 = now - p2.timestamp();

                float uStart = (float) i / (float) totalPoints;
                float uEnd = (float) (i + 1) / (float) totalPoints;

                for (int j = 0; j <= subdivisions; j++) {
                    float t = (float) j / subdivisions;

                    Vector3f smoothBase = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                    Vector3f smoothTip = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                    float currentU = Mth.lerp(t, uStart, uEnd);
                    float vBase = 1.0f;
                    float vTip = 0.0f;

                    float currentAge = Mth.lerp(t, age1, age2);
                    float fadeOut = 1.0f - (currentAge / TRAIL_LIFETIME_MS);
                    if (fadeOut < 0) fadeOut = 0;

                    float finalAlpha = fadeOut * globalFadeIn;

                    buffer.addVertex(poseStack.last().pose(), smoothBase.x, smoothBase.y, smoothBase.z)
                            .setUv(currentU, vBase)
                            .setColor(red, green, blue, finalAlpha);

                    buffer.addVertex(poseStack.last().pose(), smoothTip.x, smoothTip.y, smoothTip.z)
                            .setUv(currentU, vTip)
                            .setColor(red, green, blue, 0.0f);
                }
            }

            try {
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            } catch (Exception e) {
                FancyLogger.log(e);
            }

            poseStack.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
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
