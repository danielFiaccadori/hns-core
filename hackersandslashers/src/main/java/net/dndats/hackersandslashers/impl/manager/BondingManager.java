package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.WeaponBondingData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.Map;

public class BondingManager {

    public static void addWeaponExp(Player player, ItemStack weapon, int amount) {
        if (player.level().isClientSide()) return;
        if (weapon.isEmpty()) return;
        if (amount <= 0) return;

        CombatItem override = ItemHelper.resolveScriptStats(weapon);
        if (override == null || !override.hasProgressionRequirements()) return;

        WeaponBondingData currentData = weapon.get(ModDataComponents.WEAPON_BONDING.get());

        if (currentData == null) {
            currentData = WeaponBondingData.DEFAULT;
        }

        WeaponBondingData newData = currentData.withAddedExp(amount);
        weapon.set(ModDataComponents.WEAPON_BONDING.get(), newData);
    }

    public static int getWeaponLevel(ItemStack weapon) {
        if (weapon.isEmpty()) return 0;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null ? data.level() : 0;
    }

    public static int getWeaponExp(ItemStack weapon) {
        if (weapon.isEmpty()) return 0;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null ? data.exp() : 0;
    }

    public static boolean hasBondingData(ItemStack weapon) {
        if (weapon.isEmpty()) return false;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null && data.exp() > 0;
    }

    public static void applyProgressionScaling(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        int level = getWeaponLevel(stack);
        if (level <= 1) return; // Scale starts at level 2

        CombatItem override = ItemHelper.resolveScriptStats(stack);
        if (override == null || override.progressionScaling == null) return;

        int increments = level - 1;

        for (Map.Entry<String, CombatItem.ProgressionScalingData.AttributeScalingConfig> entry : override.progressionScaling.attributes.entrySet()) {
            ResourceLocation attrId = ResourceLocation.parse(entry.getKey());
            var holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(attrId);

            if (holderOpt.isPresent()) {
                CombatItem.ProgressionScalingData.AttributeScalingConfig config = entry.getValue();
                double totalBonus = config.incrementPerLevel * increments;

                if (config.cap > 0) {
                    totalBonus = Math.min(totalBonus, config.cap);
                }

                if (totalBonus > 0) {
                    AttributeModifier modifier = new AttributeModifier(
                            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "bonding_" + attrId.getPath().replace(".", "_")),
                            totalBonus,
                            AttributeModifier.Operation.ADD_VALUE
                    );
                    event.addModifier(holderOpt.get(), modifier, EquipmentSlotGroup.MAINHAND);
                }
            }
        }
    }
}
