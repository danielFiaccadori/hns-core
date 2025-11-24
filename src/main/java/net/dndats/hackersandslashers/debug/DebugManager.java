package net.dndats.hackersandslashers.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DebugManager {

    private static final Map<Integer, List<Integer>> MOB_TARGETS_CACHE = new ConcurrentHashMap<>();
    private static final List<DebugLine> ACTIVE_LINES = new ArrayList<>();

    private static int tickCounter = 0;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        tickCounter++;
        if (tickCounter >= 20) {
            DebugManager.cleanStaleEntries();
            tickCounter = 0;
        }

        updateDebugLines();
    }

    // Acts as a garbage collector for stale entries
    public static void cleanStaleEntries() {
        if (MOB_TARGETS_CACHE.isEmpty()) {
            return;
        }

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        MOB_TARGETS_CACHE.entrySet().removeIf(entry -> {
            Entity mob = level.getEntity(entry.getKey());
            return mob == null || !mob.isAlive();
        });
    }

    // Methods

    private static void updateDebugLines() {
        if (ACTIVE_LINES.isEmpty()) return;

        ACTIVE_LINES.removeIf(line -> {
            line.ticks--;
            return line.ticks <= 0;
        });
    }

    public static void addDebugLine(Vec3 start, Vec3 end, int lifetime) {
        ACTIVE_LINES.add(new DebugLine(start, end, lifetime));
    }

    private static class DebugLine {
        Vec3 start, end;
        int ticks;

        DebugLine(Vec3 s, Vec3 e, int t) {
            start = s; end = e; ticks = t;
        }
    }

    public static void updateMobTargets(int mobId, List<Integer> targetIds) {
        if (targetIds.isEmpty()) {
            MOB_TARGETS_CACHE.remove(mobId);
        } else {
            MOB_TARGETS_CACHE.put(mobId, targetIds);
        }
    }

    public static boolean isPlayerTargetForAnyMob(Player player) {
        if (player == null || !player.isAlive()) return false;

        for (List<Integer> targets : MOB_TARGETS_CACHE.values()) {
            if (targets.contains(player.getId())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPlayerTargetForMobType(Player player, EntityType<?> targetType) {
        if (player == null || !player.isAlive() || targetType == null) return false;

        for (Map.Entry<Integer, List<Integer>> entry : MOB_TARGETS_CACHE.entrySet()) {
            int mobId = entry.getKey();
            List<Integer> targetIds = entry.getValue();

            Entity entity = player.level().getEntity(mobId);
            if (entity instanceof LivingEntity living) {
                if (living.getType().equals(targetType) && targetIds.contains(player.getId())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static List<Integer> getTargetsForMob(int mobId) {
        return MOB_TARGETS_CACHE.getOrDefault(mobId, Collections.emptyList());
    }

    @SubscribeEvent
    public static void renderDebugThings(RenderLevelStageEvent event) {
        if (HackersAndSlashersClient.config.debug_mob_detection) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                Minecraft mc = Minecraft.getInstance();
                LocalPlayer player = mc.player;
                Level level = mc.level;
                if (player == null || level == null) return;

                PoseStack poseStack = event.getPoseStack();
                MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
                Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

                poseStack.pushPose();
                poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

                level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64)).forEach(mob -> {
                    if (mob.isAlive()) {
                        List<Integer> targetIds = DebugManager.getTargetsForMob(mob.getId());

                        double listeningRange = DatapackHelper.getMobListeningRange(mob);
                        double fieldOfView = targetIds.size() > 1 ? 360 : DatapackHelper.getMobFov(mob);
                        double visionRange = mob.isSleeping() ? 0 : DatapackHelper.getMobVisionRange(mob);

                        drawListeningRadius(poseStack, bufferSource, mob, listeningRange);

                        if (!targetIds.isEmpty()) {
                            drawThreatLines(poseStack, bufferSource, mob, targetIds);
                        }

                        if (fieldOfView > 0) {
                            drawVisionCone(poseStack, bufferSource, mob, visionRange, fieldOfView);
                        }
                    }
                });

                poseStack.popPose();

                BladeTracker.update(player, event.getPartialTick().getGameTimeDeltaPartialTick(true));
                drawDebugLines(poseStack, bufferSource, cameraPos);

                bufferSource.endBatch();
            }
        }
    }

    private static void drawDebugLines(PoseStack stack, MultiBufferSource buffers, Vec3 cam) {
        VertexConsumer v = buffers.getBuffer(RenderType.lines());
        Matrix4f m = stack.last().pose();

        for (DebugLine line : ACTIVE_LINES) {

            Vec3 s = line.start.subtract(cam);
            Vec3 e = line.end.subtract(cam);

            v.addVertex(m, (float)s.x, (float)s.y, (float)s.z)
                    .setColor(0f, 1f, 0f, 1f)
                    .setNormal(1,0,0);

            v.addVertex(m, (float)e.x, (float)e.y, (float)e.z)
                    .setColor(0f, 1f, 0f, 1f)
                    .setNormal(1,0,0);
        }
    }

    public static String getSightOverlay(double sightLevel) {
        int[] thresholds = {10, 20, 30, 40, 50, 60, 70, 80, 90};
        String basePath;

        basePath = "hackersandslashers:screens/legacy/alert_";

        for (int threshold : thresholds) {
            if (sightLevel <= threshold) {
                return basePath + threshold + ".png";
            }
        }

        return basePath + "90.png";
    }

    private static void drawThreatLines(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, List<Integer> targetIds) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        Vec3 startPoint = mob.position().add(0, mob.getEyeHeight(), 0);

        float r = 0f, g = 1f, b = 1f, a = 0.8f;

        for (int targetId : targetIds) {
            Entity targetEntity = mob.level().getEntity(targetId);

            if (targetEntity != null) {
                Vec3 endPoint = targetEntity.position().add(0, targetEntity.getBbHeight() / 2.0, 0);

                buffer.addVertex(matrix, (float)startPoint.x, (float)startPoint.y, (float)startPoint.z).setColor(r, g, b, a).setNormal(1, 1, 1);
                buffer.addVertex(matrix, (float)endPoint.x, (float)endPoint.y, (float)endPoint.z).setColor(r, g, b, a).setNormal(1, 1, 1);
            }
        }
    }

    private static void drawListeningRadius(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double radius) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());

        Matrix4f matrix = poseStack.last().pose();

        float r = 1.0f, g = 1.0f, b = 0.0f, a = 0.1f;

        for (int i = 0; i < 360; i++) {
            double angle1 = Math.toRadians(i);
            double angle2 = Math.toRadians(i + 1);

            double x1 = mob.getX() + Math.cos(angle1) * radius;
            double z1 = mob.getZ() + Math.sin(angle1) * radius;

            double x2 = mob.getX() + Math.cos(angle2) * radius;
            double z2 = mob.getZ() + Math.sin(angle2) * radius;

            buffer.addVertex(matrix, (float)x1, (float)mob.getY(), (float)z1).setColor(r, g, b, a).setNormal(1, 1, 1);
            buffer.addVertex(matrix, (float)x2, (float)mob.getY(), (float)z2).setColor(r, g, b, a).setNormal(1, 1, 1);
        }
    }

    public static void drawTextureBillboard(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, ResourceLocation texturePath, float size, float alpha) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityTranslucent(texturePath));
        Matrix4f matrix = poseStack.last().pose();

        float r = 1.0f, g = 1.0f, b = 1.0f;

        float halfSize = size / 2.0f;
        int packedLight = LightTexture.FULL_BRIGHT;

        buffer.addVertex(matrix, -halfSize, halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(0, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, -halfSize, -halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, halfSize, -halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(1, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);

        buffer.addVertex(matrix, halfSize, halfSize, 0)
                .setColor(r, g, b, alpha)
                .setUv(1, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(0, 1, 0);
    }

    private static void drawInfoText(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        List<Component> infoLines = new ArrayList<>();

        poseStack.mulPose(mc.gameRenderer.getMainCamera().rotation());
        poseStack.scale(0.015f, -0.015f, 0.015f);

        Matrix4f matrix = poseStack.last().pose();

        int yOffset = 0;
        for (Component line : infoLines) {
            float xOffset = -font.width(line) / 2.0f;
            font.drawInBatch(line, xOffset, yOffset,
                    0xFFFFFFFF,
                    false,
                    matrix, bufferSource,
                    Font.DisplayMode.SEE_THROUGH,
                    0,
                    15728880);
            yOffset += 10;
        }
    }

    private static void drawVisionCone(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double visionRange, double fov) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        Vec3 eyePos = new Vec3(mob.getX(), mob.getY() + mob.getEyeHeight(), mob.getZ());

        float yaw = mob.yHeadRot;

        float r = 1.0f, g = 0.2f, b = 0.2f, a = 0.75f;

        float angleLeft = yaw - (float)fov / 2;
        float x1_theoretical = (float)(eyePos.x + Math.sin(Math.toRadians(-angleLeft)) * visionRange);
        float z1_theoretical = (float)(eyePos.z + Math.cos(Math.toRadians(-angleLeft)) * visionRange);
        Vec3 endPointLeft = new Vec3(x1_theoretical, eyePos.y, z1_theoretical);

        Vec3 finalPointLeft = raycastToPoint(mob, eyePos, endPointLeft);

        buffer.addVertex(matrix, (float)eyePos.x, (float)eyePos.y, (float)eyePos.z).setColor(r, g, b, a).setNormal(1, 1, 1);
        buffer.addVertex(matrix, (float)finalPointLeft.x, (float)finalPointLeft.y, (float)finalPointLeft.z).setColor(r, g, b, a).setNormal(1, 1, 1);


        float angleRight = yaw + (float)fov / 2;
        float x2_theoretical = (float)(eyePos.x + Math.sin(Math.toRadians(-angleRight)) * visionRange);
        float z2_theoretical = (float)(eyePos.z + Math.cos(Math.toRadians(-angleRight)) * visionRange);
        Vec3 endPointRight = new Vec3(x2_theoretical, eyePos.y, z2_theoretical);

        Vec3 finalPointRight = raycastToPoint(mob, eyePos, endPointRight);

        buffer.addVertex(matrix, (float)eyePos.x, (float)eyePos.y, (float)eyePos.z).setColor(r, g, b, a).setNormal(1, 1, 1);
        buffer.addVertex(matrix, (float)finalPointRight.x, (float)finalPointRight.y, (float)finalPointRight.z).setColor(r, g, b, a).setNormal(1, 1, 1);


        Vec3 lastArcPoint = finalPointLeft;
        for (float i = angleLeft + 2; i <= angleRight; i += 2) {
            float arcX_theoretical = (float)(eyePos.x + Math.sin(Math.toRadians(-i)) * visionRange);
            float arcZ_theoretical = (float)(eyePos.z + Math.cos(Math.toRadians(-i)) * visionRange);
            Vec3 currentArcEndPoint = new Vec3(arcX_theoretical, eyePos.y, arcZ_theoretical);

            Vec3 currentFinalArcPoint = raycastToPoint(mob, eyePos, currentArcEndPoint);

            buffer.addVertex(matrix, (float)lastArcPoint.x, (float)lastArcPoint.y, (float)lastArcPoint.z).setColor(r, g, b, a).setNormal(1, 1, 1);
            buffer.addVertex(matrix, (float)currentFinalArcPoint.x, (float)currentFinalArcPoint.y, (float)currentFinalArcPoint.z).setColor(r, g, b, a).setNormal(1, 1, 1);

            lastArcPoint = currentFinalArcPoint;
        }
    }

    private static Vec3 raycastToPoint(Mob sourceEntity, Vec3 startPos, Vec3 endPos) {
        ClipContext context = new ClipContext(
                startPos,
                endPos,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                sourceEntity
        );
        return sourceEntity.level().clip(context).getLocation();
    }

}
