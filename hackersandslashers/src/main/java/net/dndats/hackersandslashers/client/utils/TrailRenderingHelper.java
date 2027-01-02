package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailPoint;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.utils.helper.CollisionCapsuleMathHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class TrailRenderingHelper {

    public record SpriteSheetUV(float u0, float u1, float v0, float v1) {}

    public static SpriteSheetUV calculateSpriteSheetUV(float progress, TrailLayer.TrailAnimationConfig animation, boolean flip) {
        if (animation == null || animation.columns <= 0 || animation.rows <= 0) {
            float u0 = flip ? 1.0f : 0.0f;
            float u1 = flip ? 0.0f : 1.0f;
            return new SpriteSheetUV(u0, u1, 0.0f, 1.0f);
        }

        int totalFrames = animation.totalFrames > 0 ? animation.totalFrames : (animation.columns * animation.rows);
        float clamped = Mth.clamp(progress, 0.0f, 0.9999f);
        int frameIndex = (int) (clamped * totalFrames);
        frameIndex = Math.min(frameIndex, totalFrames - 1);

        int col = frameIndex % animation.columns;
        int row = frameIndex / animation.columns;

        float frameWidth = 1.0f / animation.columns;
        float frameHeight = 1.0f / animation.rows;

        float u0 = col * frameWidth;
        float u1 = (col + 1) * frameWidth;
        float v0 = row * frameHeight;
        float v1 = (row + 1) * frameHeight;

        if (flip) {
            float temp = u0;
            u0 = u1;
            u1 = temp;
        }

        return new SpriteSheetUV(u0, u1, v0, v1);
    }

    public static float calculateTrailU(float arcDist, float bladeDist, float refLength, TrailUvMode mode) {
        if (refLength <= 0.0001f) refLength = 0.0001f;
        float u;
        if (mode == TrailUvMode.BLADE_RELATIVE) {
            float distBehindBlade = Math.max(0.0f, bladeDist - arcDist);
            u = 1.0f - (distBehindBlade / refLength);
        } else {
            u = arcDist / refLength;
        }
        return Mth.clamp(u, 0.0f, 1.0f);
    }

    public static float calculateTrailU(float arcDist, float bladeDist, float refLength, TrailUvMode mode, boolean isMirrored) {
        return calculateTrailU(arcDist, bladeDist, refLength, mode);
    }

    private static boolean cachedIsBothHands = false;
    private static WeaponTrailOverride cachedTrailParticle = null;

    public static void cacheAttackVisuals(boolean isBothHands, WeaponTrailOverride trailParticle) {
        cachedIsBothHands = isBothHands;
        cachedTrailParticle = trailParticle;
    }

    public static boolean isCachedBothHands() {
        return cachedIsBothHands;
    }

    public static WeaponTrailOverride getCachedTrailParticle() {
        return cachedTrailParticle;
    }

    public static ResourceLocation resolveSynchronizedTexture(List<ResourceLocation> textures, int variationIndex, ResourceLocation fallback) {
        ResourceLocation chosen = (textures == null || textures.isEmpty())
                ? fallback
                : textures.get(Math.floorMod(variationIndex, textures.size()));
        ResourceLocation resolved = ClientVfxRenderHelper.resolveTextureLocation(chosen);
        return resolved != null ? resolved : chosen;
    }

    public static WeaponTrailOverride getActiveTrailOverride(Player player) {
        return cachedTrailParticle;
    }

    public static void renderImpactTrail(
            Player player,
            Entity candidate,
            Vec3 exactHitPos,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            boolean isLeftHand
    ) {
        renderImpactTrail(player, candidate, exactHitPos, null, lastTip, currentBase, currentTip, isLeftHand);
    }

    public static void renderImpactTrail(
            Player player,
            Entity candidate,
            Vec3 exactHitPos,
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            boolean isLeftHand
    ) {
        if (!(candidate instanceof LivingEntity livingCandidate) || !livingCandidate.isAlive()) {
            return;
        }

        boolean isMainHand = (player.getMainArm() == HumanoidArm.LEFT) == isLeftHand;
        ItemStack attackItem = SynergyHelper.getWeaponForHand(player, !isMainHand);

        TrailSystem.TrailInstance activeTrail = TrailSystem.cloneLastTrail(player.getId(), isLeftHand);
        WeaponTrailOverride trailOverride;
        int color;
        boolean isMirrored;

        if (activeTrail != null) {
            trailOverride = activeTrail.trailOverride;
            color = activeTrail.color;
            isMirrored = activeTrail.isMirrored;
        } else {
            TrailSystem.ThrustTrailInstance thrustTrail = TrailSystem.getActiveThrustTrail(player.getId(), isLeftHand);
            if (thrustTrail != null) {
                trailOverride = thrustTrail.trailOverride;
                color = thrustTrail.weaponColor;
                isMirrored = false;
            } else {
                trailOverride = getActiveTrailOverride(player);
                color = (attackItem != null && !attackItem.isEmpty()) ? WeaponAnalyzerCache.getAnalysis(attackItem).color : 0xFFFFFF;
                isMirrored = false;
            }
        }

        if (trailOverride == null) {
            return;
        }

        Vector3f moveDir = CollisionCapsuleMathHelper.computeContactTangent(
                lastBase, lastTip, currentBase, currentTip, exactHitPos
        );

        float trailLength = currentBase.distance(currentTip);
        if (trailLength <= 0.0001f) {
            trailLength = 1.0f;
        }

        TrailSystem.spawnImpactParticle(
                player,
                attackItem,
                new Vector3f((float) exactHitPos.x, (float) exactHitPos.y, (float) exactHitPos.z),
                moveDir,
                trailLength,
                color,
                isMirrored,
                isLeftHand,
                trailOverride
        );
    }

    public record TerrainSliceHit(Vec3 hitPos, Direction face, BlockPos blockPos, AABB blockAABB, int blockColor) {}

    public static boolean tryCollectTerrainSliceHit(
            Level level,
            BlockPos.MutableBlockPos mutablePos,
            Vec3 exactHitPos,
            AABB blockAABB,
            List<TerrainSliceHit> frameHits
    ) {
        if (exactHitPos == null) return false;
        Direction hitFace = determineFace(exactHitPos, blockAABB);
        if (hitFace != null && hitFace.getAxis() != Direction.Axis.Y) {
            int mapColor = level.getBlockState(mutablePos).getMapColor(level, mutablePos).col;
            int r = (int) (((mapColor >> 16) & 0xFF) * 0.6f);
            int g = (int) (((mapColor >> 8) & 0xFF) * 0.6f);
            int b = (int) ((mapColor & 0xFF) * 0.6f);
            int darkenedColor = (r << 16) | (g << 8) | b;

            frameHits.add(new TerrainSliceHit(exactHitPos, hitFace, mutablePos.immutable(), blockAABB, darkenedColor));
            return true;
        }
        return false;
    }

    public static void spawnTerrainSlice(Player player, boolean isLeftHand, List<TerrainSliceHit> hits, Vector3f[] sweepQuad) {
        if (hits.isEmpty()) return;

        WeaponTrailOverride trailOverride = getActiveTrailOverride(player);
        if (trailOverride == null || trailOverride.base_vfx == null) return;

        List<TrailSystem.SurfaceTrailSegment> segments = new ArrayList<>();
        for (TerrainSliceHit hit : hits) {
            Vector3f planeP = new Vector3f((float) hit.hitPos.x, (float) hit.hitPos.y, (float) hit.hitPos.z);
            Vector3f planeN = new Vector3f(hit.face.getStepX(), hit.face.getStepY(), hit.face.getStepZ());

            List<Vector3f> intersections = getQuadPlaneIntersections(sweepQuad, planeP, planeN);
            if (intersections.size() >= 2) {
                Vector3f p1 = intersections.get(0);
                Vector3f p2 = intersections.get(1);

                float maxDistSqr = p1.distanceSquared(p2);
                for (int i = 0; i < intersections.size(); i++) {
                    for (int j = i + 1; j < intersections.size(); j++) {
                        float distSqr = intersections.get(i).distanceSquared(intersections.get(j));
                        if (distSqr > maxDistSqr) {
                            maxDistSqr = distSqr;
                            p1 = intersections.get(i);
                            p2 = intersections.get(j);
                        }
                    }
                }

                Vec3[] clipped = clipLineSegmentToFace(new Vec3(p1.x, p1.y, p1.z), new Vec3(p2.x, p2.y, p2.z), hit.blockAABB, hit.face);
                if (clipped != null) {
                    Vector3f segP1 = new Vector3f((float) clipped[0].x, (float) clipped[0].y, (float) clipped[0].z);
                    Vector3f segP2 = new Vector3f((float) clipped[1].x, (float) clipped[1].y, (float) clipped[1].z);
                    segments.add(new TrailSystem.SurfaceTrailSegment(segP1, segP2, planeN, hit.blockColor));
                }
            }
        }

        float sliceThickness = 0.3f;
        boolean isMainHand = (player.getMainArm() == HumanoidArm.LEFT) == isLeftHand;
        ItemStack attackItem = SynergyHelper.getWeaponForHand(player, !isMainHand);
        TrailSystem.appendSurfaceTrailSegments(player, attackItem, segments, sliceThickness, trailOverride);
    }

    public static List<Vector3f> getQuadPlaneIntersections(Vector3f[] quad, Vector3f planeP, Vector3f planeN) {
        List<Vector3f> points = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Vector3f p1 = quad[i];
            Vector3f p2 = quad[(i + 1) % 4];
            Vector3f dir = new Vector3f(p2).sub(p1);
            float denom = planeN.dot(dir);
            if (Math.abs(denom) > 1e-6f) {
                Vector3f pToP1 = new Vector3f(planeP).sub(p1);
                float t = planeN.dot(pToP1) / denom;
                if (t >= 0.0f && t <= 1.0f) {
                    points.add(new Vector3f(p1).add(new Vector3f(dir).mul(t)));
                }
            }
        }
        return points;
    }

    public static Vec3[] clipLineSegmentToFace(Vec3 p1, Vec3 p2, AABB aabb, Direction face) {
        float u0, v0, u1, v1, uMin, uMax, vMin, vMax;

        if (face.getAxis() == Direction.Axis.Z) {
            u0 = (float) p1.x; v0 = (float) p1.y;
            u1 = (float) p2.x; v1 = (float) p2.y;
            uMin = (float) aabb.minX; uMax = (float) aabb.maxX;
            vMin = (float) aabb.minY; vMax = (float) aabb.maxY;
        } else if (face.getAxis() == Direction.Axis.X) {
            u0 = (float) p1.y; v0 = (float) p1.z;
            u1 = (float) p2.y; v1 = (float) p2.z;
            uMin = (float) aabb.minY; uMax = (float) aabb.maxY;
            vMin = (float) aabb.minZ; vMax = (float) aabb.maxZ;
        } else {
            return null;
        }

        float du = u1 - u0;
        float dv = v1 - v0;
        float t_start = 0.0f;
        float t_end = 1.0f;

        if (Math.abs(du) > 1e-5f) {
            float tA = (uMin - u0) / du;
            float tB = (uMax - u0) / du;
            t_start = Math.max(t_start, Math.min(tA, tB));
            t_end = Math.min(t_end, Math.max(tA, tB));
        } else if (u0 < uMin || u0 > uMax) {
            return null;
        }

        if (Math.abs(dv) > 1e-5f) {
            float tA = (vMin - v0) / dv;
            float tB = (vMax - v0) / dv;
            t_start = Math.max(t_start, Math.min(tA, tB));
            t_end = Math.min(t_end, Math.max(tA, tB));
        } else if (v0 < vMin || v0 > vMax) {
            return null;
        }

        if (t_start <= t_end) {
            Vec3 out1 = p1.add((p2.x - p1.x) * t_start, (p2.y - p1.y) * t_start, (p2.z - p1.z) * t_start);
            Vec3 out2 = p1.add((p2.x - p1.x) * t_end, (p2.y - p1.y) * t_end, (p2.z - p1.z) * t_end);
            return new Vec3[]{out1, out2};
        }
        return null;
    }

    public static Direction determineFace(Vec3 exactHitPos, AABB blockAABB) {
        double x = exactHitPos.x;
        double y = exactHitPos.y;
        double z = exactHitPos.z;

        double dlx = Math.abs(x - blockAABB.minX);
        double dhx = Math.abs(x - blockAABB.maxX);
        double dly = Math.abs(y - blockAABB.minY);
        double dhy = Math.abs(y - blockAABB.maxY);
        double dlz = Math.abs(z - blockAABB.minZ);
        double dhz = Math.abs(z - blockAABB.maxZ);

        double min = Math.min(Math.min(Math.min(dlx, dhx), Math.min(dly, dhy)), Math.min(dlz, dhz));

        if (min == dly) return Direction.DOWN;
        if (min == dhy) return Direction.UP;
        if (min == dlz) return Direction.NORTH;
        if (min == dhz) return Direction.SOUTH;
        if (min == dlx) return Direction.WEST;
        if (min == dhx) return Direction.EAST;

        return null;
    }

    public static void renderThrustTrail(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Vec3 cameraPos,
            TrailSystem.ThrustTrailInstance instance,
            long now,
            Set<RenderType> usedRenderTypes
    ) {
        if (instance.layers == null || instance.layers.isEmpty()) return;

        float camX = (float) cameraPos.x;
        float camY = (float) cameraPos.y;
        float camZ = (float) cameraPos.z;

        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();
        int firstDistortionLayer = findFirstDistortionLayerIndex(instance.layers);

        for (int layerIdx = 0; layerIdx < instance.layers.size(); layerIdx++) {
            TrailSystem.LayerState layer = instance.layers.get(layerIdx);
            boolean recordDirect = DistortionDirectMeshHelper.shouldRecordDirect(
                    shadersActive,
                    layer.hasTransparencyModifier(),
                    layer.hasAnyEmissive(),
                    layerIdx > firstDistortionLayer
            );
            float layerLifetime = instance.lifetime * layer.durationMultiplier();
            float age = now - instance.startTime;
            if (age < 0 || age > layerLifetime) continue;

            float agePercent = Mth.clamp(age / layerLifetime, 0.0f, 1.0f);

            float alpha = layer.renderParameters().computeProgressAlpha(agePercent);
            if (alpha <= 0.001f) continue;

            float halfWidth = instance.radius * layer.scaleMultiplierX() * layer.renderParameters().computeModelScale(agePercent);

            Vector3f forward = new Vector3f(instance.tip).sub(instance.base);
            float length = forward.length();
            if (length > 1e-6f) {
                forward.normalize();
            }

            Vector3f renderBase = new Vector3f(instance.base);
            Vector3f renderTip = new Vector3f(instance.base).add(new Vector3f(forward).mul(length * layer.scaleMultiplierZ()));

            if (layer.hasForwardMomentum() && forward.lengthSquared() > 1e-6f) {
                float momentumProgress = 1.0f - (1.0f - agePercent) * (1.0f - agePercent);
                float momentumDist = 0.25f * momentumProgress;
                Vector3f offset = new Vector3f(forward).mul(momentumDist);
                renderBase.add(offset);
                renderTip.add(offset);
            }

            Vector3f[] quad = CollisionCapsuleMathHelper.calculateThrustQuadVertices(renderBase, renderTip, halfWidth);

            float rot = layer.color() != null ? layer.color().getGradientRotation() : 0.0f;

            float g0 = TrailSystem.calculateGradientCoord(0.0f, 1.0f, rot);
            float g1 = TrailSystem.calculateGradientCoord(1.0f, 1.0f, rot);
            float g2 = TrailSystem.calculateGradientCoord(1.0f, 0.0f, rot);
            float g3 = TrailSystem.calculateGradientCoord(0.0f, 0.0f, rot);

            int c0 = TrailSystem.sampleAnimatedColor(layer.color(), agePercent, g0, instance.weaponColor, instance.colorProfile, 1.0f);
            int c1 = TrailSystem.sampleAnimatedColor(layer.color(), agePercent, g1, instance.weaponColor, instance.colorProfile, 1.0f);
            int c2 = TrailSystem.sampleAnimatedColor(layer.color(), agePercent, g2, instance.weaponColor, instance.colorProfile, 0.0f);
            int c3 = TrailSystem.sampleAnimatedColor(layer.color(), agePercent, g3, instance.weaponColor, instance.colorProfile, 0.0f);

            float r0 = ((c0 >> 16) & 0xFF) / 255.0f;
            float g_0 = ((c0 >> 8) & 0xFF) / 255.0f;
            float b0 = (c0 & 0xFF) / 255.0f;

            float r1 = ((c1 >> 16) & 0xFF) / 255.0f;
            float g_1 = ((c1 >> 8) & 0xFF) / 255.0f;
            float b1 = (c1 & 0xFF) / 255.0f;

            float r2 = ((c2 >> 16) & 0xFF) / 255.0f;
            float g_2 = ((c2 >> 8) & 0xFF) / 255.0f;
            float b2 = (c2 & 0xFF) / 255.0f;

            float r3 = ((c3 >> 16) & 0xFF) / 255.0f;
            float g_3 = ((c3 >> 8) & 0xFF) / 255.0f;
            float b3 = (c3 & 0xFF) / 255.0f;

            float sampledAdditive = layer.renderParameters().sampleAdditive(agePercent);
            float sampledGlow = layer.renderParameters().sampleGlow(agePercent);
            List<RenderType> renderTypes = ModRenderTypes.getTrailRenderTypes(layer.texture(), layer.renderParameters(), sampledAdditive, sampledGlow);
            for (RenderType renderType : renderTypes) {
                VertexConsumer consumer;
                int packedOverlay;
                if (recordDirect) {
                    consumer = DistortionDirectMeshHelper.createRecordingConsumer(layer.texture(), layer.opacity(), layer.transparencyModifier());
                    packedOverlay = ClientVfxRenderHelper.encodeChannelOverlay(sampledAdditive, sampledGlow);
                } else {
                    usedRenderTypes.add(renderType);
                    consumer = ClientVfxRenderHelper.getBufferedVfxConsumer(bufferSource, renderType);
                    packedOverlay = ClientVfxRenderHelper.resolvePackedOverlay(renderType, sampledAdditive, sampledGlow);
                }

                consumer.addVertex(poseStack.last().pose(), quad[0].x - camX, quad[0].y - camY, quad[0].z - camZ)
                        .setColor(r0, g_0, b0, alpha)
                        .setUv(0.0f, 1.0f)
                        .setOverlay(packedOverlay)
                        .setLight(15728880)
                        .setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);

                consumer.addVertex(poseStack.last().pose(), quad[1].x - camX, quad[1].y - camY, quad[1].z - camZ)
                        .setColor(r1, g_1, b1, alpha)
                        .setUv(1.0f, 1.0f)
                        .setOverlay(packedOverlay)
                        .setLight(15728880)
                        .setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);

                consumer.addVertex(poseStack.last().pose(), quad[2].x - camX, quad[2].y - camY, quad[2].z - camZ)
                        .setColor(r2, g_2, b2, alpha)
                        .setUv(1.0f, 0.0f)
                        .setOverlay(packedOverlay)
                        .setLight(15728880)
                        .setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);

                consumer.addVertex(poseStack.last().pose(), quad[3].x - camX, quad[3].y - camY, quad[3].z - camZ)
                        .setColor(r3, g_3, b3, alpha)
                        .setUv(0.0f, 0.0f)
                        .setOverlay(packedOverlay)
                        .setLight(15728880)
                        .setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            }
        }
    }

    public static Vector3f applyAirResistance(
            Vector3f point,
            Vector3f recordedOrigin,
            float recordedYaw,
            Vector3f currentOrigin,
            float currentYaw,
            float airResistance,
            boolean followYaw
    ) {
        if (point == null) {
            return new Vector3f();
        }
        float followFactor = 1.0f - Mth.clamp(airResistance, 0.0f, 1.0f);
        if (followFactor <= 0.0001f || recordedOrigin == null || currentOrigin == null) {
            return new Vector3f(point);
        }

        Vector3f rel = new Vector3f(point).sub(recordedOrigin);

        if (followYaw) {
            float deltaYaw = Mth.wrapDegrees(currentYaw - recordedYaw) * followFactor;
            float rad = (float) Math.toRadians(-deltaYaw);
            rel.rotateY(rad);
        }

        Vector3f targetOrigin = new Vector3f(recordedOrigin).lerp(currentOrigin, followFactor);
        return targetOrigin.add(rel);
    }

    public static Vector3f applyAirResistance(
            Vector3f point,
            Vector3f recordedOrigin,
            float recordedYaw,
            Vector3f currentOrigin,
            float currentYaw,
            float airResistance
    ) {
        return applyAirResistance(point, recordedOrigin, recordedYaw, currentOrigin, currentYaw, airResistance, true);
    }

    public static Vector3f getSmoothEntityPosition(Entity entity, float partialTick) {
        if (entity == null) {
            return new Vector3f();
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson() && mc.gameRenderer.getMainCamera().isInitialized()) {
            Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
            return new Vector3f((float) camPos.x, (float) camPos.y, (float) camPos.z);
        }
        double x = Mth.lerp(partialTick, entity.xo, entity.getX());
        double y = Mth.lerp(partialTick, entity.yo, entity.getY());
        double z = Mth.lerp(partialTick, entity.zo, entity.getZ());
        return new Vector3f((float) x, (float) y, (float) z);
    }

    public static float getSmoothEntityYaw(Entity entity, float partialTick) {
        if (entity == null) {
            return 0.0f;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson() && mc.gameRenderer.getMainCamera().isInitialized()) {
            return mc.gameRenderer.getMainCamera().getYRot();
        }
        if (entity instanceof LivingEntity living) {
            return Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot);
        }
        return Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
    }

    public static int findFirstDistortionLayerIndex(List<TrailSystem.LayerState> layers) {
        if (layers == null) {
            return Integer.MAX_VALUE;
        }
        for (int i = 0; i < layers.size(); i++) {
            TrailSystem.LayerState layer = layers.get(i);
            if (layer.hasTransparencyModifier()) {
                return i;
            }
        }
        return Integer.MAX_VALUE;
    }

    public static void scaleRibbonCrossSection(Vector3f base, Vector3f tip, float scale) {
        if (Math.abs(scale - 1.0f) <= 1e-4f) {
            return;
        }
        float centerX = (base.x + tip.x) * 0.5f;
        float centerY = (base.y + tip.y) * 0.5f;
        float centerZ = (base.z + tip.z) * 0.5f;
        base.x = centerX + (base.x - centerX) * scale;
        base.y = centerY + (base.y - centerY) * scale;
        base.z = centerZ + (base.z - centerZ) * scale;
        tip.x = centerX + (tip.x - centerX) * scale;
        tip.y = centerY + (tip.y - centerY) * scale;
        tip.z = centerZ + (tip.z - centerZ) * scale;
    }

    public static List<TrailPoint> smoothTrailPoints(List<TrailPoint> points, int iterations) {
        if (points == null || points.size() < 3 || iterations <= 0) {
            return points != null ? new ArrayList<>(points) : new ArrayList<>();
        }

        List<TrailPoint> current = new ArrayList<>(points);
        for (int iter = 0; iter < iterations; iter++) {
            List<TrailPoint> next = new ArrayList<>(current.size());
            next.add(current.get(0)); // Keep leading point intact (pinned to weapon)

            for (int i = 1; i < current.size() - 1; i++) {
                TrailPoint prev = current.get(i - 1);
                TrailPoint curr = current.get(i);
                TrailPoint succ = current.get(i + 1);

                Vector3f smoothedBase = new Vector3f(curr.base()).mul(0.5f)
                        .add(new Vector3f(prev.base()).mul(0.25f))
                        .add(new Vector3f(succ.base()).mul(0.25f));

                Vector3f smoothedTip = new Vector3f(curr.tip()).mul(0.5f)
                        .add(new Vector3f(prev.tip()).mul(0.25f))
                        .add(new Vector3f(succ.tip()).mul(0.25f));

                next.add(new TrailPoint(
                        smoothedBase,
                        smoothedTip,
                        curr.timestamp(),
                        curr.entityOrigin(),
                        curr.entityYaw(),
                        curr.arcDistance(),
                        curr.alpha()
                ));
            }

            next.add(current.get(current.size() - 1)); // Keep trailing tail point intact
            current = next;
        }
        return current;
    }

    public static Vector3f centripetalCatmullRom(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
        float d01 = (float) Math.sqrt(p0.distance(p1));
        float d12 = (float) Math.sqrt(p1.distance(p2));
        float d23 = (float) Math.sqrt(p2.distance(p3));

        if (d12 < 0.0001f) {
            return new Vector3f(p1);
        }

        if (d01 < 0.0001f) d01 = 0.0001f;
        if (d23 < 0.0001f) d23 = 0.0001f;

        float t0 = 0.0f;
        float t1 = t0 + d01;
        float t2 = t1 + d12;
        float t3 = t2 + d23;

        float time = t1 + t * (t2 - t1);

        float inv01 = 1.0f / (t1 - t0);
        float w01A = (t1 - time) * inv01;
        float w01B = (time - t0) * inv01;

        float inv12 = 1.0f / (t2 - t1);
        float w12A = (t2 - time) * inv12;
        float w12B = (time - t1) * inv12;

        float inv23 = 1.0f / (t3 - t2);
        float w23A = (t3 - time) * inv23;
        float w23B = (time - t2) * inv23;

        float inv02 = 1.0f / (t2 - t0);
        float w02A = (t2 - time) * inv02;
        float w02B = (time - t0) * inv02;

        float inv13 = 1.0f / (t3 - t1);
        float w13A = (t3 - time) * inv13;
        float w13B = (time - t1) * inv13;

        float a1x = w01A * p0.x + w01B * p1.x;
        float a1y = w01A * p0.y + w01B * p1.y;
        float a1z = w01A * p0.z + w01B * p1.z;

        float a2x = w12A * p1.x + w12B * p2.x;
        float a2y = w12A * p1.y + w12B * p2.y;
        float a2z = w12A * p1.z + w12B * p2.z;

        float a3x = w23A * p2.x + w23B * p3.x;
        float a3y = w23A * p2.y + w23B * p3.y;
        float a3z = w23A * p2.z + w23B * p3.z;

        float b1x = w02A * a1x + w02B * a2x;
        float b1y = w02A * a1y + w02B * a2y;
        float b1z = w02A * a1z + w02B * a2z;

        float b2x = w13A * a2x + w13B * a3x;
        float b2y = w13A * a2y + w13B * a3y;
        float b2z = w13A * a2z + w13B * a3z;

        float resX = w12A * b1x + w12B * b2x;
        float resY = w12A * b1y + w12B * b2y;
        float resZ = w12A * b1z + w12B * b2z;

        return new Vector3f(resX, resY, resZ);
    }
}

