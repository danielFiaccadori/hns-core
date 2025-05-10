package net.dndats.hackersandslashers.api.tooltips;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.api.manager.DamageManager;
import net.dndats.hackersandslashers.api.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class TooltipBuilder {

    public static void buildTooltip(@NotNull ItemTooltipEvent event) {
        if (ItemHelper.isMeleeWeapon(event.getItemStack()) || ItemHelper.isRangedWeapon(event.getItemStack())) {
            ItemStack item = event.getItemStack();
            List<Component> tooltip = event.getToolTip();
            Player player = event.getEntity();

            if (!tooltip.isEmpty()) {
                Component originalName = tooltip.getFirst();

                if (ItemHelper.isRangedWeapon(item)) {
                    tooltip.set(0, Component.literal("\uD83C\uDFF9 ").append(originalName));
                } else if (ItemHelper.isMeleeWeapon(item)) {
                    tooltip.set(0, Component.literal("\uD83D\uDDE1 ").append(originalName));
                }
            }

            if (player != null) {
                boolean isShiftHeld = Screen.hasShiftDown();

                int attributeEndIndex = tooltip.size();

                if (ItemHelper.isMeleeWeapon(item)) {
                    tooltip.add(attributeEndIndex, Component.literal(""));
                    addCriticalInfo(tooltip, item, player, isShiftHeld);
                    addStaggerInfo(tooltip, item, player, isShiftHeld);
                    addArmorPenetrationInfo(tooltip, item, player);

                    if (!isShiftHeld) {
                        tooltip.add(Component.literal(""));
                        tooltip.add(Component.literal("§8§oHold [Shift] for details"));
                    }
                } else {
                    tooltip.add(attributeEndIndex, Component.literal(""));
                    addCriticalInfo(tooltip, item, player, isShiftHeld);
                    addArmorPenetrationInfo(tooltip, item, player);
                    tooltip.add(Component.literal(""));

                    if (!isShiftHeld) {
                        tooltip.add(Component.literal(""));
                        tooltip.add(Component.literal("§8§oHold [Shift] for details"));
                    }
                }
            }
        }
    }

    public static void addCriticalInfo(List<Component> tooltip, ItemStack item, Player player, boolean isShiftHeld) {
        if (ItemHelper.isMeleeWeapon(item) || ItemHelper.isRangedWeapon(item)) {
            CriticalStats stats = DamageManager.calculateCriticalStats(item, player);
            float critMultiplier = stats.getFinalRounded();
            if (critMultiplier != 1) {
                tooltip.add(Component.literal("§l§6 Critical Power:§r§e " + critMultiplier + "x"));
                if (isShiftHeld) {
                    if (stats.enchantmentBonus != 1) {
                        tooltip.add(Component.literal("§8└ Enchantment Bonus: " + stats.round(stats.enchantmentBonus) + "x"));
                    }
                }
            }
        }
    }

    public static void addArmorPenetrationInfo(List<Component> tooltip, ItemStack item, Player player) {
        if (ItemHelper.isMeleeWeapon(item) || ItemHelper.isRangedWeapon(item)) {
            float armorPen = DamageManager.getArmorPenetrationValue(item, player);
            float lethality = DamageManager.getLethalityValue(item, player);

            if (armorPen > 0 || lethality > 0) {

                if (armorPen > 0) {
                    tooltip.add(Component.literal("§c Armor Penetration: " + (int) armorPen + "%"));
                }

                if (lethality > 0) {
                    tooltip.add(Component.literal("§c Lethality: " + (int) lethality));
                }
            }

        }
    }

    public static void addStaggerInfo(List<Component> tooltip, ItemStack item, Player player, boolean isShiftHeld) {
        if (ItemHelper.isParryItem(item)) {

            double duration = Parry.getParryStats(item, player).staggerDuration / 20.0;
            double cooldown = Parry.getParryStats(item, player).parryCooldown / 20.0;
            double posture = PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE);
            float attackDamage = ItemHelper.getAttackDamage(item, player);

            tooltip.add(Component.literal(" §l§6Stagger:§r§e " + duration + "s" + "§8 (⌛" + cooldown + "s)"));
            if (isShiftHeld && HackersAndSlashers.serverConfig.should_parry_fail) {
                tooltip.add(Component.literal("§8└ Blocks up to " + (posture + attackDamage) + " damage"));
            }
        }
    }


}
