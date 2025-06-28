package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

sealed public interface TooltipElement permits TooltipElement.ImageElement, TooltipElement.TextElement {
    record ImageElement(ResourceLocation texture, int width, int height) implements TooltipElement {}
    record TextElement(Component text) implements TooltipElement {}
}
