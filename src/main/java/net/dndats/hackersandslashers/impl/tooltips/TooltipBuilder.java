package net.dndats.hackersandslashers.impl.tooltips;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item.getItem());
                WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemId);

                if (override != null && override.weaponDisplayIcon != null) {
                    tooltip.set(0, Component.literal(override.weaponDisplayIcon + " ").append(originalName));
                } else {
                    if (ItemHelper.isRangedWeapon(item)) {
                        tooltip.set(0, Component.literal("\uD83C\uDFF9 ").append(originalName));
                    } else if (ItemHelper.isMeleeWeapon(item)) {
                        tooltip.set(0, Component.literal("\uD83D\uDDE1 ").append(originalName));
                    }
                }
            }

            if (player != null) {
                boolean isShiftHeld = Screen.hasShiftDown();
                boolean showShiftHint = false;

                int attributeEndIndex = tooltip.size();
                tooltip.add(attributeEndIndex, Component.literal(""));

                if (ItemHelper.isMeleeWeapon(item)) {
                    showShiftHint |= addCriticalInfo(tooltip, item, player, isShiftHeld);

                    if (ItemHelper.isParryItem(item)) {
                        showShiftHint |= addStaggerInfo(tooltip, item, player, isShiftHeld);
                    }

                    addArmorPenetrationInfo(tooltip, item, player);

                    if (!isShiftHeld && showShiftHint) {
                        tooltip.add(Component.literal(""));
                        tooltip.add(Component.literal("§8§oHold [Shift] for details"));
                    }

                } else {
                    showShiftHint |= addCriticalInfo(tooltip, item, player, isShiftHeld);
                    addArmorPenetrationInfo(tooltip, item, player);

                    if (!isShiftHeld && showShiftHint) {
                        tooltip.add(Component.literal(""));
                        tooltip.add(Component.literal("§8§oHold [Shift] for details"));
                    }
                }
            }
        }
    }

    public static boolean addCriticalInfo(List<Component> tooltip, ItemStack item, Player player, boolean isShiftHeld) {
        if (ItemHelper.isMeleeWeapon(item) || ItemHelper.isRangedWeapon(item)) {
            CriticalStats stats = DamageManager.calculateCriticalStats(item, player);
            float critMultiplier = stats.getFinalRounded();
            boolean hasExtra = false;

            if (critMultiplier != 1) {
                tooltip.add(Component.literal("§l§6 Critical Power:§r§e " + critMultiplier + "x"));

                if (isShiftHeld && stats.enchantmentBonus != 1) {
                    tooltip.add(Component.literal("§8└ Enchantment Bonus: " + stats.round(stats.enchantmentBonus) + "x"));
                }

                hasExtra = stats.enchantmentBonus != 1;
            }

            return hasExtra;
        }
        return false;
    }

    public static void addArmorPenetrationInfo(List<Component> tooltip, ItemStack item, Player player) {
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

    public static boolean addStaggerInfo(List<Component> tooltip, ItemStack item, Player player, boolean isShiftHeld) {
        if (ItemHelper.isParryItem(item)) {
            var stats = Parry.getParryStats(item, player);

            double duration = stats.staggerDuration / 20.0;
            double cooldown = stats.parryCooldown / 20.0;
            double posture = PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE);
            float attackDamage = ItemHelper.getAttackDamage(item, player);

            tooltip.add(Component.literal("§l§6 Stagger:§r§e " + duration + "s" + "§8 (⌛" + cooldown + "s)"));

            if (isShiftHeld && HackersAndSlashers.serverConfig.should_parry_fail) {
                tooltip.add(Component.literal("§8└ Blocks up to " + (posture + attackDamage) + " damage"));
                return true;
            }

            return HackersAndSlashers.serverConfig.should_parry_fail;
        }
        return false;
    }
}
