package net.dndats.hackersandslashers.client.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.mojang.math.Axis.ZP;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DamageIndicatorRenderer {

    private static final List<DamageNumber> indicators = new ArrayList<>();
    private static final ResourceLocation CRIT_ICON = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/crit.png");

    // Configs
    private static final float FLOAT_SPEED = 0.04f;
    private static final long LIFETIME_DEFAULT_MS = 500;
    private static final long LIFETIME_CRIT_MS = 800;

    public static class DamageNumber {
        float damage;
        boolean isCrit;
        Vec3 pos;
        long spawnTime;

        double motionX;
        double motionY;
        double motionZ;

        public DamageNumber(float damage, boolean isCrit, Vec3 pos) {
            this.damage = damage;
            this.isCrit = isCrit;
            this.pos = pos;
            this.spawnTime = System.currentTimeMillis();

            this.motionX = (Math.random() - 0.5) * 0.02;
            this.motionY = FLOAT_SPEED + (Math.random() * 0.02);
            this.motionZ = (Math.random() - 0.5) * 0.02;
        }
    }

    public static void addIndicator(float damage, boolean isCrit, Vec3 pos) {
        indicators.add(new DamageNumber(damage, isCrit, pos));
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!ClientConfig.ENABLE_DAMAGE_NUMBERS.get()) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (indicators.isEmpty()) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        Font font = mc.font;

        long now = System.currentTimeMillis();

        boolean hasActiveCritDistortion = false;
        for (DamageNumber ind : indicators) {
            if (ind.isCrit && (now - ind.spawnTime) < 500) {
                hasActiveCritDistortion = true;
                break;
            }
        }
        if (hasActiveCritDistortion) {
            DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
        }

        Iterator<DamageNumber> iterator = indicators.iterator();
        while (iterator.hasNext()) {
            DamageNumber indicator = iterator.next();

            long maxLifetime = indicator.isCrit ? LIFETIME_CRIT_MS : LIFETIME_DEFAULT_MS;
            long age = now - indicator.spawnTime;
            if (age > maxLifetime) {
                iterator.remove();
                continue;
            }

            double timeFactor = age / 50.0;
            double currentX = indicator.pos.x + (indicator.motionX * timeFactor);
            double currentY = indicator.pos.y + (indicator.motionY * timeFactor);
            double currentZ = indicator.pos.z + (indicator.motionZ * timeFactor);

            poseStack.pushPose();

            poseStack.translate(currentX - cameraPos.x, currentY - cameraPos.y, currentZ - cameraPos.z);

            Quaternionf cameraRot = mc.getEntityRenderDispatcher().cameraOrientation();
            poseStack.mulPose(cameraRot);

            double distSq = cameraPos.distanceToSqr(currentX, currentY, currentZ);
            float finalScale = getFinalScale(distSq, indicator, age);

            poseStack.mulPose(ZP.rotationDegrees(180.0f));
            poseStack.scale(-finalScale, finalScale, finalScale);

            String text = String.format(indicator.damage % 1.0 == 0 ? "%.0f" : "%.1f", indicator.damage);

            int critColorValue = ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get();
            int defaultColorValue = ClientConfig.DAMAGE_FLASH_DEFAULT.get();

            int colorRGB = indicator.isCrit ? critColorValue : defaultColorValue;

            int alpha = 255;
            long fadeDuration = indicator.isCrit ? 300 : 200;
            if (age > (maxLifetime - fadeDuration)) {
                float fadePct = 1.0f - ((float)(age - (maxLifetime - fadeDuration)) / (float)fadeDuration);
                alpha = (int) (255 * fadePct);
                if (alpha < 10) alpha = 10;
            }

            int finalColor = (alpha << 24) | (colorRGB & 0x00FFFFFF);
            int light = 0xF000F0;

            Component component = Component.literal(text);
            float textWidth = font.width(component);

            float iconSize = 10.0f;
            float padding = 2.0f;
            float iconWidth = iconSize;

            if (indicator.isCrit) {
                float stretchDuration = 300.0f;
                if (age < stretchDuration) {
                    float progress = age / stretchDuration;
                    // Ease-Out Cubic curve (starts fast, smoothly brakes)
                    float easeOut = 1.0f - (float) Math.pow(1.0f - progress, 3);
                    float startWidth = iconSize * 10.0f; 
                    iconWidth = startWidth + (iconSize - startWidth) * easeOut;
                }
            }

            float totalWidth = textWidth;
            if (indicator.isCrit) {
                totalWidth += padding + iconWidth;
            }

            float startX = -totalWidth / 2.0f;

            Matrix4f matrix = poseStack.last().pose();

            if (indicator.isCrit) {
                float iconX = startX;
                float iconY = -1.25f;

                // 1. IMPACT CHROMATIC DISTORTION LAYER (Shockwave heat refraction + wide chromatic split)
                // Lingers smoothly until 500ms (after the 300ms un-stretch has finished)
                float distDuration = 500.0f;
                if (age < distDuration) {
                    float distProgress = age / distDuration;
                    float distLife = 1.0f - distProgress;
                    float distIntensity = (float) Math.pow(distLife, 1.2);

                    // Much wider than the icon at the start, smoothly shrinking as it dissolves
                    float distPadX = (iconWidth * 0.60f + 16.0f) * (0.35f + 0.65f * distIntensity);
                    float distPadY = (iconSize * 1.60f + 8.0f) * (0.35f + 0.65f * distIntensity);
                    float distX = iconX - distPadX;
                    float distY = iconY - distPadY;
                    float distW = iconWidth + distPadX * 2.0f;
                    float distH = iconSize + distPadY * 2.0f;

                    if (DistortionFrameBufferHelper.isExternalShaderPackActive()) {
                        VertexConsumer distConsumer = DistortionDirectMeshHelper.createCritRecordingConsumer(CRIT_ICON, distIntensity);
                        drawEntityQuad(distConsumer, matrix, distX, distY, distW, distH, 0xFFFFFF, alpha, light);
                    } else {
                        RenderType distRenderType = ModRenderTypes.getCritDistortionRenderType(CRIT_ICON, distIntensity);
                        VertexConsumer distConsumer = bufferSource.getBuffer(distRenderType);
                        drawEntityQuad(distConsumer, matrix, distX, distY, distW, distH, 0xFFFFFF, alpha, light);
                        bufferSource.endBatch(distRenderType);
                    }
                }

                // 2. FOREGROUND ICON LAYER (Original bright crit skull on top)
                VertexConsumer iconConsumer = bufferSource.getBuffer(RenderType.textSeeThrough(CRIT_ICON));
                drawTexture(iconConsumer, matrix, iconX, iconY, iconWidth, iconSize, colorRGB, alpha, light);
            }

            float textX = startX;
            if (indicator.isCrit) {
                textX += iconWidth + padding;
            }

            font.drawInBatch(
                    component,
                    textX,
                    0,
                    finalColor,
                    false,
                    matrix,
                    bufferSource,
                    Font.DisplayMode.SEE_THROUGH,
                    0,
                    light
            );

            if (indicator.isCrit) {
                poseStack.translate(0, 0, -0.01f);
            }

            poseStack.popPose();
        }

        bufferSource.endBatch();
    }

    private static float getFinalScale(double distSq, DamageNumber indicator, long age) {
        float distance = (float) Math.sqrt(distSq);
        float fixedSizeFactor = 0.005f;

        // Fator de escala baseado no dano (Damage Scaling)
        float maxDamageThreshold = 50.0f; // Dano máximo para atingir a escala máxima
        float clampedDamage = Math.min(indicator.damage, maxDamageThreshold);
        float damagePct = clampedDamage / maxDamageThreshold; // Vai de 0.0 até 1.0

        // Multiplicador de tamanho: varia de 0.8x (dano zero/baixo) até 1.8x (dano máximo)
        float minScale = 0.8f;
        float maxScale = 1.8f;
        float damageScaleMult = minScale + (maxScale - minScale) * damagePct;

        // Críticos são naturalmente 50% maiores na base
        float critMult = indicator.isCrit ? 1.5f : 1.0f;

        float baseScale = critMult * damageScaleMult * fixedSizeFactor * distance;
        baseScale = Math.max(baseScale, 0.01f);

        // Curva de "pop-in" mais rápida (cresce em 50ms para podermos ver o resto dos efeitos)
        float popDuration = indicator.isCrit ? 80.0f : 50.0f;
        float popScale = Math.min(1.0f, age / popDuration);

        // Se for um "porradão" e for crítico, damos um overshoot para impacto extra
        if (indicator.isCrit && damagePct > 0.8f) {
            float overshootDuration = 250.0f;
            if (age < overshootDuration) {
                float progress = age / overshootDuration;
                float easeOutProgress = 1.0f - (1.0f - progress) * (1.0f - progress);
                // Dá um bônus de tamanho que cai de 0.4x até 0
                float extraScale = 0.4f * (1.0f - easeOutProgress);
                popScale += extraScale;
            }
        }

        return baseScale * popScale;
    }

    private static void drawTexture(VertexConsumer consumer, Matrix4f matrix, float x, float y, float w, float h, int color, int alpha, int light) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = alpha / 255f;

        consumer.addVertex(matrix, x, y + h, 0).setColor(r, g, b, a).setUv(0, 1).setLight(light);
        consumer.addVertex(matrix, x + w, y + h, 0).setColor(r, g, b, a).setUv(1, 1).setLight(light);
        consumer.addVertex(matrix, x + w, y, 0).setColor(r, g, b, a).setUv(1, 0).setLight(light);
        consumer.addVertex(matrix, x, y, 0).setColor(r, g, b, a).setUv(0, 0).setLight(light);
    }

    private static void drawEntityQuad(VertexConsumer consumer, Matrix4f matrix, float x, float y, float w, float h, int color, int alpha, int light) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = alpha / 255f;

        consumer.addVertex(matrix, x, y + h, 0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        consumer.addVertex(matrix, x + w, y + h, 0).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        consumer.addVertex(matrix, x + w, y, 0).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        consumer.addVertex(matrix, x, y, 0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
    }
}