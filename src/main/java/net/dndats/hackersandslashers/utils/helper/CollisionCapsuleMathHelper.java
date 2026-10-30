package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Utility and mathematical helper providing generic collision capsule algorithms,
 * spherical linear interpolation (SLERP), distance calculations, and swept capsule tests
 * against Axis-Aligned Bounding Boxes (AABB).
 *
 * <p>All algorithms in this class are pure, stateless, and thread-safe.</p>
 */
public class CollisionCapsuleMathHelper {

    /**
     * An immutable representation of a 3D line segment defined by a base point and a tip point.
     *
     * @param base The starting position of the segment (e.g. blade hilt/base).
     * @param tip The ending position of the segment (e.g. blade tip).
     */
    public record InterpolatedSegment(Vector3f base, Vector3f tip) {}

    /**
     * Performs Spherical Linear Interpolation (SLERP) of a 3D position vector around an origin pivot.
     *
     * <p>The vector relative to the pivot is rotated along the great circle arc connecting
     * {@code start} and {@code end}, while linearly interpolating the radial distance from the pivot.</p>
     *
     * @param start The initial position vector at {@code t = 0}.
     * @param end The target position vector at {@code t = 1}.
     * @param pivot The origin pivot point around which rotation occurs (e.g. player eye position).
     * @param t The interpolation progress in the range {@code [0.0, 1.0]}.
     * @return The interpolated 3D position vector in world space.
     */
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

    /**
     * Calculates the minimum Euclidean distance between a 3D point and an Axis-Aligned Bounding Box (AABB).
     *
     * <p>If the point is contained within the volume of the bounding box, the return value is {@code 0.0}.</p>
     *
     * @param point The 3D point coordinate.
     * @param aabb The target bounding box.
     * @return The minimum distance in blocks from the point to the closest surface or interior of the AABB.
     */
    public static double distancePointToAABB(Vector3f point, AABB aabb) {
        double dx = Math.max(0, Math.max(aabb.minX - point.x(), point.x() - aabb.maxX));
        double dy = Math.max(0, Math.max(aabb.minY - point.y(), point.y() - aabb.maxY));
        double dz = Math.max(0, Math.max(aabb.minZ - point.z(), point.z() - aabb.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Calculates the minimum Euclidean distance between a 3D {@link Vec3} point and an Axis-Aligned Bounding Box (AABB).
     *
     * @param point The 3D point coordinate.
     * @param aabb The target bounding box.
     * @return The minimum distance in blocks from the point to the closest surface or interior of the AABB.
     */
    public static double distancePointToAABB(Vec3 point, AABB aabb) {
        double dx = Math.max(0, Math.max(aabb.minX - point.x, point.x - aabb.maxX));
        double dy = Math.max(0, Math.max(aabb.minY - point.y, point.y - aabb.maxY));
        double dz = Math.max(0, Math.max(aabb.minZ - point.z, point.z - aabb.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Computes the minimal Axis-Aligned Bounding Box (AABB) containing all four vertices
     * of a swept polygon formed across two time frames.
     *
     * @param p1 First corner vertex (previous blade base).
     * @param p2 Second corner vertex (previous blade tip).
     * @param p3 Third corner vertex (current blade base).
     * @param p4 Fourth corner vertex (current blade tip).
     * @return An {@link AABB} bounding all four points.
     */
    public static AABB calculateSweptBoundingBox(Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4) {
        double minX = Math.min(Math.min(p1.x, p2.x), Math.min(p3.x, p4.x));
        double minY = Math.min(Math.min(p1.y, p2.y), Math.min(p3.y, p4.y));
        double minZ = Math.min(Math.min(p1.z, p2.z), Math.min(p3.z, p4.z));
        double maxX = Math.max(Math.max(p1.x, p2.x), Math.max(p3.x, p4.x));
        double maxY = Math.max(Math.max(p1.y, p2.y), Math.max(p3.y, p4.y));
        double maxZ = Math.max(Math.max(p1.z, p2.z), Math.max(p3.z, p4.z));
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Computes the swept Axis-Aligned Bounding Box (AABB) taking into account rotational arc curvature.
     * Intermediate points along the spherical arc are sampled to prevent flat chord bounding boxes during fast swings.
     *
     * @param lastBase Base position in previous frame.
     * @param lastTip Tip position in previous frame.
     * @param currentBase Base position in current frame.
     * @param currentTip Tip position in current frame.
     * @param pivot Pivot coordinate for rotational interpolation.
     * @param isDetached If true, interpolates linearly without arc curvature.
     * @return An {@link AABB} bounding the entire swept arc volume.
     */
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


    /**
     * Interpolates a line segment between its previous and current frame positions.
     *
     * @param lastBase Base position in the previous frame.
     * @param lastTip Tip position in the previous frame.
     * @param currentBase Base position in the current frame.
     * @param currentTip Tip position in the current frame.
     * @param pivot Pivot coordinate for rotational interpolation.
     * @param t Progress factor {@code [0.0, 1.0]}.
     * @param isDetached If true, interpolates linearly; if false, rotates spherically around {@code pivot}.
     * @return The interpolated {@link InterpolatedSegment}.
     */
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

    /**
     * Tests a single line segment capsule against an AABB target.
     *
     * <p>The segment is discretized into overlapping spheres of radius {@code capsuleRadius}.
     * Each sphere center is evaluated for minimum distance to {@code targetBox}.</p>
     *
     * @param base Segment base position.
     * @param tip Segment tip position.
     * @param capsuleRadius Capsule cylinder/cap radius.
     * @param targetBox Target bounding box.
     * @param lineOfSightValidator Optional filter to validate whether the sphere has unoccluded line of sight.
     * @return An {@link Optional} with the hit position coordinates if a contact occurs, or empty otherwise.
     */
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

    /**
     * Sweeps a blade capsule across two animation frames and detects collisions against an AABB target.
     *
     * <p>This method executes two sweep passes:
     * <ol>
     *   <li><b>Arc Sweep:</b> Tests the sweep path over frame time intervals.</li>
     *   <li><b>Longitudinal Fallback:</b> Tests longitudinal interpolated slices to prevent clipping during severe lag spikes.</li>
     * </ol>
     * </p>
     *
     * @param lastBase Base position in the previous frame.
     * @param lastTip Tip position in the previous frame.
     * @param currentBase Base position in the current frame.
     * @param currentTip Tip position in the current frame.
     * @param pivot Pivot coordinate for rotational interpolation.
     * @param isDetached If true, interpolates linearly.
     * @param capsuleRadius Radius of the capsule volume.
     * @param targetBox Target bounding box.
     * @param lineOfSightValidator Optional predicate to validate line of sight (e.g. terrain occlusion).
     * @return An {@link Optional} containing the hit position if intercepted, or empty otherwise.
     */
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
        // 1. Primary Arc Sweep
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

        // 2. Secondary Longitudinal Fallback Sweep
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

    /**
     * Sweeps a line segment across two animation frames and tests for clipping intersections with a block AABB.
     *
     * @param lastBase Base position in previous frame.
     * @param lastTip Tip position in previous frame.
     * @param currentBase Base position in current frame.
     * @param currentTip Tip position in current frame.
     * @param pivot Pivot coordinate for rotational interpolation.
     * @param isDetached If true, interpolates linearly.
     * @param blockAABB Target block bounding box.
     * @return An {@link Optional} containing the surface clip point if intercepted, or empty otherwise.
     */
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
}
