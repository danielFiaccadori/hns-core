package net.dndats.hackersandslashers.api.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerAttackCriticalEvent;
import net.dndats.hackersandslashers.api.interfaces.ICritical;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

// MANAGES CRITICAL TYPES REGISTERED
public class CriticalManager {

    private static final float MULTIPLIER_CAP = 50;

    /// To add a new critical hit, create a new logic and an object. After that, register it in the mod constructor.
    /// This class is a registerer and manager for the critical types, putting them at the list above:

    private static final List<ICritical> criticalTypes = new ArrayList<>();

    /**
     * Registers a critical type at the list
     *
     * @param critical Carries a Critical hit
     */

    public static void registerCritical(ICritical critical) {
        criticalTypes.add(critical);
    }

    /**
     * This method is important! It intermediates the critical to the list.
     * It searches for all critical types applicable on that condition and call the applier of the respective critical type.
     *
     * @param event Triggers at a damage event
     */

    public static boolean applyCriticalHit(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() instanceof Player player
                    && !event.getSource().is(DamageTypes.MAGIC)
                    && !event.getSource().is(DamageTypes.THROWN)
                    && !event.getSource().is(DamageTypes.INDIRECT_MAGIC)) {
                float totalDamageMultiplier = processCriticalHitMultiplier(event, player);

                if (totalDamageMultiplier <= 0) return false;

                float finalAmount = CombatHelper.dealCriticalDamage(totalDamageMultiplier, event);
                HackersAndSlashers.LOGGER.info("Dealt {} with multiplier of {}", finalAmount, totalDamageMultiplier);
                return true;
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to process critical: {}", e.getMessage());
        }
        return false;
    }

    public static float getWeaponCriticalMultiplier(ItemStack itemStack, Player player) {

        if (ItemHelper.isMeleeWeapon(itemStack)) {
            float baseMultiplier = 1;
            float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
            float attackDamage = ItemHelper.getAttackDamage(itemStack, player);

            // Calculates attack speed factor
            float attackSpeedFactor = (float) (Math.pow(attackSpeed - 1, 2) * 0.8f + Math.log(attackSpeed + 1) * 0.2f);
            attackSpeedFactor = Math.min(attackSpeedFactor, 6);

            // Calculates attack damage factor
            float damageFactor = (float) Math.sqrt(attackDamage) * 0.025f;

            // Applies a bonus based on weapon category
            float categoryBonus;
            WeaponCategory weaponCategory = WeaponCategoryVerifier.getThisWeaponCategory(player, itemStack);

            categoryBonus = switch (weaponCategory) {
                case LIGHT -> 1.25f;
                case MEDIUM -> 0.5f;
                case HEAVY -> -0f;
                default -> 0f;
            };

            // Applies a bonus if weapon is enchanted with sharpness (5% by sharpness level)
            float sharpnessBonus = 1 + itemStack.getEnchantmentLevel(
                    ItemHelper.getEnchantmentHolder(player.level(), "sharpness")) * 0.05F;

            float finalMultiplier = (baseMultiplier + attackSpeedFactor + damageFactor + categoryBonus) * sharpnessBonus;

            return Math.max(1, (float) ((int) (finalMultiplier * 10)) / 10f);
        } else {
            float baseMultiplier = 1.5F;

            float powerBonus = 1 + itemStack.getEnchantmentLevel(
                    ItemHelper.getEnchantmentHolder(player.level(), "power")) * 0.075F;

            float finalMultiplier = baseMultiplier * powerBonus;

            return Math.max(1, (float) ((int) (finalMultiplier * 10)) / 10f);
        }
    }

    /**
     * This helper method is used to calculate the total damage multiplier of the critical hits.
     *
     * @param event:  the damage event
     * @param player: the player attempting to deal a critical
     * @return the final value of the multiplier
     */

    private static float processCriticalHitMultiplier(LivingIncomingDamageEvent event, Player player) {
        float totalDamageMultiplier = 0;

        for (ICritical critical : criticalTypes) {
            ICriticalLogic logic = critical.getLogic();

            Entity sourceEntity = event.getSource().getDirectEntity();
            boolean applied = sourceEntity != null && logic.canBeApplied(sourceEntity, event.getEntity());

            if (logic.canBeApplied(player, event.getEntity())) {
                applied = true;
                sourceEntity = player;
            }

            if (!applied) continue;

            SoundEffects.playCriticalSound(event.getEntity(), logic);

            float totalCriticalMultiplier = getWeaponCriticalMultiplier(event.getSource().getWeaponItem(), player)
                    + logic.getAdditionalModifiers(event);

            PlayerAttackCriticalEvent triggeredEvent = triggerCriticalEvent(
                    player, event.getEntity(), event.getAmount(), totalCriticalMultiplier, event.getAmount(), logic, sourceEntity
            );

            if (triggeredEvent.isCanceled()) continue;

            totalDamageMultiplier += triggeredEvent.getMultiplier();

            logic.applyOnHitFunction(event);
        }

        return Math.min(totalDamageMultiplier, MULTIPLIER_CAP);
    }


    private static PlayerAttackCriticalEvent triggerCriticalEvent(Player sourceEntity,
                                                                  LivingEntity targetEntity,
                                                                  float amount,
                                                                  float multiplier,
                                                                  float finalAmount,
                                                                  ICriticalLogic condition,
                                                                  Entity directSourceEntity) {

        PlayerAttackCriticalEvent triggeredEvent;

        if (directSourceEntity != null) {
            triggeredEvent = new PlayerAttackCriticalEvent(
                    sourceEntity, targetEntity, amount, multiplier, finalAmount, directSourceEntity, condition
            );
        } else {
            triggeredEvent = new PlayerAttackCriticalEvent(
                    sourceEntity, targetEntity, amount, multiplier, finalAmount, condition
            );
        }

        NeoForge.EVENT_BUS.post(triggeredEvent);

        return triggeredEvent;
    }

}
