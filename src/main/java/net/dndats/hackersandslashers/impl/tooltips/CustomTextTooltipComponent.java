package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * A tooltip data component representing a styled text line that respects custom horizontal margins.
 */
public record CustomTextTooltipComponent(Component text, int extraVerticalPadding) implements TooltipComponent {

    public CustomTextTooltipComponent(Component text) {
        this(text, 0);
    }
}
