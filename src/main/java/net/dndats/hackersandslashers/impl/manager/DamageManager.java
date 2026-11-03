package net.dndats.hackersandslashers.impl.manager;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.api.assets.AbstractCriticalHit;
import net.dndats.api.assets.SoundEffects;
import net.dndats.api.events.LivingAttackCriticalEvent;
import net.dndats.api.registry.CriticalRegistries;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageVignette;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnDamageNumber;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.datapacks.enums.HitType;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.CombatEventRegistry;
import net.dndats.hackersandslashers.datapacks.enums.EventPhase;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.util.Mth;


public class DamageManager {

    private static final float CRITICAL_MULTIPLIER_CAP = 100;

    public static void modifyIncomingDamage(LivingIncomingDamageEvent event) {
        boolean isCritical = false;
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();

        if (target instanceof Player player && source.is(DamageTypeTags.IS_FALL)) {
            var comboData = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            if (UltimateManager.isUltimateActive(player) || (comboData != null && comboData.isAttackActive())) {
                event.setCanceled(true);
                return;
            }
        }

        if (event.getSource().getEntity() != null) {
            if (event.getSource().getEntity() instanceof Player player && DamageManager.isAnyCriticalEnabled()) {
                
                ItemStack weapon;
                if (event.getSource().getDirectEntity() instanceof Projectile) {
                    weapon = player.getMainHandItem();
                } else {
                    ItemStack cachedWeapon = PlayerHelper.getLastAttackItem(player);
                    weapon = cachedWeapon.isEmpty() ? player.getMainHandItem() : cachedWeapon;
                }

                WeaponStatOverride override = ItemHelper.resolvePresetStats(weapon, player);
                float mountedBonusMultiplier = 1.0f;

                if (player.isPassenger() && player.getVehicle() != null && ItemHelper.isMeleeWeapon(weapon)) {
                    Entity vehicle = player.getVehicle();

                    double physicalSpeed = vehicle.position().distanceTo(new Vec3(vehicle.xo, vehicle.yo, vehicle.zo));

                    double estimatedSpeed = 0.0;

                    if (player.zza > 0) {
                        if (vehicle instanceof LivingEntity living) {
                            double attributeSpeed = living.getAttributeValue(Attributes.MOVEMENT_SPEED);

                            estimatedSpeed = attributeSpeed * 2.5;
                        }
                    }

                    double distanceMoved = Math.max(physicalSpeed, estimatedSpeed);

                    if (distanceMoved > 0.15) {
                        double bonus = Math.log1p(distanceMoved * 0.75) * 0.9;
                        bonus = Math.min(bonus, 1.25);

                        mountedBonusMultiplier += (float) bonus;

                        event.setAmount(event.getAmount() * mountedBonusMultiplier);
                    }
                }

                isCritical = DamageManager.applyDamageModifiers(event);
                AttackContext.setIsCritical(isCritical);

                WeaponComboStep shakeStep = PlayerHelper.lastComboStep(player);
                float stepMult = (shakeStep != null && shakeStep.damageMultiplier != null) ? shakeStep.damageMultiplier : 1.0f;
                float shakeIntensity = isCritical ? stepMult + 1 : stepMult;

                if (AttackContext.isHitboxAttack()) {
                    PacketDistributor.sendToPlayer((ServerPlayer) player, new S2C_PacketPlayCameraShake(5, shakeIntensity * 0.25F));
                }

                if (override != null || ItemHelper.isMeleeWeapon(weapon) || ItemHelper.isRangedWeapon(weapon)) {
                    SoundEffects.playDamageImpactSound(target);
                }
            }
        }
    }

    /**
     * Handles post-mitigation damage processing, sending true floating damage numbers,
     * player damage vignettes, and damage flash effects reflecting actual health loss after armor and mitigations.
     *
     * @param event the post-damage event containing the final mitigated damage amount
     */
    public static void handlePostDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        float finalDamage = event.getNewDamage();
        boolean isCritical = AttackContext.isCritical();

        if (target instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new S2C_PacketDamageVignette(finalDamage, player.getMaxHealth()));
        }

        if (source.getEntity() instanceof ServerPlayer serverPlayer) {
            double x = target.getX();
            double y = target.getY() + target.getBbHeight();
            double z = target.getZ();

            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSpawnDamageNumber(finalDamage, isCritical, x, y, z));
        }

        String damageCategory = "generic";
        boolean isZeroDamage = finalDamage <= 0.0f || target.isInvulnerableTo(source) || target.isInvulnerable() || target.isBlocking();
        if (isZeroDamage) {
            damageCategory = "zero_damage";
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            damageCategory = source.toString().toLowerCase();
        } else if (source.is(DamageTypes.MAGIC)) {
            damageCategory = source.toString().toLowerCase();
        }

        HitType hitType = AttackContext.getCurrentHitType();
        float squashRatio = 0f;
        boolean isLethal = (target.getHealth() <= 0.0f) || target.isDeadOrDying();

        if (hitType == HitType.SMASH || hitType == HitType.SLAM) {
            squashRatio = Mth.clamp(finalDamage / target.getMaxHealth(), 0.1f, 0.95f);
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, new S2C_PacketDamageFlashEffect(
                target.getId(), damageCategory, isCritical,
                hitType, squashRatio, isLethal,
                (float) AttackContext.getMoveDirX(), (float) AttackContext.getMoveDirY(), (float) AttackContext.getMoveDirZ()
        ));
    }

    public static void modifyAttackKnockback(LivingKnockBackEvent event) {
        if (event.getEntity().getLastAttacker() instanceof Player player) {
            WeaponComboStep step = PlayerHelper.lastComboStep(player);

            if (step != null) {
                float stepDmgMult = step.damageMultiplier != null ? step.damageMultiplier : 1.0f;
                float strength = step.knockbackMultiplier != null ? event.getStrength() * step.knockbackMultiplier : event.getStrength() * stepDmgMult / 2;

                String animName = step.moveId;
                float rotationOffset = 0f;

                if (animName.contains("right")) {
                    rotationOffset = 10f;
                } else if (animName.contains("left")) {
                    rotationOffset = -10f;
                }

                if (rotationOffset == 0f) {
                    event.setStrength(strength);
                    return;
                }

                event.setCanceled(true);

                float yaw = player.getYRot() + rotationOffset;
                float rad = yaw * ((float) Math.PI / 180F);

                double motX = -Math.sin(rad) * strength;
                double motZ = Math.cos(rad) * strength;

                double motY = 0.1;

                LivingEntity target = event.getEntity();

                target.hasImpulse = true;
                Vec3 currentMot = target.getDeltaMovement();

                double resistance = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));

                target.setDeltaMovement(
                        currentMot.x / 2 + motX * resistance,
                        currentMot.y / 2 + motY,
                        currentMot.z / 2 + motZ * resistance
                );
            }
        } else if (event.getEntity().getLastAttacker() instanceof Mob) {
            Float mobKbMult = ServerMobCombatManager.CURRENT_MOB_KNOCKBACK_MULTIPLIER.get();
            if (mobKbMult != null) {
                event.setStrength(event.getStrength() * mobKbMult);
            }
        }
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

                ItemStack weapon;
                if (event.getSource().getDirectEntity() instanceof Projectile) {
                    weapon = player.getMainHandItem();
                } else {
                    ItemStack cachedWeapon = PlayerHelper.getLastAttackItem(player);
                    weapon = cachedWeapon.isEmpty() ? player.getMainHandItem() : cachedWeapon;
                }

                WeaponStatOverride override = ItemHelper.resolvePresetStats(weapon, player);

                boolean isRangedOrMeleeWeapon = override != null
                        || ItemHelper.isMeleeWeapon(weapon)
                        || ItemHelper.isRangedWeapon(weapon)
                        || ItemHelper.isShield(weapon);

                if (ItemHelper.isShield(weapon)) {
                    event.setAmount(player.getMaxHealth() / 4.0f);
                }

                // Test armor impact sound
                LivingEntity targetEntity = event.getEntity();
                boolean isWearingArmor = false;

                for (ItemStack armorPiece : targetEntity.getArmorSlots()) {
                    if (!armorPiece.isEmpty()) {
                        isWearingArmor = true;
                        break;
                    }
                }

                if (isWearingArmor && isRangedOrMeleeWeapon) {
                    SoundEffects.playArmorImpactSound(targetEntity);
                }

                if (isRangedOrMeleeWeapon) {

                    // Calculates combo multipliers
                    float comboMultiplier;
                    float haste;

                    var attackAction = override != null && override.moveset != null ? override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event") : null;
                    if (attackAction == null || !attackAction.hasAnySteps()) {
                        comboMultiplier = 1;
                    } else {
                        WeaponComboStep step = PlayerHelper.lastComboStep(player);

                        if (step != null) {
                            comboMultiplier = step.damageMultiplier != null ? step.damageMultiplier : 1.0f;
                            haste = step.haste != null ? step.haste : 1.0f;
                        } else {
                            comboMultiplier = 1;
                            haste = 1;
                        }

                        float attackSpeedAttr = (float) player.getAttributeValue(Attributes.ATTACK_SPEED);
                        float weaponRecoveryTicks = 20f / attackSpeedAttr;
                        int calculatedInv = (int) ((weaponRecoveryTicks / haste) - 1);

                        int finalInv = Math.clamp(calculatedInv, 0, 20);

                        event.setInvulnerabilityTicks(finalInv);
                    }
                    // Finish calculation of combo multipliers

                    float mainScaledDamage = AttackContext.isIsPowerAttack() ? (event.getAmount()) * AttackContext.getPowerMultiplier() : event.getAmount() * comboMultiplier;
                    float totalDamageMultiplier = Math.max(1, processCriticalHitMultiplier(event, player));
                    boolean isCritical = totalDamageMultiplier > 1;

                    float desiredFinalDamage = mainScaledDamage * totalDamageMultiplier;

                    if (AttackContext.isDualHit()) {
                        float offhandDamage = calculateOffhandDamage(player, targetEntity, event, isCritical, comboMultiplier);
                        desiredFinalDamage += offhandDamage;
                    }

                    event.setAmount(desiredFinalDamage);
                    injectArmorPenetrationModifier(event, player);

                    WeaponComboStep step = PlayerHelper.lastComboStep(player);
                    if (AttackContext.isDualHit()) {
                        CombatEventDispatcher.dispatch(player, targetEntity, player.getMainHandItem(), step, CombatEventRegistry.ATTACK, EventPhase.HIT);
                        CombatEventDispatcher.dispatch(player, targetEntity, player.getOffhandItem(), step, CombatEventRegistry.ATTACK, EventPhase.HIT);
                        if (isCritical) {
                            CombatEventDispatcher.dispatch(player, targetEntity, player.getMainHandItem(), step, CombatEventRegistry.ATTACK, EventPhase.CRIT);
                            CombatEventDispatcher.dispatch(player, targetEntity, player.getOffhandItem(), step, CombatEventRegistry.ATTACK, EventPhase.CRIT);
                        }
                    } else {
                        CombatEventDispatcher.dispatch(player, targetEntity, weapon, step, CombatEventRegistry.ATTACK, EventPhase.HIT);
                        if (isCritical) {
                            CombatEventDispatcher.dispatch(player, targetEntity, weapon, step, CombatEventRegistry.ATTACK, EventPhase.CRIT);
                        }
                    }

                    return isCritical;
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

    /**
     * Calculates the independent damage value for the offhand weapon during a simultaneous dual-hit attack.
     * Evaluates base attack damage, 1.21.1 dynamic enchantments, combo and power attack multipliers,
     * weapon-specific critical multipliers, triggers post-attack enchantment effects, and reduces durability.
     *
     * @param player the attacking player
     * @param target the target entity receiving the attack
     * @param event the incoming damage event
     * @param isCritical whether the attack triggered a critical hit
     * @param comboMultiplier the active combo damage multiplier
     * @return the calculated final offhand damage amount
     */
    private static float calculateOffhandDamage(
            Player player,
            LivingEntity target,
            LivingIncomingDamageEvent event,
            boolean isCritical,
            float comboMultiplier
    ) {
        ItemStack offhandItem = player.getOffhandItem();
        if (offhandItem.isEmpty()) {
            return 0.0f;
        }

        float offhandBaseDamage = ItemHelper.getBaseAttackDamage(offhandItem, player);
        WeaponStatOverride offOverride = ItemHelper.resolvePresetStats(offhandItem, player);
        if (offOverride != null) {
            Double customDmg = offOverride.getAttributeAmount(BuiltInRegistries.ATTRIBUTE.getKey(Attributes.ATTACK_DAMAGE.value()));
            if (customDmg != null && customDmg > 0) {
                offhandBaseDamage = customDmg.floatValue();
            }
        }
        if (offhandBaseDamage <= 0.0f) {
            offhandBaseDamage = 1.0f;
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            offhandBaseDamage = EnchantmentHelper.modifyDamage(serverLevel, offhandItem, target, event.getSource(), offhandBaseDamage);
        }

        float offhandScaledDamage = AttackContext.isIsPowerAttack()
                ? offhandBaseDamage * AttackContext.getPowerMultiplier()
                : offhandBaseDamage * comboMultiplier;

        if (isCritical) {
            float offhandCritMult = getTotalWeaponCriticalMultiplier(offhandItem, player);
            offhandScaledDamage *= Math.max(1.0f, offhandCritMult);
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            EnchantmentHelper.doPostAttackEffectsWithItemSource(serverLevel, target, event.getSource(), offhandItem);
            offhandItem.hurtAndBreak(1, serverLevel, player instanceof ServerPlayer sp ? sp : null, stack -> {});
        }

        return offhandScaledDamage;
    }

    public static void injectArmorPenetrationModifier(LivingIncomingDamageEvent event, Player player) {
        try {
            float armorPen = (float) player.getAttributeValue(ModAttributes.ARMOR_PENETRATION);
            float lethality = (float) player.getAttributeValue(ModAttributes.LETHALITY);

            if (AttackContext.isDualHit()) {
                PiercingStats offStats = calculatePiercingStats(player.getOffhandItem(), player);
                armorPen = Math.max(armorPen, offStats.armorPenetration);
                lethality = Math.max(lethality, offStats.lethality);
            }

            if (armorPen <= 0f && lethality <= 0f) return;

            final float finalArmorPen = armorPen;
            final float finalLethality = lethality;

            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reductionAmount) -> {
                LivingEntity target = event.getEntity();
                float baseArmor = (float) target.getArmorValue();
                if (baseArmor <= 0f) return 0f;

                float toughness = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                float reducedArmor = Math.max(0f, baseArmor - finalLethality);
                float finalArmor = Math.max(0f, reducedArmor * (1f - Math.min(100f, finalArmorPen) / 100f));

                float currentDamage = event.getAmount();
                float damageAfterArmor = CombatRules.getDamageAfterAbsorb(target, currentDamage, event.getSource(), finalArmor, toughness);
                float newReduction = Math.max(0f, currentDamage - damageAfterArmor);

                return newReduction;
            });

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while injecting armor penetration modifier: ", e);
        }
    }

    // =======================================
    // 🔹 Stat Calculations (Weapon-Based) 🔹
    // =======================================

    public static PiercingStats calculatePiercingStats(ItemStack itemStack, Player player) {
        PiercingStats stats = new PiercingStats();
        if (itemStack == null || itemStack.isEmpty()) return stats;

        WeaponStatOverride override = ItemHelper.resolvePresetStats(itemStack);
        if (override != null) {
            Double let = override.getAttributeAmount(ModAttributes.LETHALITY.getId());
            if (let != null) stats.lethality = let.floatValue();

            Double arm = override.getAttributeAmount(ModAttributes.ARMOR_PENETRATION.getId());
            if (arm != null) stats.armorPenetration = arm.floatValue();
        }
        return stats;
    }

    public static CriticalStats calculateCriticalStats(ItemStack itemStack, Player player) {
        CriticalStats stats = new CriticalStats();
        if (itemStack == null || itemStack.isEmpty()) return stats;

        WeaponStatOverride override = ItemHelper.resolvePresetStats(itemStack);
        if (override != null) {
            Double crit = override.getAttributeAmount(ModAttributes.CRITICAL_MULTIPLIER.getId());
            if (crit != null) {
                stats.baseMultiplier = crit.floatValue();
            }
        }
        if (stats.baseMultiplier <= 0) {
            stats.baseMultiplier = 1.5f;
        }

        boolean isMelee = ItemHelper.isMeleeWeapon(itemStack);
        boolean isRanged = ItemHelper.isRangedWeapon(itemStack);

        if (stats.baseMultiplier > 0) {
            if (isMelee && player != null) {
                int sharpness = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sharpness"));
                stats.enchantmentBonus = 1 + sharpness * 0.05f;
            } else if (isRanged && player != null) {
                int power = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "power"));
                stats.enchantmentBonus = 1 + power * 0.075f;
            } else {
                stats.enchantmentBonus = 1.0f;
            }
            stats.finalMultiplier = stats.baseMultiplier * stats.enchantmentBonus;
        }

        return stats;
    }

    public static float getTotalWeaponCriticalMultiplier(ItemStack itemStack, Player player) {
        if (player != null) {
            float weaponCrit = (float) player.getAttributeValue(ModAttributes.CRITICAL_MULTIPLIER);
            if (weaponCrit <= 0f) {
                weaponCrit = 1.5f;
            }
            if (itemStack != null && !itemStack.isEmpty()) {
                if (ItemHelper.isMeleeWeapon(itemStack)) {
                    int sharpness = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sharpness"));
                    weaponCrit *= (1 + sharpness * 0.05f);
                } else if (ItemHelper.isRangedWeapon(itemStack)) {
                    int power = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "power"));
                    weaponCrit *= (1 + power * 0.075f);
                }
            }
            return Math.max(1, ((int)(weaponCrit * 10)) / 10f);
        }
        return calculateCriticalStats(itemStack, player).getFinalRounded();
    }

    // ==============================
    // 🔹 Critical Logic Engine 🔹
    // ==============================

    public static boolean isAnyCriticalEnabled() {
        return ServerConfig.ENABLE_HEADSHOT.get() || ServerConfig.ENABLE_RIPOSTE.get() || ServerConfig.ENABLE_SNEAK_ATTACK.get();
    }

    private static float processCriticalHitMultiplier(LivingIncomingDamageEvent event, Player player) {
        float totalDamageMultiplier = 0;
        
        ItemStack weapon;
        if (event.getSource().getDirectEntity() instanceof Projectile) {
            weapon = player.getMainHandItem();
        } else {
            ItemStack cachedWeapon = PlayerHelper.getLastAttackItem(player);
            weapon = cachedWeapon.isEmpty() ? player.getMainHandItem() : cachedWeapon;
        }

        Registry<AbstractCriticalHit> criticalRegistry = CriticalRegistries.getRegistry(event.getEntity().level().registryAccess());

        for (AbstractCriticalHit criticalHit : criticalRegistry) {

            Entity sourceEntity = event.getSource().getDirectEntity();
            boolean applied = sourceEntity != null && criticalHit.canBeApplied(sourceEntity, event.getEntity());

            if (criticalHit.canBeApplied(player, event.getEntity())) {
                applied = true;
                sourceEntity = player;
            }

            if (!applied) continue;

            if (criticalHit.isActive()) {
                SoundEffects.playCriticalSound(event.getEntity(), criticalHit);
            }

            float totalCriticalMultiplier = getTotalWeaponCriticalMultiplier(weapon, player)
                    + criticalHit.getAdditionalModifiers(event);

            LivingAttackCriticalEvent triggeredEvent = triggerCriticalEvent(
                    player, event.getEntity(), event.getAmount(),
                    totalCriticalMultiplier, event.getAmount(), criticalHit, sourceEntity
            );

            if (triggeredEvent.isCanceled()) continue;

            totalDamageMultiplier += triggeredEvent.getMultiplier();
            criticalHit.applyOnHitFunction(event);
        }

        return Math.min(totalDamageMultiplier, CRITICAL_MULTIPLIER_CAP);
    }

    private static LivingAttackCriticalEvent triggerCriticalEvent(Player sourceEntity,
                                                                  LivingEntity targetEntity,
                                                                  float amount,
                                                                  float multiplier,
                                                                  float finalAmount,
                                                                  AbstractCriticalHit condition,
                                                                  Entity directSourceEntity) {
        LivingAttackCriticalEvent triggeredEvent = directSourceEntity != null
                ? new LivingAttackCriticalEvent(sourceEntity, targetEntity, amount, multiplier, finalAmount, directSourceEntity, condition)
                : new LivingAttackCriticalEvent(sourceEntity, targetEntity, amount, multiplier, finalAmount, condition);

        NeoForge.EVENT_BUS.post(triggeredEvent);
        return triggeredEvent;
    }

}
