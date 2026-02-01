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
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class TrailSystem {

    // --- NOVA ESTRUTURA: Lista de Instâncias por Entidade ---
    // Em vez de guardar só uma Deque, guardamos uma Lista de "TrailInstance"
    private static final Map<Integer, List<TrailInstance>> entityTrails = new ConcurrentHashMap<>();

    private static int currentRenderFrame = 0;
    private static final Map<Integer, Integer> lastRecordFrame = new ConcurrentHashMap<>();

    public static final ResourceLocation TRAIL_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/trail_base.png");

    private static final long TRAIL_LIFETIME_MS = 100;
    private static final float TRAIL_FADE_IN_DURATION = 20.0f;
    private static final float TRAIL_START_DELAY = 90.0f;

    private static final float MIN_DISTANCE_SQR = 0.4f * 0.4f;
    private static final float MAX_JUMP_DISTANCE_SQR = 2.0f * 2.0f;

    private static class TrailInstance {
        final Deque<TrailPoint> points = new ArrayDeque<>();
        final int color;
        final boolean isMirrored;
        final long startTime;

        public TrailInstance(int color, boolean isMirrored, long startTime) {
            this.color = color;
            this.isMirrored = isMirrored;
            this.startTime = startTime;
        }
    }

    public static void recordPoint(int entityId, Vector3f baseWorldPos, Vector3f tipWorldPos, int color, boolean isMirrored) {
        int lastFrame = lastRecordFrame.getOrDefault(entityId, -1);
        if (lastFrame == currentRenderFrame) {
            return;
        }
        lastRecordFrame.put(entityId, currentRenderFrame);

        List<TrailInstance> instances = entityTrails.computeIfAbsent(entityId, k -> new ArrayList<>());
        long now = System.currentTimeMillis();

        TrailInstance currentInstance = null;

        // Pega a última instância ativa (se houver)
        if (!instances.isEmpty()) {
            currentInstance = instances.get(instances.size() - 1);
        }

        boolean shouldStartNewTrail = false;

        if (currentInstance == null) {
            shouldStartNewTrail = true;
        } else {
            // CRITÉRIOS DE QUEBRA DE TRAIL (O Segredo do Combo) 🗡️

            // 1. Mudou o espelhamento? (Esquerda -> Direita)
            if (currentInstance.isMirrored != isMirrored) shouldStartNewTrail = true;

            // 2. Mudou a cor? (Normal -> Power Attack)
            if (currentInstance.color != color) shouldStartNewTrail = true;

            // 3. A trail antiga já morreu/está vazia?
            if (currentInstance.points.isEmpty()) shouldStartNewTrail = true;

            // 4. Distância absurda? (Teleporte da mão entre animações)
            if (!currentInstance.points.isEmpty()) {
                float jumpDist = currentInstance.points.getFirst().tip().distanceSquared(tipWorldPos);
                if (jumpDist > MAX_JUMP_DISTANCE_SQR) shouldStartNewTrail = true;
            }
        }

        // Se precisarmos quebrar, criamos uma nova instância
        if (shouldStartNewTrail) {
            currentInstance = new TrailInstance(color, isMirrored, now);
            instances.add(currentInstance);
        }

        // Adiciona o ponto na instância atual
        Deque<TrailPoint> points = currentInstance.points;
        if (points.isEmpty()) {
            points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
        } else {
            TrailPoint last = points.getFirst();
            float distSqr = last.tip().distanceSquared(tipWorldPos);

            if (distSqr > MIN_DISTANCE_SQR) {
                points.addFirst(new TrailPoint(baseWorldPos, tipWorldPos, now));
            }
        }

        // Limita o tamanho dessa trail específica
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

        // Itera sobre as Entidades
        var entityIterator = entityTrails.entrySet().iterator();
        while (entityIterator.hasNext()) {
            var entry = entityIterator.next();
            List<TrailInstance> instances = entry.getValue();

            // Itera sobre as Instâncias de Trail dessa entidade (usando índice reverso pra poder remover segura)
            for (int k = instances.size() - 1; k >= 0; k--) {
                TrailInstance instance = instances.get(k);
                Deque<TrailPoint> points = instance.points;

                // Propriedades FIXAS dessa instância (não mudam mais, mesmo que o player mude o ataque)
                int packedColor = instance.color;
                // isMirrored não é usado no V, mas pode ser útil se voltarmos a usar no U, mas por enquanto ignoramos no render

                float red = ((packedColor >> 16) & 0xFF) / 255.0f;
                float green = ((packedColor >> 8) & 0xFF) / 255.0f;
                float blue = (packedColor & 0xFF) / 255.0f;

                long now = System.currentTimeMillis();
                points.removeIf(p -> (now - p.timestamp()) > TRAIL_LIFETIME_MS);

                // Se a instância esvaziou, remove da lista
                if (points.isEmpty()) {
                    instances.remove(k);
                    continue;
                }

                // Catmull-Rom precisa de 4 pontos
                if (points.size() < 4) continue;

                var pointList = new java.util.ArrayList<>(points);
                int totalPoints = pointList.size();
                long startTime = instance.startTime; // Tempo que ESSA trail começou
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

                        // FIXO: Mão no 1.0, Ponta no 0.0 (sem inverter V)
                        float vBase = 1.0f;
                        float vTip  = 0.0f;

                        float currentAge = Mth.lerp(t, age1, age2);
                        float fadeOut = 1.2f - (currentAge / TRAIL_LIFETIME_MS);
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