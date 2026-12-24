package net.dndats.hackersandslashers.debug;
import net.dndats.hackersandslashers.config.ClientConfig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DebugManager {

    private static final Map<Integer, List<Integer>> MOB_TARGETS_CACHE = new ConcurrentHashMap<>();
    private static final List<DebugQuad> ACTIVE_QUADS = new ArrayList<>();
    private static final List<DebugOBB> ACTIVE_OBBS = new ArrayList<>();
    private static final List<DebugLine> ACTIVE_LINES = new ArrayList<>();
    private static DebugCapsule currentMainCapsule = null;
    private static DebugCapsule currentOffCapsule = null;

    private static class DebugQuad {
        Vector3f p1, p2, p3, p4;
        int ticks;
        DebugQuad(Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4, int t) {
            this.p1 = p1; this.p2 = p2; this.p3 = p3; this.p4 = p4; this.ticks = t;
        }
    }

    private static class DebugLine {
        Vector3f p1, p2;
        int ticks;
        DebugLine(Vector3f p1, Vector3f p2, int t) {
            this.p1 = p1; this.p2 = p2; this.ticks = t;
        }
    }

    private static class DebugOBB {
        Vector3f[] corners;
        int ticks;
        DebugOBB(Vector3f[] corners, int t) {
            this.corners = corners;
            this.ticks = t;
        }
    }
    
    private static class DebugCapsule {
        Vector3f p1, p2;
        float radius;
        int ticks;
        DebugCapsule(Vector3f p1, Vector3f p2, float radius, int t) {
            this.p1 = p1; this.p2 = p2; this.radius = radius; this.ticks = t;
        }
    }

    public static void addDebugQuad(Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4, int lifetime) {
        ACTIVE_QUADS.add(new DebugQuad(p1, p2, p3, p4, lifetime));
    }

    public static void addDebugLine(Vector3f p1, Vector3f p2, int lifetime) {
        ACTIVE_LINES.add(new DebugLine(p1, p2, lifetime));
    }
    
    public static void setCurrentCapsule(Vector3f p1, Vector3f p2, float radius) {
        setCurrentCapsule(p1, p2, radius, false);
    }

    public static void setCurrentCapsule(Vector3f p1, Vector3f p2, float radius, boolean isLeftHand) {
        if (isLeftHand) {
            currentOffCapsule = new DebugCapsule(p1, p2, radius, 0);
        } else {
            currentMainCapsule = new DebugCapsule(p1, p2, radius, 0);
        }
    }
    
    public static void clearCurrentCapsule() {
        currentMainCapsule = null;
        currentOffCapsule = null;
    }

    public static void clearCurrentCapsule(boolean isLeftHand) {
        if (isLeftHand) {
            currentOffCapsule = null;
        } else {
            currentMainCapsule = null;
        }
    }

    public static void addDebugOBB(Vec3 center, Vector3f halfSize, Matrix3f rotation, int lifetime) {
        Vector3f[] localCorners = {
                new Vector3f(-halfSize.x, -halfSize.y, -halfSize.z),
                new Vector3f( halfSize.x, -halfSize.y, -halfSize.z),
                new Vector3f( halfSize.x,  halfSize.y, -halfSize.z),
                new Vector3f(-halfSize.x,  halfSize.y, -halfSize.z),
                new Vector3f(-halfSize.x, -halfSize.y,  halfSize.z),
                new Vector3f( halfSize.x, -halfSize.y,  halfSize.z),
                new Vector3f( halfSize.x,  halfSize.y,  halfSize.z),
                new Vector3f(-halfSize.x,  halfSize.y,  halfSize.z)
        };

        Vector3f[] worldCorners = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            Vector3f rotated = new Vector3f(localCorners[i]);
            rotation.transform(rotated);
            worldCorners[i] = new Vector3f(
                    rotated.x + (float) center.x,
                    rotated.y + (float) center.y,
                    rotated.z + (float) center.z
            );
        }

        ACTIVE_OBBS.add(new DebugOBB(worldCorners, lifetime));
    }

    private static void drawQuad(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, DebugQuad quad) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        float r = 1.0f, g = 0.5f, b = 0.0f, a = 1.0f;

        Vector3f[] corners = {quad.p1, quad.p2, quad.p3, quad.p4};
        
        // draw the 4 edges of the quad
        for (int i = 0; i < 4; i++) {
            Vector3f c1 = corners[i];
            Vector3f c2 = corners[(i + 1) % 4];

            buffer.addVertex(matrix, c1.x, c1.y, c1.z).setColor(r, g, b, a).setNormal(1, 0, 0);
            buffer.addVertex(matrix, c2.x, c2.y, c2.z).setColor(r, g, b, a).setNormal(1, 0, 0);
        }
    }

    private static void drawOBB(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, DebugOBB obb) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        float r = 0.0f, g = 1.0f, b = 1.0f, a = 1.0f; // Cyan for thrust OBB

        // 12 edges of a box: 4 bottom, 4 top, 4 vertical pillars
        int[][] edges = {
                {0, 1}, {1, 2}, {2, 3}, {3, 0}, // bottom face
                {4, 5}, {5, 6}, {6, 7}, {7, 4}, // top face
                {0, 4}, {1, 5}, {2, 6}, {3, 7}  // connecting pillars
        };

        for (int[] edge : edges) {
            Vector3f c1 = obb.corners[edge[0]];
            Vector3f c2 = obb.corners[edge[1]];
            buffer.addVertex(matrix, c1.x, c1.y, c1.z).setColor(r, g, b, a).setNormal(1, 0, 0);
            buffer.addVertex(matrix, c2.x, c2.y, c2.z).setColor(r, g, b, a).setNormal(1, 0, 0);
        }
    }

    private static void drawLine(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, DebugLine line) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        float r = 0.0f, g = 0.5f, b = 1.0f, a = 1.0f; // Blueish line

        buffer.addVertex(matrix, line.p1.x, line.p1.y, line.p1.z).setColor(r, g, b, a).setNormal(1, 0, 0);
        buffer.addVertex(matrix, line.p2.x, line.p2.y, line.p2.z).setColor(r, g, b, a).setNormal(1, 0, 0);
    }
    
    private static void drawCapsule(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, DebugCapsule capsule) {
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
        Matrix4f matrix = poseStack.last().pose();

        float cr = 1.0f, cg = 1.0f, cb = 0.0f, ca = 1.0f; // Yellow

        Vector3f p1 = capsule.p1;
        Vector3f p2 = capsule.p2;
        float radius = capsule.radius;
        
        Vector3f axis = new Vector3f(p2).sub(p1);
        float length = axis.length();
        if (length < 0.0001f) axis.set(0, 1, 0);
        else axis.normalize();
        
        Vector3f up = new Vector3f(0, 1, 0);
        if (Math.abs(axis.dot(up)) > 0.99f) up.set(0, 0, 1);
        Vector3f right = new Vector3f(up).cross(axis).normalize();
        up = new Vector3f(axis).cross(right).normalize();
        
        int segments = 16;
        
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2.0 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2.0 / segments);
            
            float c1 = (float) Math.cos(angle1) * radius;
            float s1 = (float) Math.sin(angle1) * radius;
            float c2 = (float) Math.cos(angle2) * radius;
            float s2 = (float) Math.sin(angle2) * radius;
            
            Vector3f v1_1 = new Vector3f(p1).add(new Vector3f(right).mul(c1)).add(new Vector3f(up).mul(s1));
            Vector3f v1_2 = new Vector3f(p1).add(new Vector3f(right).mul(c2)).add(new Vector3f(up).mul(s2));
            buffer.addVertex(matrix, v1_1.x, v1_1.y, v1_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            buffer.addVertex(matrix, v1_2.x, v1_2.y, v1_2.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            
            Vector3f v2_1 = new Vector3f(p2).add(new Vector3f(right).mul(c1)).add(new Vector3f(up).mul(s1));
            Vector3f v2_2 = new Vector3f(p2).add(new Vector3f(right).mul(c2)).add(new Vector3f(up).mul(s2));
            buffer.addVertex(matrix, v2_1.x, v2_1.y, v2_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            buffer.addVertex(matrix, v2_2.x, v2_2.y, v2_2.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            
            buffer.addVertex(matrix, v1_1.x, v1_1.y, v1_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            buffer.addVertex(matrix, v2_1.x, v2_1.y, v2_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
        }
        
        int halfSegments = segments / 2;
        for (int k = 0; k < 2; k++) {
            Vector3f startVec = (k == 0) ? up : right; 
            
            for (int i = 0; i < halfSegments; i++) {
                float angle1 = (float) (i * Math.PI / halfSegments);
                float angle2 = (float) ((i + 1) * Math.PI / halfSegments);
                
                float c1 = (float) Math.cos(angle1) * radius;
                float s1 = (float) Math.sin(angle1) * radius;
                float c2 = (float) Math.cos(angle2) * radius;
                float s2 = (float) Math.sin(angle2) * radius;
                
                Vector3f p1_1 = new Vector3f(p1).add(new Vector3f(startVec).mul(c1)).add(new Vector3f(axis).mul(-s1));
                Vector3f p1_2 = new Vector3f(p1).add(new Vector3f(startVec).mul(c2)).add(new Vector3f(axis).mul(-s2));
                buffer.addVertex(matrix, p1_1.x, p1_1.y, p1_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
                buffer.addVertex(matrix, p1_2.x, p1_2.y, p1_2.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
                
                Vector3f p2_1 = new Vector3f(p2).add(new Vector3f(startVec).mul(c1)).add(new Vector3f(axis).mul(s1));
                Vector3f p2_2 = new Vector3f(p2).add(new Vector3f(startVec).mul(c2)).add(new Vector3f(axis).mul(s2));
                buffer.addVertex(matrix, p2_1.x, p2_1.y, p2_1.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
                buffer.addVertex(matrix, p2_2.x, p2_2.y, p2_2.z).setColor(cr, cg, cb, ca).setNormal(1, 0, 0);
            }
        }
    }

    private static int tickCounter = 0;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        tickCounter++;
        if (tickCounter >= 20) {
            DebugManager.cleanStaleEntries();
            tickCounter = 0;
        }

        BladeTracker.tick(Minecraft.getInstance().player);
        updateAttackBoundingBoxes();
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

    private static void updateAttackBoundingBoxes() {
        if (!ACTIVE_QUADS.isEmpty()) {
            ACTIVE_QUADS.removeIf(quad -> {
                quad.ticks--;
                return quad.ticks <= 0;
            });
        }
        if (!ACTIVE_OBBS.isEmpty()) {
            ACTIVE_OBBS.removeIf(obb -> {
                obb.ticks--;
                return obb.ticks <= 0;
            });
        }
        if (!ACTIVE_LINES.isEmpty()) {
            ACTIVE_LINES.removeIf(line -> {
                line.ticks--;
                return line.ticks <= 0;
            });
        }
        // currentCapsule is managed via set/clear, no tick-based cleanup needed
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
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            Level level = mc.level;
            if (player == null || level == null) return;

            BladeTracker.update(player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));

            if (ClientConfig.DEBUG_MOB_DETECTION.get()) {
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
                            double alertLevel = !targetIds.isEmpty() ? 100.0 : EntityHelper.getSightLevel(player, mob);
                            drawVisionCone(poseStack, bufferSource, mob, visionRange, fieldOfView, alertLevel);
                        }
                    }
                });

                for (DebugQuad quad : ACTIVE_QUADS) {
                    drawQuad(poseStack, bufferSource, quad);
                }

                for (DebugOBB obb : ACTIVE_OBBS) {
                    drawOBB(poseStack, bufferSource, obb);
                }

                for (DebugLine line : ACTIVE_LINES) {
                    drawLine(poseStack, bufferSource, line);
                }
                
                if (currentMainCapsule != null) {
                    drawCapsule(poseStack, bufferSource, currentMainCapsule);
                }
                if (currentOffCapsule != null) {
                    drawCapsule(poseStack, bufferSource, currentOffCapsule);
                }

                poseStack.popPose();
                bufferSource.endBatch();
            }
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

    private static void drawVisionCone(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Mob mob, double visionRange, double fov, double alertLevel) {
        VertexConsumer buffer = bufferSource.getBuffer(ModRenderTypes.visionCone());
        Matrix4f matrix = poseStack.last().pose();

        Vec3 eyePos = new Vec3(mob.getX(), mob.getY() + mob.getEyeHeight(), mob.getZ());
        
        float pitch = mob.getXRot();
        float yaw = mob.yHeadRot;
        
        float fYaw = yaw * ((float)Math.PI / 180F);
        float fPitch = pitch * ((float)Math.PI / 180F);
        
        Vec3 forward = new Vec3(
            -Math.sin(fYaw) * Math.cos(fPitch),
            -Math.sin(fPitch),
            Math.cos(fYaw) * Math.cos(fPitch)
        ).normalize();
        
        Vec3 worldUp = new Vec3(0, 1, 0);
        if (Math.abs(forward.dot(worldUp)) > 0.99) {
            worldUp = new Vec3(0, 0, 1);
        }
        
        Vec3 right = forward.cross(worldUp).normalize();
        Vec3 up = right.cross(forward).normalize();

        float r = 1.0f;
        float g = 1.0f - (float) Math.clamp(alertLevel / 100.0, 0.0, 1.0);
        float b = 0.0f;
        
        float aCenter = 0.35f;

        // Prevent fov from going over 180, which causes the cone to flip inside-out / backwards
        double renderFov = Math.min(fov, 179.9);
        double halfFovRad = Math.toRadians(renderFov / 2.0);
        double cosHalfFov = Math.cos(halfFovRad);
        double sinHalfFov = Math.sin(halfFovRad);

        int segments = 32;
        Vec3 lastArcPoint = null;
        
        Vec3 baseCenterPoint = raycastToPoint(mob, eyePos, eyePos.add(forward.scale(visionRange)));
        float aCenterPointDist = (float) eyePos.distanceTo(baseCenterPoint);
        float aBaseCenter = aCenter * (1.0f - (aCenterPointDist / (float)visionRange));
        aBaseCenter = Math.max(0.0f, aBaseCenter);

        for (int i = 0; i <= segments; i++) {
            double theta = (i * 2.0 * Math.PI) / segments;
            
            double cosTheta = Math.cos(theta);
            double sinTheta = Math.sin(theta);
            
            Vec3 offset = right.scale(cosTheta * sinHalfFov).add(up.scale(sinTheta * sinHalfFov));
            Vec3 dir = forward.scale(cosHalfFov).add(offset).normalize();
            
            Vec3 endPoint = eyePos.add(dir.scale(visionRange));
            Vec3 currentFinalArcPoint = raycastToPoint(mob, eyePos, endPoint);

            if (i > 0) {
                float distCurrent = (float) eyePos.distanceTo(currentFinalArcPoint);
                float aCurrent = aCenter * (1.0f - (distCurrent / (float)visionRange));
                aCurrent = Math.max(0.0f, aCurrent);

                float distLast = (float) eyePos.distanceTo(lastArcPoint);
                float aLast = aCenter * (1.0f - (distLast / (float)visionRange));
                aLast = Math.max(0.0f, aLast);

                // Draw the side mantle of the cone
                buffer.addVertex(matrix, (float)eyePos.x, (float)eyePos.y, (float)eyePos.z).setColor(r, g, b, aCenter);
                buffer.addVertex(matrix, (float)lastArcPoint.x, (float)lastArcPoint.y, (float)lastArcPoint.z).setColor(r, g, b, aLast);
                buffer.addVertex(matrix, (float)currentFinalArcPoint.x, (float)currentFinalArcPoint.y, (float)currentFinalArcPoint.z).setColor(r, g, b, aCurrent);

                // Draw the base (cap) of the cone to close it
                buffer.addVertex(matrix, (float)baseCenterPoint.x, (float)baseCenterPoint.y, (float)baseCenterPoint.z).setColor(r, g, b, aBaseCenter);
                buffer.addVertex(matrix, (float)currentFinalArcPoint.x, (float)currentFinalArcPoint.y, (float)currentFinalArcPoint.z).setColor(r, g, b, aCurrent);
                buffer.addVertex(matrix, (float)lastArcPoint.x, (float)lastArcPoint.y, (float)lastArcPoint.z).setColor(r, g, b, aLast);
            }
            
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
