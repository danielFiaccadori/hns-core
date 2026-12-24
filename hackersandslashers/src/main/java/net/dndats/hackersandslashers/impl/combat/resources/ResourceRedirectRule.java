package net.dndats.hackersandslashers.impl.combat.resources;

import net.minecraft.resources.ResourceLocation;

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
