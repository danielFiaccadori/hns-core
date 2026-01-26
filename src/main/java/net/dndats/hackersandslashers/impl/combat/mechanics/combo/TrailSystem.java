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

    // --- A CURA PARA O SHADER: FRAME GUARD ---
    private static int currentRenderFrame = 0;
    private static final Map<Integer, Integer> lastRecordFrame = new ConcurrentHashMap<>();
    // -----------------------------------------

    public static final ResourceLocation TRAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_base.png");

    private static final long TRAIL_LIFETIME_MS = 80;
    private static final float TRAIL_FADE_IN_DURATION = 30.0f;
    private static final float TRAIL_START_DELAY = 90.0f;

    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int color) {
        int lastFrame = lastRecordFrame.getOrDefault(entityId, -1);

        if (lastFrame == currentRenderFrame) {
            return;
        }

        lastRecordFrame.put(entityId, currentRenderFrame);

        Deque<TrailPoint> points = entityTrails.computeIfAbsent(entityId, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        entityColors.put(entityId, color);

        if (points.isEmpty()) {
            entityStartTimes.put(entityId, now);
            points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
        } else {
            TrailPoint last = points.getFirst();
            float distSqr = last.tip().distanceSquared(tipWorldPos);

            if (distSqr > (0.05f * 0.05f)) {
                points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
            }
        }

        if (points.size() > 80) points.removeLast();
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

                // Mapeamento UV Global do segmento
                float uStartGlobal = (float) i / (float) totalPoints;
                float uEndGlobal = (float) (i + 1) / (float) totalPoints;

                for (int j = 0; j < subdivisions; j++) {
                    // T atual e T próximo (para fechar o quadrado)
                    float t = (float) j / subdivisions;
                    float tNext = (float) (j + 1) / subdivisions;

                    // --- CÁLCULO DOS 4 CANTOS DO QUADRADO ---

                    // Lado ESQUERDO (T atual)
                    Vector3f base1 = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), t);
                    Vector3f tip1 = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), t);

                    // Lado DIREITO (T próximo)
                    Vector3f base2 = catmullRom(p0.base(), p1.base(), p2.base(), p3.base(), tNext);
                    Vector3f tip2 = catmullRom(p0.tip(), p1.tip(), p2.tip(), p3.tip(), tNext);

                    // --- RELATIVO À CÂMERA ---
                    float b1x = base1.x - (float)cameraPos.x; float b1y = base1.y - (float)cameraPos.y; float b1z = base1.z - (float)cameraPos.z;
                    float tp1x = tip1.x - (float)cameraPos.x; float tp1y = tip1.y - (float)cameraPos.y; float tp1z = tip1.z - (float)cameraPos.z;

                    float b2x = base2.x - (float)cameraPos.x; float b2y = base2.y - (float)cameraPos.y; float b2z = base2.z - (float)cameraPos.z;
                    float tp2x = tip2.x - (float)cameraPos.x; float tp2y = tip2.y - (float)cameraPos.y; float tp2z = tip2.z - (float)cameraPos.z;

                    // --- INTERPOLAÇÃO DE UV E COR ---
                    float u1 = Mth.lerp(t, uStartGlobal, uEndGlobal);
                    float u2 = Mth.lerp(tNext, uStartGlobal, uEndGlobal);

                    float currentAge = Mth.lerp(t, age1, age2);
                    float fadeOut = 1.0f - (currentAge / TRAIL_LIFETIME_MS);
                    if (fadeOut < 0) fadeOut = 0;
                    float alpha = fadeOut * globalFadeIn;

                    // Para ficar suave, a cor do lado direito deveria ser interpolada também,
                    // mas para segmentos pequenos, usar o mesmo alpha ou interpolar levemente funciona.
                    // Vamos usar o mesmo alpha para o quad todo para evitar gradientes estranhos no shader.

                    // --- DESENHAR O QUAD (4 VÉRTICES) ---
                    // Ordem: Base1 -> Tip1 -> Tip2 -> Base2 (Sentido anti-horário ou horário, dependendo do Culling)
                    // Como estamos com NO_CULL, a ordem visual não quebra, mas a ordem lógica para texturas é importante.

                    // 1. Base Esquerda
                    consumer.addVertex(poseStack.last().pose(), b1x, b1y, b1z)
                            .setColor(red, green, blue, 0.0f) // Base transparente
                            .setUv(u1, 1.0f);

                    // 2. Ponta Esquerda
                    consumer.addVertex(poseStack.last().pose(), tp1x, tp1y, tp1z)
                            .setColor(red, green, blue, alpha)
                            .setUv(u1, 0.0f);

                    // 3. Ponta Direita
                    consumer.addVertex(poseStack.last().pose(), tp2x, tp2y, tp2z)
                            .setColor(red, green, blue, alpha)
                            .setUv(u2, 0.0f);

                    // 4. Base Direita
                    consumer.addVertex(poseStack.last().pose(), b2x, b2y, b2z)
                            .setColor(red, green, blue, 0.0f) // Base transparente
                            .setUv(u2, 1.0f);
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