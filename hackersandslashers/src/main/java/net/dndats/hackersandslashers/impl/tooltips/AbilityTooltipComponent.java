package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record AbilityTooltipComponent(String iconSource, String title, String description) implements TooltipComponent {

}

