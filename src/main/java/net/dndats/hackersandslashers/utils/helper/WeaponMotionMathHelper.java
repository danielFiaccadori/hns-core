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

/**
 * Mathematical helper providing vector analysis, kinematic decomposition,
 * adaptive blending (LERP/SLERP), and model-space quad anchoring for weapon motion trails.
 *
 * <p>All methods in this class are pure, stateless, and thread-safe.</p>
 */
public class WeaponMotionMathHelper {

    /** Minimum time delta in seconds to avoid division by zero or NaN velocities. */
    public static final float MIN_DELTA_SEC = 0.001f;

    /**
     * Kinematic analysis result for a weapon blade segment moving between two frames.
     *
     * @param angularVelocity Angular velocity in radians per second.
     * @param linearSpeed Linear speed of the weapon base/pivot in meters per second.
     * @param tipArcSpeed Rotational tip speed in meters per second along the circular arc.
     * @param effectiveSpeed Combined effective speed in meters per second.
     * @param spinRatio Ratio of rotational motion versus linear motion in the range [0.0, 1.0].
     * @param opacity Normalized opacity/alpha in the range [0.0, 1.0] derived from effective speed.
     */
    public record MotionAnalysis(
            float angularVelocity,
            float linearSpeed,
            float tipArcSpeed,
            float effectiveSpeed,
            float spinRatio,
            float opacity
    ) {}

    /**
     * Data holder representing the 3D blade base and tip in local model space [0..1].
     *
     * @param base Blade base position in model coordinates.
     * @param tip Blade tip position in model coordinates.
     */
    public record ModelEndpoints(Vector3f base, Vector3f tip) {}

    /**
     * Analyzes weapon motion between the previous frame and current frame in local entity space.
     *
     * @param lastBase Previous frame blade base position in entity-local space.
     * @param lastTip Previous frame blade tip position in entity-local space.
     * @param currentBase Current frame blade base position in entity-local space.
     * @param currentTip Current frame blade tip position in entity-local space.
     * @param deltaSec Elapsed time between frames in seconds.
     * @param minSpeed Minimum speed (m/s) required for opacity to begin fading in.
     * @param maxSpeed Speed (m/s) at which opacity reaches maximum (1.0).
     * @return Complete {@link MotionAnalysis} containing kinematic metrics and computed opacity.
     */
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

    /**
     * Resolves the exact visual base and tip of the weapon model in local quad coordinate space.
     *
     * <p>Inspects the {@link BakedModel} bounding box and extracts the blade start and tip positions
     * along the primary visual axis, ensuring the motion trail seamlessly extends from the actual
     * weapon texture rather than an approximated hand offset.</p>
     *
     * @param model The baked model of the item.
     * @param analysis Heuristic weapon analysis containing blade ratios.
     * @return {@link ModelEndpoints} with base and tip vectors in model quad space.
     */
    /**
     * Resolves the entire visual model endpoints (root pommel to tip) in local quad coordinate space.
     * Used exclusively for non-attack weapon movement/spin trails so 100% of the physical model is captured.
     *
     * @param model The baked model of the item.
     * @param analysis Heuristic weapon analysis containing full model quad bounds.
     * @return {@link ModelEndpoints} with base and tip vectors spanning the entire weapon model.
     */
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

    /**
     * Captures and records a motion trail segment anchored directly to the weapon model's quad geometry.
     * Applies full model display transforms and weapon script offsets, ensuring sub-pixel alignment.
     *
     * @param entity The wielder of the weapon.
     * @param stack The weapon item stack.
     * @param isLeftHand True if held in offhand.
     * @param displayContext Item display perspective context.
     * @param poseStack PoseStack at the item rendering stage.
     * @param applyWeaponTransforms Whether to apply weapon script offsets/scale/inertia to the pose stack.
     */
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
        if (override.handling != null && override.handling.trailParticle != null) {
            motionTrail = override.handling.trailParticle;
        } else if (override.spinTrail != null) {
            motionTrail = override.spinTrail;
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

    /**
     * Standard Hermite smoothstep interpolation function.
     *
     * @param edge0 Lower edge threshold.
     * @param edge1 Upper edge threshold.
     * @param x Value to evaluate.
     * @return Smoothly interpolated value clamped in the range [0.0, 1.0].
     */
    public static float smoothstep(float edge0, float edge1, float x) {
        if (edge1 <= edge0) {
            return x >= edge1 ? 1.0f : 0.0f;
        }
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    /**
     * Transforms a world-space point into entity-relative coordinates rotated by the entity's horizontal body yaw.
     *
     * @param worldPoint Position vector in world coordinates.
     * @param entityOrigin Entity world position.
     * @param entityYaw Entity horizontal yaw in degrees.
     * @return Point in entity local space.
     */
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
