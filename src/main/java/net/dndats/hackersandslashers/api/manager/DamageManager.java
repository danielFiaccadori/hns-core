package net.dndats.hackersandslashers.api.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerAttackCriticalEvent;
import net.dndats.hackersandslashers.api.interfaces.ICritical;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

// MANAGES CRITICAL TYPES REGISTERED
public class DamageManager {

    private static final float CRITICAL_MULTIPLIER_CAP = 50;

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

    public static boolean applyDamageModifiers(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() instanceof Player player
                    && !event.getSource().is(DamageTypes.MAGIC)
                    && !event.getSource().is(DamageTypes.THROWN)
                    && !event.getSource().is(DamageTypes.INDIRECT_MAGIC)) {

                float baseDamage = event.getAmount();
                float totalDamageMultiplier = Math.max(1, processCriticalHitMultiplier(event, player));

                float desiredFinalDamage = baseDamage * totalDamageMultiplier;
                event.setAmount(desiredFinalDamage);

                injectArmorPenetrationModifier(event, player);

                if (totalDamageMultiplier > 1) {
                    HackersAndSlashers.LOGGER.info("[Damage] Base: {} | Critical x{} | PostCrit: {}",
                            baseDamage, totalDamageMultiplier, desiredFinalDamage);
                }

                return totalDamageMultiplier > 1;
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to process critical: {}", e.getMessage());
        }
        return false;
    }

    public static void injectArmorPenetrationModifier(LivingIncomingDamageEvent event, Player player) {
        try {
            ItemStack usedItem = player.getWeaponItem();
            if (usedItem.isEmpty()) return;

            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(usedItem.getItem());
            if (!StatOverrideLoader.INSTANCE.hasOverride(itemId)) return;

            StatOverride override = StatOverrideLoader.INSTANCE.getOverride(itemId);
            if (override == null) return;

            float armorPen = override.armorPenetration != null ? override.armorPenetration : 0f;
            float lethality = override.lethality != null ? override.lethality : 0f;

            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reductionAmount) -> {
                int baseArmor = event.getEntity().getArmorValue();
                int reducedArmor = Math.max(0, baseArmor - (int) lethality);
                float finalArmor = reducedArmor * (1f - armorPen / 100f);
                float adjustedReduction = Math.min(finalArmor * 0.04f, 0.8f);

                float vanillaReduction = Math.min(baseArmor * 0.04f, 0.8f);

                if (vanillaReduction <= 0f) return 0f;

                float scaledReduction = reductionAmount * (adjustedReduction / vanillaReduction);

                HackersAndSlashers.LOGGER.info(
                        "[ArmorPen] Armor: {} -> {} | Pen: {}% | Lethality: {} | Adjusted: {} | OrigRed: {} | FinalRed: {}",
                        baseArmor, finalArmor, armorPen, lethality, adjustedReduction, reductionAmount, scaledReduction
                );

                return scaledReduction;
            });

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while injecting armor penetration modifier: ", e);
        }
    }

    public static float getLethalityValue(ItemStack itemStack, Player player) {
        return calculatePiercingStats(itemStack, player).getFinalLethalityRounded();
    }

    public static float getArmorPenetrationValue(ItemStack itemStack, Player player) {
        return calculatePiercingStats(itemStack, player).getFinalArmorPenetrationRounded();
    }

    public static PiercingStats calculatePiercingStats(ItemStack itemStack, Player player) {
        PiercingStats stats = new PiercingStats();

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
        StatOverride override = StatOverrideLoader.INSTANCE.getOverride(itemId);

        if (override != null) {
            if (override.lethality != null) stats.lethality = override.lethality;
            if (override.armorPenetration != null) stats.armorPenetration = override.armorPenetration;
            return stats;
        }

        if (HackersAndSlashers.serverConfig.enable_autogenerated_weapon_attributes) {
            float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
            float attackDamage = ItemHelper.getAttackDamage(itemStack, player);
            WeaponCategory category = WeaponCategoryVerifier.getThisWeaponCategory(player, itemStack);

            float lethality = 0f;
            float penetration = 0f;

            switch (category) {
                case LIGHT -> {
                    float factor = (float) (Math.pow(attackSpeed, 1.15) / (attackDamage + 2));
                    lethality = Math.min(factor * 10f, 25f);
                }

                case MEDIUM -> {
                    if (attackSpeed >= 1.4f) {
                        penetration = Math.min((attackDamage * 0.75f) + (attackSpeed * 0.5f), 15f);
                    }
                }

                case HEAVY -> {
                }
            }

            if (lethality >= penetration) {
                stats.lethality = lethality;
                stats.armorPenetration = 0f;
            } else {
                stats.lethality = 0f;
                stats.armorPenetration = penetration;
            }

            return stats;
        }
        return stats;
    }


    public static CriticalStats calculateCriticalStats(ItemStack itemStack, Player player) {
        CriticalStats stats = new CriticalStats();

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
        StatOverride override = StatOverrideLoader.INSTANCE.getOverride(itemId);

        boolean isMelee = ItemHelper.isMeleeWeapon(itemStack);
        boolean isRanged = ItemHelper.isRangedWeapon(itemStack);

        if (override != null && override.criticalMultiplier != null) {
            stats.baseMultiplier = override.criticalMultiplier;
        }

        else if (HackersAndSlashers.serverConfig.enable_autogenerated_weapon_attributes) {
            if (isMelee) {
                stats.baseMultiplier = 1;

                float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
                float attackDamage = ItemHelper.getAttackDamage(itemStack, player);

                float attackSpeedFactor = (float) (Math.pow(attackSpeed - 1, 2) * 0.8f + Math.log(attackSpeed + 1) * 0.2f);
                attackSpeedFactor = Math.min(attackSpeedFactor, 6);

                float damageFactor = (float) Math.sqrt(attackDamage) * 0.025f;

                WeaponCategory category = WeaponCategoryVerifier.getThisWeaponCategory(player, itemStack);
                float categoryBonus = switch (category) {
                    case LIGHT -> 1.25f;
                    case MEDIUM -> 0.25f;
                    case HEAVY -> -0f;
                    default -> 0f;
                };

                stats.baseMultiplier += attackSpeedFactor + damageFactor + categoryBonus;
            }

            else if (isRanged) {
                stats.baseMultiplier = 1.5f;
            }
        }

        if (HackersAndSlashers.serverConfig.should_critical_scale_with_enchantments) {
            if (isMelee) {
                int sharpness = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sharpness"));
                stats.enchantmentBonus = 1 + sharpness * 0.05f;
            } else if (isRanged) {
                int power = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "power"));
                stats.enchantmentBonus = 1 + power * 0.075f;
            }
        } else {
            stats.enchantmentBonus = 1;
        }

        stats.finalMultiplier = stats.baseMultiplier * stats.enchantmentBonus;

        return stats;
    }



    public static float getTotalWeaponCriticalMultiplier(ItemStack itemStack, Player player) {
        return calculateCriticalStats(itemStack, player).getFinalRounded();
    }

    /**
     * This helper method is used to calculate the total damage criticalMultiplier of the critical hits.
     *
     * @param event:  the damage event
     * @param player: the player attempting to deal a critical
     * @return the final value of the criticalMultiplier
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

            float totalCriticalMultiplier = getTotalWeaponCriticalMultiplier(event.getSource().getWeaponItem(), player)
                    + logic.getAdditionalModifiers(event);

            PlayerAttackCriticalEvent triggeredEvent = triggerCriticalEvent(
                    player, event.getEntity(), event.getAmount(), totalCriticalMultiplier, event.getAmount(), logic, sourceEntity
            );

            if (triggeredEvent.isCanceled()) continue;

            totalDamageMultiplier += triggeredEvent.getMultiplier();

            logic.applyOnHitFunction(event);
        }

        return Math.min(totalDamageMultiplier, CRITICAL_MULTIPLIER_CAP);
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
