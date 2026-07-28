package net.dndats.hackersandslashers.client.viewport;
import net.dndats.hackersandslashers.config.ClientConfig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
    private static final long LIFETIME_MS = 800;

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
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (indicators.isEmpty()) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        Font font = mc.font;

        long now = System.currentTimeMillis();

        Iterator<DamageNumber> iterator = indicators.iterator();
        while (iterator.hasNext()) {
            DamageNumber indicator = iterator.next();

            long age = now - indicator.spawnTime;
            if (age > LIFETIME_MS) {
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
            if (age > (LIFETIME_MS - 300)) {
                float fadePct = 1.0f - ((float)(age - (LIFETIME_MS - 300)) / 300f);
                alpha = (int) (255 * fadePct);
                if (alpha < 10) alpha = 10;
            }

            int finalColor = (alpha << 24) | (colorRGB & 0x00FFFFFF);
            int light = 0xF000F0;

            Component component = Component.literal(text);
            float textWidth = font.width(component);

            float iconSize = 10.0f;
            float padding = 2.0f;

            float totalWidth = textWidth;
            if (indicator.isCrit) {
                totalWidth += padding + iconSize;
            }

            float startX = -totalWidth / 2.0f;

            Matrix4f matrix = poseStack.last().pose();

            if (indicator.isCrit) {
                VertexConsumer iconConsumer = bufferSource.getBuffer(RenderType.textSeeThrough(CRIT_ICON));

                float iconX = startX;
                float iconY = -1.25f;

                drawTexture(iconConsumer, matrix, iconX, iconY, iconSize, iconSize, colorRGB, alpha, light);
            }

            float textX = startX;
            if (indicator.isCrit) {
                textX += iconSize + padding;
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
        float baseScale = (indicator.isCrit ? 1.5f : 0.8f) * fixedSizeFactor * distance;
        baseScale = Math.max(baseScale, 0.01f);
        float popScale = Math.min(1.0f, age / 150.0f);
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
}