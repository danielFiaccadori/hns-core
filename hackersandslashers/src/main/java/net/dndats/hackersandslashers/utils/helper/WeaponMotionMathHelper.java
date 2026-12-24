package net.dndats.hackersandslashers.utils.helper;

import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.client.rendering.WeaponRenderTransformHelper;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.DynamicMotionTrailManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class WeaponMotionMathHelper {

    public static final float MIN_DELTA_SEC = 0.001f;

    public record MotionAnalysis(
            float angularVelocity,
            float linearSpeed,
            float tipArcSpeed,
            float effectiveSpeed,
            float spinRatio,
            float opacity
    ) {}

    public record ModelEndpoints(Vector3f base, Vector3f tip) {}

    public static MotionAnalysis analyze(
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            float deltaSec,
            float minSpeed,
            float maxSpeed
    ) {
        float dt = Math.max(MIN_DELTA_SEC, deltaSec);

        Vector3f lastDir = new Vector3f(lastTip).sub(lastBase);
        Vector3f currDir = new Vector3f(currentTip).sub(currentBase);

        float lastLen = lastDir.length();
        float currLen = currDir.length();
        float bladeLength = Math.max(0.1f, currLen);

        float deltaAngle = 0.0f;
        if (lastLen > 1e-4f && currLen > 1e-4f) {
            float dot = (lastDir.x * currDir.x + lastDir.y * currDir.y + lastDir.z * currDir.z) / (lastLen * currLen);
            dot = Mth.clamp(dot, -1.0f, 1.0f);
            deltaAngle = (float) Math.acos(dot);
        }

        float angularVelocity = deltaAngle / dt;

        float deltaLinear = lastBase.distance(currentBase);
        float linearSpeed = deltaLinear / dt;

        // Effective radius ensures compact weapons (like daggers) activate motion trails smoothly on spins/twirls
        float effectiveRadius = Math.max(bladeLength, 0.85f);
        float rotArcDist = deltaAngle * effectiveRadius;
        float tipArcSpeed = rotArcDist / dt;

        float physicalMotionDist = (deltaAngle * bladeLength) + deltaLinear;
        float spinRatio = physicalMotionDist > 1e-5f ? ((deltaAngle * bladeLength) / physicalMotionDist) : 0.0f;

        float effectiveSpeed = tipArcSpeed + linearSpeed;

        float opacity = smoothstep(minSpeed, maxSpeed, effectiveSpeed);

        return new MotionAnalysis(angularVelocity, linearSpeed, tipArcSpeed, effectiveSpeed, spinRatio, opacity);
    }

    public static ModelEndpoints resolveFullModelEndpoints(BakedModel model, WeaponAnalyzerCache.WeaponAnalysis analysis) {
        if (analysis != null && analysis.quadFullBase != null && analysis.quadFullTip != null) {
            return new ModelEndpoints(new Vector3f(analysis.quadFullBase), new Vector3f(analysis.quadFullTip));
        }
        return resolveModelEndpointsInternal(model, 0.0f, 1.0f);
    }

    public static ModelEndpoints resolveModelEndpoints(BakedModel model, WeaponAnalyzerCache.WeaponAnalysis analysis) {
        if (analysis != null && analysis.quadBladeBase != null && analysis.quadBladeTip != null) {
            return new ModelEndpoints(new Vector3f(analysis.quadBladeBase), new Vector3f(analysis.quadBladeTip));
        }

        float startRatio = analysis != null ? analysis.bladeStartRatio : 0.2f;
        float endRatio = analysis != null ? analysis.bladeEndRatio : 1.0f;
        return resolveModelEndpointsInternal(model, startRatio, endRatio);
    }

    private static ModelEndpoints resolveModelEndpointsInternal(BakedModel model, float startRatio, float endRatio) {
        float minX = 0.0f, minY = 0.0f, minZ = 0.0f;
        float maxX = 1.0f, maxY = 1.0f, maxZ = 1.0f;

        if (model != null && !model.isCustomRenderer()) {
            float modelMinX = Float.MAX_VALUE, modelMinY = Float.MAX_VALUE, modelMinZ = Float.MAX_VALUE;
            float modelMaxX = -Float.MAX_VALUE, modelMaxY = -Float.MAX_VALUE, modelMaxZ = -Float.MAX_VALUE;
            boolean found = false;

            RandomSource random = RandomSource.create();
            for (Direction d : new Direction[]{null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                List<BakedQuad> quads = model.getQuads(null, d, random);
                for (BakedQuad quad : quads) {
                    int[] vertices = quad.getVertices();
                    int vertexSize = vertices.length / 4;
                    for (int i = 0; i < 4; i++) {
                        float x = Float.intBitsToFloat(vertices[i * vertexSize + 0]);
                        float y = Float.intBitsToFloat(vertices[i * vertexSize + 1]);
                        float z = Float.intBitsToFloat(vertices[i * vertexSize + 2]);
                        if (x < modelMinX) modelMinX = x;
                        if (y < modelMinY) modelMinY = y;
                        if (z < modelMinZ) modelMinZ = z;
                        if (x > modelMaxX) modelMaxX = x;
                        if (y > modelMaxY) modelMaxY = y;
                        if (z > modelMaxZ) modelMaxZ = z;
                        found = true;
                    }
                }
            }
            if (found) {
                minX = modelMinX; minY = modelMinY; minZ = modelMinZ;
                maxX = modelMaxX; maxY = modelMaxY; maxZ = modelMaxZ;
            }
        }

        float dx = maxX - minX;
        float dy = maxY - minY;
        float dz = maxZ - minZ;

        float midZ = (minZ + maxZ) * 0.5f;

        Vector3f base;
        Vector3f tip;

        if (dy > dx * 1.5f && dy > dz * 1.5f) {
            float midX = (minX + maxX) * 0.5f;
            base = new Vector3f(midX, Mth.lerp(startRatio, minY, maxY), midZ);
            tip = new Vector3f(midX, Mth.lerp(endRatio, minY, maxY), midZ);
        } else {
            base = new Vector3f(
                    Mth.lerp(startRatio, minX, maxX),
                    Mth.lerp(startRatio, minY, maxY),
                    midZ
            );
            tip = new Vector3f(
                    Mth.lerp(endRatio, minX, maxX),
                    Mth.lerp(endRatio, minY, maxY),
                    midZ
            );
        }

        return new ModelEndpoints(base, tip);
    }

    public static void captureMotionTrail(
            LivingEntity entity,
            ItemStack stack,
            boolean isLeftHand,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            boolean applyWeaponTransforms
    ) {
        if (entity == null || stack.isEmpty()) return;

        CombatItem override = ItemHelper.resolveScriptStats(stack);
        if (override == null) return;

        WeaponTrailOverride motionTrail = null;
        if (override.handling != null && override.handling.weaponVfx != null) {
            motionTrail = override.handling.weaponVfx;
        }
        if (motionTrail == null) return;

        Minecraft mc = Minecraft.getInstance();
        boolean isFirstPerson = !InventoryRenderFlag.isRenderingInventory
                && !ShaderHelper.isShadowPass()
                && entity == mc.player
                && (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                    || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    || FirstPersonMode.isFirstPersonPass()
                    || mc.options.getCameraType().isFirstPerson());

        BakedModel model = mc.getItemRenderer().getModel(
                stack, entity.level(), entity, entity.getId() + displayContext.ordinal()
        );
        if (model == null) return;

        WeaponAnalyzerCache.WeaponAnalysis analysis = WeaponAnalyzerCache.getAnalysis(stack);
        ModelEndpoints endpoints = resolveFullModelEndpoints(model, analysis);

        poseStack.pushPose();

        if (applyWeaponTransforms) {
            WeaponRenderTransformHelper.applyTransforms(entity, stack, isLeftHand, poseStack, isFirstPerson);
        }

        model.getTransforms().getTransform(displayContext).apply(isLeftHand, poseStack);
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        Matrix4f matrix = poseStack.last().pose();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

        Vector4f startRel = new Vector4f(endpoints.base, 1.0f).mul(matrix);
        Vector4f endRel = new Vector4f(endpoints.tip, 1.0f).mul(matrix);

        Vector3f worldTrailStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                .add((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
        Vector3f worldTrailEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                .add((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);

        poseStack.popPose();

        DynamicMotionTrailManager.updateWeaponMotion(
                entity,
                stack,
                isLeftHand,
                worldTrailStart,
                worldTrailEnd,
                motionTrail,
                analysis.color
        );
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        if (edge1 <= edge0) {
            return x >= edge1 ? 1.0f : 0.0f;
        }
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    public static Vector3f toEntityLocalSpace(Vector3f worldPoint, Vector3f entityOrigin, float entityYaw) {
        Vector3f rel = new Vector3f(worldPoint).sub(entityOrigin);
        float yawRad = (float) Math.toRadians(-entityYaw);
        float cos = (float) Math.cos(yawRad);
        float sin = (float) Math.sin(yawRad);
        return new Vector3f(
                rel.x * cos - rel.z * sin,
                rel.y,
                rel.x * sin + rel.z * cos
        );
    }
}
