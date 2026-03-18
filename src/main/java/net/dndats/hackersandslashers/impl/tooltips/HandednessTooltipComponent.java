package net.dndats.hackersandslashers.impl.tooltips;

import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record HandednessTooltipComponent(WeaponHandedness handedness) implements TooltipComponent {
}
