package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

public enum HitType {
    SLASH(3.0, 1.0, 1.5, 1.0, RootMotionBehavior.CAMERA_RELATIVE),
    SPIN(3.0, 1.0, 3.0, 0.0, RootMotionBehavior.GROUNDED_REALISTIC),
    THRUST(0.5, 0.5, 3.0, 2.0, RootMotionBehavior.CAMERA_RELATIVE),
    SLAM(0.7, 0.7, 2.0, 1.5, RootMotionBehavior.GROUNDED_REALISTIC),
    ON_HIT(0, 0, 0, 0, RootMotionBehavior.CAMERA_RELATIVE),
    NONE(0, 0, 0, 0, RootMotionBehavior.NONE);

    /**
     * Defines how root motion behaves during attacks of a given {@link HitType}.
     */
    public enum RootMotionBehavior {
        /** Rotates translation with both camera yaw and pitch and allows free airborne root-motion jumps. */
        CAMERA_RELATIVE,
        /** Ignores camera pitch and adapts vertical jumps/descents realistically against the ground below. */
        GROUNDED_REALISTIC,
        NONE
    }

    public final double width;
    public final double height;
    public final double depth;
    public final double forwardOffset;
    public final RootMotionBehavior rootMotionBehavior;

    HitType(double width, double height, double depth, double forwardOffset, RootMotionBehavior rootMotionBehavior) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.forwardOffset = forwardOffset;
        this.rootMotionBehavior = rootMotionBehavior;
    }

    /**
     * Returns whether root motion for this hit type pitches vertically with the player's camera view.
     */
    public boolean followsCameraPitch() {
        return this.rootMotionBehavior == RootMotionBehavior.CAMERA_RELATIVE;
    }

    /**
     * Returns whether vertical root motion for this hit type adapts realistically to jumps, falls, and ground height.
     */
    public boolean usesGroundedJumpPhysics() {
        return this.rootMotionBehavior == RootMotionBehavior.GROUNDED_REALISTIC;
    }

    /**
     * Returns whether vertical camera pitch adjustment on player torso bones is disabled for this hit type.
     */
    public boolean locksVerticalAim() {
        return this == SLAM || this == SPIN;
    }

    /**
     * Returns whether head-yaw body alignment is suppressed so the animation's own body rotation stays clean.
     */
    public boolean locksBodyAlignment() {
        return this == SLAM || this == SPIN;
    }

    /**
     * Returns whether rendered swing trail ribbons stay anchored in horizontal world yaw rather than rotating with the camera.
     */
    public boolean locksTrailYaw() {
        return this == SLASH || this == SPIN;
    }

    /**
     * Returns whether first-person weapon rendering generates swing arc ribbons for this hit type.
     */
    public boolean usesFirstPersonArcTrail() {
        return this == SLASH || this == SPIN || this == SLAM || this == ON_HIT;
    }

    /**
     * Returns whether swing trail rendering mirrors texture orientation according to swing direction.
     */
    public boolean supportsTrailMirroring() {
        return this == SLASH || this == SPIN || this == ON_HIT;
    }

    /**
     * Returns whether attacks of this hit type can trigger the vanilla Sweeping Edge sweep effect.
     */
    public boolean supportsSweepingEdge() {
        return this == SLASH || this == SPIN;
    }

    /**
     * Computes the default UV reference arc length for weapon trails based on the strike geometry and weapon reach.
     */
    public float computeDefaultTrailArcLength(float reach) {
        return switch (this) {
            case SPIN -> reach * 6.0f;
            case SLASH -> reach * 2.1f;
            default -> 3.0f;
        };
    }

    public static HitType fromString(String hitTypeStr) {
        if (hitTypeStr == null) return SLASH;
        String upper = hitTypeStr.toUpperCase(Locale.ROOT).trim();
        if ("SMASH".equals(upper) || "BLUNT".equals(upper)) {
            return SLAM;
        }
        try {
            return valueOf(upper);
        } catch (IllegalArgumentException e) {
            return SLASH;
        }
    }

    /**
     * Intelligently infers an appropriate hitbox HitType from an animation/move ID string.
     * Serves as an engine fallback when a combo step or datapack omits explicit hitType configuration.
     *
     * @param moveId The animation or move resource identifier.
     * @return The inferred HitType enum value, defaulting to SLASH.
     */
    public static HitType inferFromMoveId(String moveId) {
        if (moveId == null) return SLASH;
        String lower = moveId.toLowerCase(Locale.ROOT);
        if (lower.contains("spin") || lower.contains("whirlwind")) {
            return SPIN;
        }
        if (lower.contains("thrust") || lower.contains("stab") || lower.contains("pierce")) {
            return THRUST;
        }
        if (lower.contains("slam") || lower.contains("smash") || lower.contains("bash") || lower.contains("blunt")) {
            return SLAM;
        }
        if (lower.contains("fist") || lower.contains("punch") || lower.contains("shield") || lower.contains("kick") || lower.contains("jab")) {
            return ON_HIT;
        }
        return SLASH;
    }
}
