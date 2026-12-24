package net.dndats.hackersandslashers.scripting.enums;

import java.util.Locale;

public enum HitType {
    SLASH(3.0, 1.0, 1.5, 1.0, RootMotionBehavior.CAMERA_RELATIVE),
    SPIN(3.0, 1.0, 3.0, 0.0, RootMotionBehavior.GROUNDED_REALISTIC),
    THRUST(0.5, 0.5, 3.0, 2.0, RootMotionBehavior.CAMERA_RELATIVE),
    SLAM(0.7, 0.7, 2.0, 1.5, RootMotionBehavior.GROUNDED_REALISTIC),
    ON_HIT(0, 0, 0, 0, RootMotionBehavior.CAMERA_RELATIVE),
    NONE(0, 0, 0, 0, RootMotionBehavior.NONE);

    public enum RootMotionBehavior {
        CAMERA_RELATIVE,
        GROUNDED_REALISTIC,
        NONE
    }

    public enum VerticalAimMode {
        ARMS_PIVOT,
        THRUST_SINGLE_ARM,
        LOCKED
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

    public boolean followsCameraPitch() {
        return this.rootMotionBehavior == RootMotionBehavior.CAMERA_RELATIVE;
    }

    public boolean usesGroundedJumpPhysics() {
        return this.rootMotionBehavior == RootMotionBehavior.GROUNDED_REALISTIC;
    }

    public boolean locksVerticalAim() {
        return this == SLAM || this == SPIN;
    }

    public VerticalAimMode getVerticalAimMode() {
        if (locksVerticalAim()) {
            return VerticalAimMode.LOCKED;
        }
        return this == THRUST ? VerticalAimMode.THRUST_SINGLE_ARM : VerticalAimMode.ARMS_PIVOT;
    }

    public boolean locksBodyAlignment() {
        return this == SLAM || this == SPIN;
    }

    public boolean locksTrailYaw() {
        return this == SLASH || this == SPIN;
    }

    public boolean usesFirstPersonArcTrail() {
        return this == SLASH || this == SPIN || this == SLAM || this == ON_HIT;
    }

    public boolean supportsTrailMirroring() {
        return this == SLASH || this == SPIN || this == ON_HIT;
    }

    public boolean supportsSweepingEdge() {
        return this == SLASH || this == SPIN;
    }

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
