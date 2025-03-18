package net.dndats.hackersandslashers.api.item;

import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

public class TooltipBuilder {

    public static void buildTooltip(ItemTooltipEvent event) {
        ItemStack item = event.getItemStack();
        List<Component> tooltip = event.getToolTip();
        Player player = event.getEntity();

        boolean isShiftHeld = Screen.hasShiftDown();

        int attributeEndIndex = tooltip.size();

        if (isShiftHeld) {
            tooltip.add(attributeEndIndex, Component.literal("\n §7§oStun duration: " + getTooltipParameters(item, player) + "s"));
        } else {
            tooltip.add(attributeEndIndex, Component.literal("\n §8[Hold Shift for details]"));
        }
    }

    private static float getTooltipParameters(ItemStack itemStack, Player player) {
        return (float) Parry.getStunDurationTicks(itemStack, player) / 20;
    }

}
