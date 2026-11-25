package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * Tooltip data component carrying icon and text information for special ability blocks.
 *
 * @param iconSource  Raw icon source (ResourceLocation path or Base64 payload).
 * @param title       Title string of the ability, supporting formatting codes.
 * @param description Description text, potentially multi-line.
 */
public record AbilityTooltipComponent(String iconSource, String title, String description) implements TooltipComponent {

}

