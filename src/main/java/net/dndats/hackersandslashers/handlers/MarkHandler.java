package net.dndats.hackersandslashers.handlers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.impl.tooltips.TooltipElement;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class MarkHandler {

    @SubscribeEvent
    public static void handleCleanupExpiredTargets(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) return;

        MarkedTargetsManager.cleanupExpiredTargets();
    }

    @SubscribeEvent
    public static void handleSpyglassPress(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) return;

        if (player.isScoping()) {
            Optional<Entity> targetedEntity = performExtendedRaycast(player);

            targetedEntity.ifPresent(entity -> {
                if (entity instanceof LivingEntity target && !MarkedTargetsManager.isMarked(target)) {
                    MarkedTargetsManager.addMarkedTarget(target, 30 * 20);
                    if (player.level().isClientSide()) {
                        player.level().playLocalSound(
                                player.getX(), player.getY(), player.getZ(),
                                SoundEvents.UI_BUTTON_CLICK.value(),
                                player.getSoundSource(), 0.25f, 2f, false
                        );
                    }
                    event.setCanceled(true);
                }
            });
        }
    }

    private static final double MARKING_RANGE = 100.0;

    @SubscribeEvent
    public static void renderElements(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            Player player = mc.player;
            Level level = mc.level;
            if (player == null || level == null) return;

            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            Optional<Entity> pointedEntity = performExtendedRaycast(player);

            level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64)).forEach(mob -> {
                if (mob.isAlive()) {
                    List<Integer> targetIds = MarkedTargetsManager.getActiveMarkedTargets();
                    if (targetIds.contains(mob.getId())) {
//                        drawStackedVisionCone(poseStack, bufferSource, mob,
//                                DatapackHelper.getMobVisionRange(mob),
//                                DatapackHelper.getMobFov(mob),
//                                10);
                        if (pointedEntity.isPresent() && pointedEntity.get() == mob) {
                            drawInfoBox(poseStack, bufferSource, mob);
                        }
                    }
                }
            });

            poseStack.popPose();
            bufferSource.endBatch();
        }
    }

    private static void drawInfoBox(PoseStack poseStack, MultiBufferSource bufferSource, Mob mob) {
        List<TooltipElement> elements = buildStealthModifierElements(mob);
        if (elements.isEmpty()) return;

        Font font = Minecraft.getInstance().font;

        int boxWidth = 0;
        float textScale = 0.75f;
        for (TooltipElement element : elements) {
            if (element instanceof TooltipElement.TextElement txt) {
                boxWidth += (int)(font.width(txt.text()) * textScale);
            }
            boxWidth += 1;
        }
        boxWidth -= 1;
        int boxHeight = 10;

        poseStack.pushPose();
        poseStack.translate(mob.getX(), mob.getY() + mob.getBbHeight() + 0.5, mob.getZ());
        poseStack.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());

        poseStack.scale(0.025f, -0.025f, 0.025f);

        Matrix4f matrix = poseStack.last().pose();

        VertexConsumer backgroundBuffer = bufferSource.getBuffer(ModRenderTypes.inWorldUiPanel);

        backgroundBuffer.addVertex(matrix, -boxWidth / 2.0f - 2, -2, 0).setColor(0, 0, 0, 0);
        backgroundBuffer.addVertex(matrix, -boxWidth / 2.0f - 2, boxHeight, 0).setColor(0, 0, 0, 0);
        backgroundBuffer.addVertex(matrix, boxWidth / 2.0f + 2, boxHeight, 0).setColor(0, 0, 0, 0);
        backgroundBuffer.addVertex(matrix, boxWidth / 2.0f + 2, -2, 0).setColor(0, 0, 0, 0);

        float currentX = -boxWidth / 2.0f;
        for (TooltipElement element : elements) {
            if (element instanceof TooltipElement.TextElement txt) {
                Component textToRender = txt.text();
                float textWidth = font.width(textToRender) * textScale;

                poseStack.pushPose();
                poseStack.translate(currentX, 0, 0);
                poseStack.scale(textScale, textScale, 1.0f);

                font.drawInBatch(textToRender,
                        0, 0,
                        0xFFFFFFFF,
                        false,
                        poseStack.last().pose(),
                        bufferSource, Font.DisplayMode.SEE_THROUGH,
                        0, 15728880);

                poseStack.popPose();
                currentX += textWidth + 1;
            }
        }

        poseStack.popPose();
    }

    private static List<TooltipElement> buildStealthModifierElements(Mob mob) {
        List<String> modifiers = DatapackHelper.getModifiers(mob);
        if (modifiers.isEmpty()) return Collections.emptyList();

        List<TooltipElement> elements = new ArrayList<>();
        for (int i = 0; i < modifiers.size(); i++) {
            String modifierId = modifiers.get(i);
            String modifierName = String.valueOf(modifierId).replace("_", " ");

            if (i > 0) {
                elements.add(new TooltipElement.TextElement(Component.literal("\n")));
            }

            elements.add(new TooltipElement.TextElement(Component.literal(modifierName).withColor(Color.ORANGE.getRGB())));
        }
        return elements;
    }


    private static Optional<Entity> performExtendedRaycast(Player player) {
        Vec3 startPos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = startPos.add(lookVec.scale(MARKING_RANGE));

        AABB searchBox = player.getBoundingBox().expandTowards(lookVec.scale(MARKING_RANGE)).inflate(1.0D, 1.0D, 1.0D);
        EntityHitResult entityHitResult = ProjectileUtil.getEntityHitResult(
                player.level(),
                player,
                startPos,
                endPos,
                searchBox,
                (entity) -> !entity.isSpectator() && entity.isPickable()
        );

        if (entityHitResult == null) {
            return Optional.empty();
        }

        ClipContext context = new ClipContext(startPos, endPos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player);
        HitResult blockHitResult = player.level().clip(context);

        double distanceToEntity = player.distanceToSqr(entityHitResult.getEntity());
        double distanceToBlock = player.distanceToSqr(blockHitResult.getLocation());

        if (blockHitResult.getType() != HitResult.Type.MISS && distanceToBlock < distanceToEntity) {
            return Optional.empty();
        }

        return Optional.of(entityHitResult.getEntity());
    }

    public static void drawStackedVisionCone(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double visionRange, double horizontalFov, double verticalFov) {
        int numberOfLayers = 20;

        float basePitch = mob.getXRot();

        float startPitch = basePitch - (float)verticalFov / 2;
        float angleStep = (float)verticalFov / (numberOfLayers - 1);

        for (int i = 0; i < numberOfLayers; i++) {
            float currentPitch = startPitch + (i * angleStep);

            drawFilledVisionFan(
                    poseStack,
                    bufferSource,
                    mob,
                    visionRange,
                    horizontalFov,
                    mob.yHeadRot,
                    currentPitch
            );
        }
    }

    private static void drawFilledVisionFan(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double visionRange, double fov, float yaw, float pitch) {
        VertexConsumer buffer = bufferSource.getBuffer(ModRenderTypes.visionCone());
        Matrix4f matrix = poseStack.last().pose();

        Vec3 eyePos = new Vec3(mob.getX(), mob.getY() + mob.getEyeHeight(), mob.getZ());

        float r = 1.0f, g = 1.0f, b = 0.6f;
        float startAlpha = MarkedTargetsManager.getRemainingAlpha(mob) * 0.025f; // <- sets transparency

        float angleLeft = yaw - (float)fov / 2;
        Vec3 lastFinalPoint = calculateTheoreticalPoint(mob, eyePos, visionRange, angleLeft, pitch);
        double lastDistance = eyePos.distanceTo(lastFinalPoint);
        float lastAlpha = startAlpha * (1.0f - (float)(lastDistance / visionRange));
        lastAlpha = Math.max(0.0f, lastAlpha);

        for (float i = angleLeft + 2; i <= yaw + fov / 2; i += 2) {
            Vec3 currentFinalPoint = calculateTheoreticalPoint(mob, eyePos, visionRange, i, pitch);
            double currentDistance = eyePos.distanceTo(currentFinalPoint);
            float currentAlpha = startAlpha * (1.0f - (float)(currentDistance / visionRange));
            currentAlpha = Math.max(0.0f, currentAlpha);

            buffer.addVertex(matrix, (float)eyePos.x, (float)eyePos.y, (float)eyePos.z).setColor(r, g, b, startAlpha).setNormal(1, 1, 1);
            buffer.addVertex(matrix, (float)lastFinalPoint.x, (float)lastFinalPoint.y, (float)lastFinalPoint.z).setColor(r, g, b, lastAlpha).setNormal(1, 1, 1);
            buffer.addVertex(matrix, (float)currentFinalPoint.x, (float)currentFinalPoint.y, (float)currentFinalPoint.z).setColor(r, g, b, currentAlpha).setNormal(1, 1, 1);

            lastFinalPoint = currentFinalPoint;
            lastAlpha = currentAlpha;
        }

    }

    private static Vec3 calculateTheoreticalPoint(Mob mob, Vec3 eyePos, double range, float yaw, float pitch) {
        Vec3 direction = Vec3.directionFromRotation(pitch + 5, yaw);
        return eyePos.add(direction.scale(range));
    }

    private static Vec3 calculateAndRaycastPoint(Mob mob, Vec3 eyePos, double range, float yaw, float pitch) {
        float yawRadForHorizontal = (float)Math.toRadians(-yaw);

        double theoreticalX = eyePos.x + Math.sin(yawRadForHorizontal) * range;
        double theoreticalZ = eyePos.z + Math.cos(yawRadForHorizontal) * range;

        double horizontalDistance = Math.sqrt(Math.pow(theoreticalX - eyePos.x, 2) + Math.pow(theoreticalZ - eyePos.z, 2));

        double theoreticalY = eyePos.y + horizontalDistance * Math.tan(Math.toRadians(-pitch));
        Vec3 theoreticalEndPoint = new Vec3(theoreticalX, theoreticalY, theoreticalZ);

        return raycastToPoint(mob, eyePos, theoreticalEndPoint);
    }

    private static Vec3 raycastToPoint(Mob sourceEntity, Vec3 startPos, Vec3 endPos) {
        ClipContext context = new ClipContext(startPos, endPos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, sourceEntity);
        return sourceEntity.level().clip(context).getLocation();
    }

}
