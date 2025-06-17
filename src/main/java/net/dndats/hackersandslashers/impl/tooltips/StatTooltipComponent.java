package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public class StatTooltipComponent implements TooltipComponent {

    public final ItemStack stack;
    public final Player player;

    public StatTooltipComponent(ItemStack stack, Player player) {
        this.stack = stack;
        this.player = player;
    }

}
