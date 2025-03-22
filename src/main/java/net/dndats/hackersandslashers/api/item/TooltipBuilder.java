package net.dndats.hackersandslashers.api.item;

import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.api.manager.CriticalManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class TooltipBuilder {

    public static void buildTooltip(@NotNull ItemTooltipEvent event) {
        ItemStack item = event.getItemStack();
        List<Component> tooltip = event.getToolTip();
        Player player = event.getEntity();

        boolean isShiftHeld = Screen.hasShiftDown();

        int attributeEndIndex = tooltip.size();

        if (ItemHelper.isMeleeWeapon(item)) {
            tooltip.add(attributeEndIndex, Component.literal(""));
            if (isShiftHeld) {
                if (ItemHelper.isParryItem(item)) {
                    tooltip.add(attributeEndIndex + 1, Component.literal(" §l§6Staggering:§r§e "
                            + ((double) Parry.getStunDurationTicks(item, player) / 20) + "s"
                            + "§8 (⌛" + ((double) Parry.getCooldown(player) / 20 + "s)")));
                }
                tooltip.add(attributeEndIndex + 1, Component.literal(" §l§6\uD83D\uDDE1 Critical power:§r§e " + CriticalManager.getWeaponCriticalMultiplier(item, player) + "x"));
            } else {
                tooltip.add(attributeEndIndex + 1, Component.literal("§8§oHold [Shift] for details"));
            }
        } else {
            tooltip.add(attributeEndIndex, Component.literal(""));
            if (isShiftHeld) {
                tooltip.add(attributeEndIndex + 1, Component.literal(" §l§6\uD83C\uDFF9 Critical power:§r§e " + CriticalManager.getWeaponCriticalMultiplier(item, player) + "x"));
            } else {
                tooltip.add(attributeEndIndex + 1, Component.literal("§8§oHold [Shift] for details"));
            }
        }
    }

}
