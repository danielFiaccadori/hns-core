package net.dndats.hackersandslashers.api.item;

import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.api.manager.CriticalManager;
import net.dndats.hackersandslashers.api.manager.CriticalStats;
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

        if (player != null) {
            boolean isShiftHeld = Screen.hasShiftDown();

            int attributeEndIndex = tooltip.size();

            if (ItemHelper.isMeleeWeapon(item)) {
                tooltip.add(attributeEndIndex, Component.literal(""));
                addCriticalInfo(tooltip, item, player, isShiftHeld);
                addStaggerInfo(tooltip, item, player);
                if (!isShiftHeld) {
                    tooltip.add(Component.literal(""));
                    tooltip.add(Component.literal("§8§oHold [Shift] for details"));
                }
            } else {
                tooltip.add(attributeEndIndex, Component.literal(""));
                addCriticalInfo(tooltip, item, player, isShiftHeld);
            }
        }
    }

    public static void addCriticalInfo(List<Component> tooltip, ItemStack item, Player player, boolean isShiftHeld) {
        if (ItemHelper.isMeleeWeapon(item) || ItemHelper.isRangedWeapon(item)) {
            CriticalStats stats = CriticalManager.calculateCriticalStats(item, player);
            float critMultiplier = CriticalManager.getTotalWeaponCriticalMultiplier(item, player);
            tooltip.add(Component.literal("§l§6 Critical Power:§r§e " + critMultiplier + "x"));

            if (isShiftHeld) {
                tooltip.add(Component.literal("§8├ Base: " + (stats.baseMultiplier + stats.attackSpeedFactor)));
                tooltip.add(Component.literal("§8├ Category Bonus: +" + stats.categoryBonus));
                tooltip.add(Component.literal("§8└ Enchantment Bonus: x" + stats.sharpnessBonus));
            }
        }
    }

    public static void addStaggerInfo(List<Component> tooltip, ItemStack item, Player player) {
        if (ItemHelper.isParryItem(item) && ItemHelper.isMeleeWeapon(item)) {
            double duration = Parry.getStunDurationTicks(item, player) / 20.0;
            double cooldown = Parry.getCooldown(player) / 20.0;
            tooltip.add(Component.literal(" §l§6Stagger:§r§e " + duration + "s" + "§8 (⌛" + cooldown + "s)"));
        }
    }


}
