package net.dndats.hackersandslashers.impl.tooltips;

import java.util.List;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record StatTooltipComponent(List<TooltipElement> elements) implements TooltipComponent {

}
