package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.WeaponBondingData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.Map;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;

/**
 * Core logic for the weapon bonding system.
 * Handles EXP accumulation and level calculation for weapons.
 * Pure logic — no NeoForge event subscriptions.
 */
public class BondingManager {

    /**
     * Adds EXP to the weapon the player attacked with.
     * Recalculates the weapon level and persists the data via DataComponent.
     *
     * @param player The player who performed the attack (server-side only)
     * @param weapon The weapon ItemStack that was used to attack
     * @param amount The amount of EXP to add
     */
    public static void addWeaponExp(Player player, ItemStack weapon, int amount) {
        if (player.level().isClientSide()) return;
        if (weapon.isEmpty()) return;
        if (amount <= 0) return;

        WeaponStatOverride override = ItemHelper.resolvePresetStats(weapon);
        if (override == null || !override.hasProgressionRequirements()) return;

        WeaponBondingData currentData = weapon.get(ModDataComponents.WEAPON_BONDING.get());

        if (currentData == null) {
            currentData = WeaponBondingData.DEFAULT;
        }

        WeaponBondingData newData = currentData.withAddedExp(amount);
        weapon.set(ModDataComponents.WEAPON_BONDING.get(), newData);
    }

    /**
     * Returns the bonding level of the weapon, or 0 if no bonding data exists.
     */
    public static int getWeaponLevel(ItemStack weapon) {
        if (weapon.isEmpty()) return 0;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null ? data.level() : 0;
    }

    /**
     * Returns the total EXP accumulated on the weapon, or 0 if no bonding data exists.
     */
    public static int getWeaponExp(ItemStack weapon) {
        if (weapon.isEmpty()) return 0;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null ? data.exp() : 0;
    }

    /**
     * Returns true if the weapon has any bonding data (at least 1 EXP gained).
     * Used to decide whether to render the level on the hotbar.
     */
    public static boolean hasBondingData(ItemStack weapon) {
        if (weapon.isEmpty()) return false;

        WeaponBondingData data = weapon.get(ModDataComponents.WEAPON_BONDING.get());
        return data != null && data.exp() > 0;
    }

    /**
     * Applies dynamic weapon attribute scaling based on the weapon's progression level.
     * Extracts values from the associated WeaponStatOverride preset JSON.
     */
    public static void applyProgressionScaling(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        int level = getWeaponLevel(stack);
        if (level <= 1) return; // Scale starts at level 2

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        WeaponStatOverride specific = WeaponStatOverrideLoader.INSTANCE.getOverride(id);

        WeaponStyle style = null;
        if (specific != null && specific.weaponStyle != null) {
            style = specific.weaponStyle;
        } else {
            style = WeaponStyle.identify(stack);
        }

        ResourceLocation styleId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, style.getPresetJsonName());
        WeaponStatOverride styleFallback = WeaponStatOverrideLoader.INSTANCE.getOverride(styleId);

        WeaponStatOverride override = specific;
        if (specific == null) {
            override = styleFallback;
        } else if (styleFallback != null) {
            override = specific.mergeWith(styleFallback);
        }

        if (override == null || override.progressionScaling == null) return;

        int increments = level - 1;

        for (Map.Entry<String, WeaponStatOverride.ProgressionScalingData.AttributeScalingConfig> entry : override.progressionScaling.attributes.entrySet()) {
            ResourceLocation attrId = ResourceLocation.parse(entry.getKey());
            var holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(attrId);

            if (holderOpt.isPresent()) {
                WeaponStatOverride.ProgressionScalingData.AttributeScalingConfig config = entry.getValue();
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
