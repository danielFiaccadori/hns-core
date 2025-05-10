package net.dndats.hackersandslashers.api.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerAttackCriticalEvent;
import net.dndats.hackersandslashers.api.interfaces.ICritical;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.api.tooltips.WeaponCategory;
import net.dndats.hackersandslashers.api.tooltips.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.api.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.api.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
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

public class DamageManager {

    private static final float CRITICAL_MULTIPLIER_CAP = 50;
    private static final List<ICritical> criticalTypes = new ArrayList<>();

    // =============================
    // 🔹 Critical Type Registry 🔹
    // =============================

    public static void registerCritical(ICritical critical) {
        criticalTypes.add(critical);
    }

    // =====================================
    // 🔹 Damage Application Entry Point 🔹
    // =====================================

    public static boolean applyDamageModifiers(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() instanceof Player player
                    && !event.getSource().is(DamageTypes.MAGIC)
                    && !event.getSource().is(DamageTypes.THROWN)
                    && !event.getSource().is(DamageTypes.INDIRECT_MAGIC)) {

                boolean isRangedOrMeleeWeapon = ItemHelper.isMeleeWeapon(player.getWeaponItem())
                        || ItemHelper.isRangedWeapon(player.getWeaponItem());

                if (isRangedOrMeleeWeapon) {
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

                if (event.getEntity().hasEffect(ModMobEffects.STAGGER)) {
                    event.getEntity().removeEffect(ModMobEffects.STAGGER);
                }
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

    // =======================================
    // 🔹 Stat Calculations (Weapon-Based) 🔹
    // =======================================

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

        if (HackersAndSlashers.serverConfig.enable_autogenerated_armor_pen_attributes) {
            float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
            float attackDamage = ItemHelper.getAttackDamage(itemStack, player);
            WeaponCategory category = WeaponCategoryVerifier.getThisWeaponCategory(player, itemStack);

            switch (category) {
                case LIGHT -> {
                    float speedFactor = (float) Math.log(attackSpeed + 1.0);
                    float damageFactor = (float) Math.sqrt(attackDamage) * 0.35f;
                    stats.lethality = Math.min((speedFactor + damageFactor) * 2.75f, 80f);
                }
                case MEDIUM -> {
                    if (attackSpeed > 1.7f) {
                        float speedFactor = (float) Math.log(attackSpeed + 3.0);
                        float damageFactor = (float) Math.sqrt(attackDamage) * 1.0f;
                        stats.armorPenetration = Math.min((speedFactor + damageFactor) * 2.75f, 80f);
                    }
                }
            }

            if (stats.lethality >= stats.armorPenetration) {
                stats.armorPenetration = 0f;
            } else {
                stats.lethality = 0f;
            }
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
        } else if (HackersAndSlashers.serverConfig.enable_autogenerated_critical_multiplier) {
            if (isMelee) {
                float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
                float attackDamage = ItemHelper.getAttackDamage(itemStack, player);
                float attackSpeedFactor = (float) (Math.pow(attackSpeed - 1, 2) * 0.8f + Math.log(attackSpeed + 1) * 0.2f);
                float damageFactor = (float) Math.sqrt(attackDamage) * 0.025f;
                float categoryBonus = switch (WeaponCategoryVerifier.getThisWeaponCategory(player, itemStack)) {
                    case LIGHT -> 1.25f;
                    case MEDIUM -> 0.25f;
                    case HEAVY -> -0f;
                    default -> 0f;
                };
                stats.baseMultiplier = 1 + Math.min(attackSpeedFactor, 6) + damageFactor + categoryBonus;
            } else if (isRanged) {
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

    // ==============================
    // 🔹 Critical Logic Engine 🔹
    // ==============================

    public static boolean isAnyCriticalEnabled() {
        return HackersAndSlashers.serverConfig.enable_headshot || HackersAndSlashers.serverConfig.enable_riposte || HackersAndSlashers.serverConfig.enable_sneaky_attack;
    }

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

            if (logic.isActive()) {
                SoundEffects.playCriticalSound(event.getEntity(), logic);
            }

            float totalCriticalMultiplier = getTotalWeaponCriticalMultiplier(player.getWeaponItem(), player)
                    + logic.getAdditionalModifiers(event);

            PlayerAttackCriticalEvent triggeredEvent = triggerCriticalEvent(
                    player, event.getEntity(), event.getAmount(),
                    totalCriticalMultiplier, event.getAmount(), logic, sourceEntity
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
        PlayerAttackCriticalEvent triggeredEvent = directSourceEntity != null
                ? new PlayerAttackCriticalEvent(sourceEntity, targetEntity, amount, multiplier, finalAmount, directSourceEntity, condition)
                : new PlayerAttackCriticalEvent(sourceEntity, targetEntity, amount, multiplier, finalAmount, condition);

        NeoForge.EVENT_BUS.post(triggeredEvent);
        return triggeredEvent;
    }
}
