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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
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

            drawHearingCircle(poseStack, bufferSource, mob, hearingRange);

            if (fieldOfView > 0) {
                drawVisionCone(poseStack, bufferSource, mob, visionRange, fieldOfView);
            }

            poseStack.popPose();
        });

        bufferSource.endBatch();
    }

    private static void drawHearingCircle(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double radius) {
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

        float eyeY = (float)(mob.getY() + mob.getEyeHeight());
        float mobX = (float)mob.getX();
        float mobZ = (float)mob.getZ();
        float yaw = mob.yHeadRot;

        float r = 1.0f, g = 0.2f, b = 0.2f, a = 1.0f;

        float angleLeft = yaw - (float)fov / 2;
        float x1 = mobX + (float)(Math.sin(Math.toRadians(-angleLeft)) * visionRange);
        float z1 = mobZ + (float)(Math.cos(Math.toRadians(-angleLeft)) * visionRange);

        float angleRight = yaw + (float)fov / 2;
        float x2 = mobX + (float)(Math.sin(Math.toRadians(-angleRight)) * visionRange);
        float z2 = mobZ + (float)(Math.cos(Math.toRadians(-angleRight)) * visionRange);

        buffer.addVertex(matrix, mobX, eyeY, mobZ).setColor(r, g, b, a).setNormal(1, 1, 1);
        buffer.addVertex(matrix, x1, eyeY, z1).setColor(r, g, b, a).setNormal(1, 1, 1);

        buffer.addVertex(matrix, mobX, eyeY, mobZ).setColor(r, g, b, a).setNormal(1, 1, 1);
        buffer.addVertex(matrix, x2, eyeY, z2).setColor(r, g, b, a).setNormal(1, 1, 1);

        for (float i = angleLeft; i <= angleRight - 1; i+=2) {
            double arcAngle1 = Math.toRadians(-i);
            double arcAngle2 = Math.toRadians(-(i + 2));

            float arcX1 = mobX + (float)(Math.sin(arcAngle1) * visionRange);
            float arcZ1 = mobZ + (float)(Math.cos(arcAngle1) * visionRange);

            float arcX2 = mobX + (float)(Math.sin(arcAngle2) * visionRange);
            float arcZ2 = mobZ + (float)(Math.cos(arcAngle2) * visionRange);

            buffer.addVertex(matrix, arcX1, eyeY, arcZ1).setColor(r, g, b, 0.5f).setNormal(1, 1, 1);
            buffer.addVertex(matrix, arcX2, eyeY, arcZ2).setColor(r, g, b, 0.5f).setNormal(1, 1, 1);
        }
    }

}
