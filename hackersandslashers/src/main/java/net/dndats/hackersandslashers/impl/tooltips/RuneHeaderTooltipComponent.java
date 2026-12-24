package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record RuneHeaderTooltipComponent(
        Component title,
        ResourceLocation decoratorTexture,
        int color,
        int minTooltipWidth
) implements TooltipComponent {
}
