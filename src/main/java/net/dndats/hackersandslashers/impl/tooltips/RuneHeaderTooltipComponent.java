package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * Tooltip data component for rune items, carrying the header title,
 * the resolved decorator texture, color modifier, and minimum tooltip width for centering.
 */
public record RuneHeaderTooltipComponent(
        Component title,
        ResourceLocation decoratorTexture,
        int color,
        int minTooltipWidth
) implements TooltipComponent {
}
