package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record CustomTextTooltipComponent(Component text, int extraVerticalPadding) implements TooltipComponent {

    public CustomTextTooltipComponent(Component text) {
        this(text, 0);
    }
}
