package net.dndats.hackersandslashers.client.effects.afterimage;

/**
 * Defines the visual category and rendering pipeline of an afterimage instance.
 */
public enum AfterimageType {

    /**
     * Ethereal invulnerability or dodge afterimage.
     * Uses flat color glow and bright silhouette shader.
     */
    DODGE,

    /**
     * High-speed combat flurry afterimage.
     * Uses translucent blending preserving true player skin and armor textures.
     */
    FLURRY
}

