package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public record WeaponHeaderTooltipComponent(ItemStack stack, Component name, String category) implements TooltipComponent {
}
