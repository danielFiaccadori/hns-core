package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.function.Predicate;

public class CollisionCapsuleMathHelper {

    public record InterpolatedSegment(Vector3f base, Vector3f tip) {}

    public static Vector3f slerp(Vector3f start, Vector3f end, Vector3f pivot, float t) {
        Vector3f startRel = new Vector3f(start).sub(pivot);
        Vector3f endRel = new Vector3f(end).sub(pivot);

        float startLen = startRel.length();
        float endLen = endRel.length();

        if (startLen < 0.001f || endLen < 0.001f) {
            return new Vector3f(start).lerp(end, t);
        }

        startRel.normalize();
        endRel.normalize();

        Quaternionf rot = new Quaternionf().rotationTo(startRel, endRel);
        Quaternionf interpRot = new Quaternionf().slerp(rot, t);

        Vector3f interpRel = new Vector3f(startRel).rotate(interpRot);

        float interpLen = startLen + (endLen - startLen) * t;
        interpRel.mul(interpLen);

        return new Vector3f(pivot).add(interpRel);
    }

    public static double distancePointToAABB(Vector3f point, AABB aabb) {
        double dx = Math.max(0, Math.max(aabb.minX - point.x(), point.x() - aabb.maxX));
        double dy = Math.max(0, Math.max(aabb.minY - point.y(), point.y() - aabb.maxY));
        double dz = Math.max(0, Math.max(aabb.minZ - point.z(), point.z() - aabb.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static double distancePointToAABB(Vec3 point, AABB aabb) {
        double dx = Math.max(0, Math.max(aabb.minX - point.x, point.x - aabb.maxX));
        double dy = Math.max(0, Math.max(aabb.minY - point.y, point.y - aabb.maxY));
        double dz = Math.max(0, Math.max(aabb.minZ - point.z, point.z - aabb.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static AABB calculateSweptBoundingBox(Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4) {
        double minX = Math.min(Math.min(p1.x, p2.x), Math.min(p3.x, p4.x));
        double minY = Math.min(Math.min(p1.y, p2.y), Math.min(p3.y, p4.y));
        double minZ = Math.min(Math.min(p1.z, p2.z), Math.min(p3.z, p4.z));
        double maxX = Math.max(Math.max(p1.x, p2.x), Math.max(p3.x, p4.x));
        double maxY = Math.max(Math.max(p1.y, p2.y), Math.max(p3.y, p4.y));
        double maxZ = Math.max(Math.max(p1.z, p2.z), Math.max(p3.z, p4.z));
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static AABB calculateSweptBoundingBox(
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            Vector3f pivot,
            boolean isDetached
    ) {
        if (isDetached) {
            return calculateSweptBoundingBox(lastBase, lastTip, currentBase, currentTip);
        }

        double minX = Math.min(Math.min(lastBase.x, lastTip.x), Math.min(currentBase.x, currentTip.x));
        double minY = Math.min(Math.min(lastBase.y, lastTip.y), Math.min(currentBase.y, currentTip.y));
        double minZ = Math.min(Math.min(lastBase.z, lastTip.z), Math.min(currentBase.z, currentTip.z));
        double maxX = Math.max(Math.max(lastBase.x, lastTip.x), Math.max(currentBase.x, currentTip.x));
        double maxY = Math.max(Math.max(lastBase.y, lastTip.y), Math.max(currentBase.y, currentTip.y));
        double maxZ = Math.max(Math.max(lastBase.z, lastTip.z), Math.max(currentBase.z, currentTip.z));

        // Sample arc intermediate points (t=0.25, t=0.5, t=0.75) to encompass the outward bow of fast swings
        InterpolatedSegment mid1 = interpolateBladeSegment(lastBase, lastTip, currentBase, currentTip, pivot, 0.25f, false);
        InterpolatedSegment mid2 = interpolateBladeSegment(lastBase, lastTip, currentBase, currentTip, pivot, 0.50f, false);
        InterpolatedSegment mid3 = interpolateBladeSegment(lastBase, lastTip, currentBase, currentTip, pivot, 0.75f, false);

        Vector3f[] samples = new Vector3f[] {
                mid1.base(), mid1.tip(),
                mid2.base(), mid2.tip(),
                mid3.base(), mid3.tip()
        };

        for (Vector3f pt : samples) {
            minX = Math.min(minX, pt.x);
            minY = Math.min(minY, pt.y);
            minZ = Math.min(minZ, pt.z);
            maxX = Math.max(maxX, pt.x);
            maxY = Math.max(maxY, pt.y);
            maxZ = Math.max(maxZ, pt.z);
        }

        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static InterpolatedSegment interpolateBladeSegment(
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            Vector3f pivot,
            float t,
            boolean isDetached
    ) {
        Vector3f baseInterp;
        Vector3f tipInterp;
        if (isDetached) {
            baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
            tipInterp = new Vector3f(lastTip).lerp(currentTip, t);
        } else {
            baseInterp = slerp(lastBase, currentBase, pivot, t);
            tipInterp = slerp(lastTip, currentTip, pivot, t);
        }
        return new InterpolatedSegment(baseInterp, tipInterp);
    }

    public static Optional<Vec3> testSegmentCapsuleAgainstAABB(
            Vector3f base,
            Vector3f tip,
            float capsuleRadius,
            AABB targetBox,
            Predicate<Vector3f> lineOfSightValidator
    ) {
        float length = base.distance(tip);
        float stepDist = Math.max(0.01f, capsuleRadius * 0.5f);
        int sphereSteps = Math.max(2, (int) (length / stepDist));

        for (int j = 0; j <= sphereSteps; j++) {
            float alpha = j / (float) sphereSteps;
            Vector3f sphereCenter = new Vector3f(base).lerp(tip, alpha);

            if (distancePointToAABB(sphereCenter, targetBox) <= capsuleRadius) {
                if (lineOfSightValidator == null || lineOfSightValidator.test(sphereCenter)) {
                    return Optional.of(new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z));
                }
            }
        }
        return Optional.empty();
    }

    public static Optional<Vec3> sweepCapsuleAgainstAABB(
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            Vector3f pivot,
            boolean isDetached,
            float capsuleRadius,
            AABB targetBox,
            Predicate<Vector3f> lineOfSightValidator
    ) {
        // Primary Arc Sweep
        float tipDistance = lastTip.distance(currentTip);
        int arcSteps = Math.max(3, (int) (tipDistance / 0.15f));

        for (int i = 0; i <= arcSteps; i++) {
            float t = i / (float) arcSteps;
            InterpolatedSegment segment = interpolateBladeSegment(lastBase, lastTip, currentBase, currentTip, pivot, t, isDetached);
            Optional<Vec3> hit = testSegmentCapsuleAgainstAABB(segment.base(), segment.tip(), capsuleRadius, targetBox, lineOfSightValidator);
            if (hit.isPresent()) {
                return hit;
            }
        }

        // Secondary Longitudinal Fallback Sweep
        float bladeLength = currentBase.distance(currentTip);
        int lengthSteps = Math.max(3, (int) (bladeLength / 0.15f));

        for (int i = 0; i <= lengthSteps; i++) {
            float t = i / (float) lengthSteps;
            Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
            Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);

            Optional<Vec3> hit = testSegmentCapsuleAgainstAABB(lastInterp, currentInterp, capsuleRadius, targetBox, lineOfSightValidator);
            if (hit.isPresent()) {
                return hit;
            }
        }

        return Optional.empty();
    }

    public static Optional<Vec3> sweepSegmentClipAABB(
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            Vector3f pivot,
            boolean isDetached,
            AABB blockAABB
    ) {
        float tipDistance = lastTip.distance(currentTip);
        int arcSteps = Math.max(3, (int) (tipDistance / 0.15f));

        for (int i = 0; i <= arcSteps; i++) {
            float t = i / (float) arcSteps;
            InterpolatedSegment segment = interpolateBladeSegment(lastBase, lastTip, currentBase, currentTip, pivot, t, isDetached);
            Optional<Vec3> clip = blockAABB.clip(
                    new Vec3(segment.base().x, segment.base().y, segment.base().z),
                    new Vec3(segment.tip().x, segment.tip().y, segment.tip().z)
            );
            if (clip.isPresent()) {
                return clip;
            }
        }

        float bladeLength = currentBase.distance(currentTip);
        int lengthSteps = Math.max(3, (int) (bladeLength / 0.15f));

        for (int i = 0; i <= lengthSteps; i++) {
            float t = i / (float) lengthSteps;
            Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
            Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);
            Optional<Vec3> clip = blockAABB.clip(
                    new Vec3(lastInterp.x, lastInterp.y, lastInterp.z),
                    new Vec3(currentInterp.x, currentInterp.y, currentInterp.z)
            );
            if (clip.isPresent()) {
                return clip;
            }
        }

        return Optional.empty();
    }

    public static Vector3f calculateThrustLateralVector(Vector3f base, Vector3f tip, float halfWidth) {
        Vector3f forward = new Vector3f(tip).sub(base);
        if (forward.lengthSquared() < 1e-6f) {
            return new Vector3f(halfWidth, 0.0f, 0.0f);
        }
        forward.normalize();
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f);
        if (Math.abs(forward.dot(up)) > 0.99f) {
            up.set(1.0f, 0.0f, 0.0f);
        }
        return new Vector3f(forward).cross(up).normalize().mul(halfWidth);
    }

    public static Vector3f[] calculateThrustQuadVertices(Vector3f base, Vector3f tip, float halfWidth) {
        Vector3f lateral = calculateThrustLateralVector(base, tip, halfWidth);
        return new Vector3f[] {
            new Vector3f(base).add(lateral),
            new Vector3f(tip).add(lateral),
            new Vector3f(tip).sub(lateral),
            new Vector3f(base).sub(lateral)
        };
    }

    /**
     * Computes the normalized physical attack tangent at the blade contact point by interpolating
     * between the previous and current blade segments at the contact fraction {@code u}.
     */
    public static Vector3f computeContactTangent(
            @Nullable Vector3f lastBase,
            @Nullable Vector3f lastTip,
            @Nullable Vector3f currentBase,
            @Nullable Vector3f currentTip,
            @Nullable Vec3 contactPos
    ) {
        if (currentBase != null && currentTip != null) {
            Vector3f bladeAxis = new Vector3f(currentTip).sub(currentBase);
            float bladeLenSq = bladeAxis.lengthSquared();
            float u = 1.0f;
            if (contactPos != null && bladeLenSq >= 1.0e-6f) {
                float dx = (float) contactPos.x - currentBase.x;
                float dy = (float) contactPos.y - currentBase.y;
                float dz = (float) contactPos.z - currentBase.z;
                u = Mth.clamp((dx * bladeAxis.x + dy * bladeAxis.y + dz * bladeAxis.z) / bladeLenSq, 0.0f, 1.0f);
            }

            if (lastBase != null && lastTip != null) {
                Vector3f prevPoint = new Vector3f(lastBase).lerp(lastTip, u);
                Vector3f currPoint = new Vector3f(currentBase).lerp(currentTip, u);
                Vector3f tangent = currPoint.sub(prevPoint);
                if (tangent.lengthSquared() >= 1.0e-6f) {
                    return tangent.normalize();
                }
            }

            if (lastTip != null) {
                Vector3f tipDelta = new Vector3f(currentTip).sub(lastTip);
                if (tipDelta.lengthSquared() >= 1.0e-6f) {
                    return tipDelta.normalize();
                }
            }

            if (bladeLenSq >= 1.0e-6f) {
                return bladeAxis.normalize();
            }
        } else if (lastTip != null && currentTip != null) {
            Vector3f tipDelta = new Vector3f(currentTip).sub(lastTip);
            if (tipDelta.lengthSquared() >= 1.0e-6f) {
                return tipDelta.normalize();
            }
        }

        return new Vector3f(0.0f, 0.0f, 1.0f);
    }
}
