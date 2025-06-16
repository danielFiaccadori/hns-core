package net.dndats.hackersandslashers.handlers;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverride;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.impl.tooltips.TooltipBuilder;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    /**
     * Handles all events related to the client
     */

    @SubscribeEvent
    public static void changesItemTooltip(ItemTooltipEvent event) {
        TooltipBuilder.buildTooltip(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        Overlay.renderDetectionOverlay(event);
        Overlay.renderCooldownOverlay(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().player == null || !HackersAndSlashers.serverConfig.enable_stealth_system) return;
        if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.CROSSHAIR) {
            if (Minecraft.getInstance().player.isCrouching() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                if (event.getName() == VanillaGuiLayers.CROSSHAIR) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void renderCameraShake(ViewportEvent.ComputeCameraAngles event) {
        CameraShake.computeCameraAngles(event);
    }

    @SubscribeEvent
    public static void renderDetectionRanges(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();

        if (!mc.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
            return;
        }

        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

        level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64)).forEach(mob -> {

            ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

            int visionRange = DatapackHelper.getMobVisionRange(mob);
            int hearingRange = DatapackHelper.getMobListeningRange(mob);
            double fieldOfView = DatapackHelper.getMobFov(mob);

            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            drawListeningRadius(poseStack, bufferSource, mob, hearingRange);

            if (fieldOfView > 0) {
                drawVisionCone(poseStack, bufferSource, mob, visionRange, fieldOfView);
            }

            poseStack.popPose();
        });

        bufferSource.endBatch();
    }

    private static void drawListeningRadius(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double radius) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());

        Matrix4f matrix = poseStack.last().pose();

        float r = 1.0f, g = 1.0f, b = 0.0f, a = 1.0f;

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

    private static void drawVisionCone(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double visionRange, double fov) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        Vec3 eyePos = new Vec3(mob.getX(), mob.getY() + mob.getEyeHeight(), mob.getZ());

        float yaw = mob.yHeadRot;

        float r = 1.0f, g = 0.2f, b = 0.2f, a = 1.0f;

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

            buffer.addVertex(matrix, (float)lastArcPoint.x, (float)lastArcPoint.y, (float)lastArcPoint.z).setColor(r, g, b, 0.5f).setNormal(1, 1, 1);
            buffer.addVertex(matrix, (float)currentFinalArcPoint.x, (float)currentFinalArcPoint.y, (float)currentFinalArcPoint.z).setColor(r, g, b, 0.5f).setNormal(1, 1, 1);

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
