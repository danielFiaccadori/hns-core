package net.dndats.hackersandslashers.client.effects.distortion;

/**
 * Defines the category and visual behavior of a screen-space distortion effect.
 */
public enum DistortionType {

    /**
     * Directional movement blur with an elliptical focal deadzone around the player and target,
     * triggered when connecting attacks during motion.
     */
    HITSTOP_MOTION_BLUR,

    /**
     * Ground planar blast distortion wave triggered by heavy impact or ground slams.
     */
    SHOCKWAVE,

    /**
     * Omnidirectional radial warp pulse (reserved for explosions, ultimate skills, etc.).
     */
    RADIAL_WARP
}
