package net.dndats.hackersandslashers.client.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class HealthIndicatorRenderer {

    private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar.png");

    private static final Map<Integer, BarData> barDataMap = new ConcurrentHashMap<>();

    private static final float BAR_WIDTH_PIXELS = 40f;
    private static final float BAR_HEIGHT_PIXELS = 2f;
    private static final long HIDE_DELAY_MS = 6000;
    private static final float SHAKE_THRESHOLD_PERCENT = 0.2f;

    private static class BarData {
        float ghostHealth;
        long lastHitTime;
        float shakeAmplitude;

        public BarData(float health) {
            this.ghostHealth = health;
            this.lastHitTime = System.currentTimeMillis();
            this.shakeAmplitude = 0;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        mc.level.entitiesForRendering().forEach(e -> {
            if (e instanceof LivingEntity living) {
                if (e == mc.player) return;
                if (!shouldShowBar(living)) return;

                if (cameraPos.distanceToSqr(e.position()) > 20 * 20) return;

                float currentHealth = living.getHealth();
                float maxHealth = living.getMaxHealth();

                BarData data = barDataMap.computeIfAbsent(living.getId(), k -> new BarData(currentHealth));

                if (currentHealth < data.ghostHealth) {
                    data.lastHitTime = System.currentTimeMillis();
                    float damageTaken = data.ghostHealth - currentHealth;
                    if ((damageTaken / maxHealth) >= SHAKE_THRESHOLD_PERCENT) {
                        data.shakeAmplitude = 2.0f;
                    }
                } else if (currentHealth > data.ghostHealth) {
                    data.ghostHealth = currentHealth;
                }

                boolean isFullLife = currentHealth >= maxHealth;
                long timeSinceHit = System.currentTimeMillis() - data.lastHitTime;

                if (isFullLife && timeSinceHit > HIDE_DELAY_MS) {
                    barDataMap.remove(living.getId());
                    return;
                }

                if (Math.abs(data.ghostHealth - currentHealth) < 0.1f) {
                    data.ghostHealth = currentHealth;
                } else {
                    data.ghostHealth = Mth.lerp(0.1f, data.ghostHealth, currentHealth);
                }

                if (data.shakeAmplitude > 0) {
                    data.shakeAmplitude -= 0.1f;
                    if (data.shakeAmplitude < 0) data.shakeAmplitude = 0;
                }

                renderSingleBar(poseStack, bufferSource, cameraPos, living, partialTick, currentHealth, maxHealth, data);
            }
        });
    }

    private static void renderSingleBar(PoseStack poseStack, MultiBufferSource buffer, Vec3 cameraPos, LivingEntity entity, float partialTick, float health, float maxHealth, BarData data) {
        poseStack.pushPose();

        // 1. Posição
        double x = Mth.lerp(partialTick, entity.xo, entity.getX());
        double y = Mth.lerp(partialTick, entity.yo, entity.getY());
        double z = Mth.lerp(partialTick, entity.zo, entity.getZ());

        poseStack.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
        poseStack.translate(0, entity.getBbHeight() + 0.5f, 0);

        // 2. Billboard
        Quaternionf cameraRot = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        poseStack.mulPose(cameraRot);

        // 3. Shake
        if (data.shakeAmplitude > 0) {
            float shakeX = (entity.getRandom().nextFloat() - 0.5f) * data.shakeAmplitude * 0.1f;
            float shakeY = (entity.getRandom().nextFloat() - 0.5f) * data.shakeAmplitude * 0.1f;
            poseStack.translate(shakeX, shakeY, 0);
        }

        // 4. Escala e Centralização
        float scale = 0.025f;
        poseStack.scale(scale, scale, scale);
        poseStack.scale(1.0f, -1.0f, 1.0f);

        float w = BAR_WIDTH_PIXELS;
        float h = BAR_HEIGHT_PIXELS;
        poseStack.translate(-w / 2, 0, 0);

        // 5. Cálculos
        float healthPct = Mth.clamp(health / maxHealth, 0f, 1f);
        float ghostPct = Mth.clamp(data.ghostHealth / maxHealth, 0f, 1f);
        float healthW = w * healthPct;
        float ghostW = w * ghostPct;

        // --- MUDANÇA PRINCIPAL AQUI ---
        // Usamos entityCutoutNoCull. Shaders AMAM isso.
        // Ele trata a barra como uma parte do corpo do mob.
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEXTURE));

        // Se você quiser que a barra brilhe no escuro, mantemos o Light alto.
        // Se quiser que ela fique na sombra, mudamos para light dinâmica.
        // Vou manter acesa (0xF000F0) pra parecer UI.

        Matrix4f matrix = poseStack.last().pose();

        // Camada 1: Fundo (Preto)
        drawSolidRect(consumer, matrix, 0, 0, w, h, 0xFF000000);

        // Camada 2: Barra Fantasma
        if (ghostW > 0) {
            drawSolidRect(consumer, matrix, 0, 0, ghostW, h, 0xFFFFFFFF);
        }

        // Camada 3: Barra de Vida
        if (healthW > 0) {
            drawSolidRect(consumer, matrix, 0, 0, healthW, h, 0xFFD12A2A);
        }

        poseStack.popPose();
    }

    private static void drawSolidRect(VertexConsumer consumer, Matrix4f matrix, float x, float y, float width, float height, int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = ((color >> 24) & 0xFF) / 255f;

        int overlay = OverlayTexture.NO_OVERLAY;
        int light = 0xF000F0;

        consumer.addVertex(matrix, x, y + height, 0).setColor(r, g, b, a).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x + width, y + height, 0).setColor(r, g, b, a).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x + width, y, 0).setColor(r, g, b, a).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x, y, 0).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
    }

    private static boolean shouldShowBar(LivingEntity entity) {
        if (entity instanceof WitherBoss || entity instanceof EnderDragon) return false;
        if (entity.getTags().contains("boss")) return false;
        return entity instanceof Enemy || entity instanceof Player;
    }
}