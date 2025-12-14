package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public record StatTooltipComponent(ItemStack stack, Player player) implements TooltipComponent {

}
