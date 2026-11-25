package net.dndats.hackersandslashers.impl.combat.resources;

import net.minecraft.resources.ResourceLocation;

/**
 * Immutable rule redirecting reads, restores, and consumptions of one resource pool
 * into another registered pool with an optional conversion multiplier and HUD suppression flag.
 *
 * @param sourceId       Source resource ID being wrapped (e.g. {@code hackersandslashers:energy}).
 * @param targetId       Destination resource ID (e.g. {@code parcool:stamina}).
 * @param conversionScale Multiplier applied when translating source units into destination units.
 * @param hideDefaultHud Whether the source mod's default HUD overlay should hide while redirect is active.
 */
public record ResourceRedirectRule(
        ResourceLocation sourceId,
        ResourceLocation targetId,
        double conversionScale,
        boolean hideDefaultHud
) {
    public ResourceRedirectRule {
        conversionScale = (Double.isFinite(conversionScale) && conversionScale > 0.0) ? conversionScale : 1.0;
    }
}
