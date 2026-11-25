package net.dndats.hackersandslashers.impl.manager;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.assets.SoundEffects;
import net.dndats.hackersandslashers.events.LivingAttackCriticalEvent;
import net.dndats.hackersandslashers.registry.CriticalRegistries;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageVignette;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnDamageNumber;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions.CombatVisualActions;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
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
import net.minecraft.world.entity.HumanoidArm;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class DamageManager {

    private static final float CRITICAL_MULTIPLIER_CAP = 100;

    private record CriticalEvaluation(float totalMultiplier, List<String> critTypes) {
        boolean isCritical() {
            return this.totalMultiplier > 1.0f;
        }

        String primaryType() {
            return this.critTypes.isEmpty() ? "none" : this.critTypes.get(0);
        }
    }
    
    public static void modifyIncomingDamage(LivingIncomingDamageEvent event) {
        boolean isCritical = false;
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();

        if (DamageModificationHelper.isExecutingScriptDealDamage()) {
            if (DamageModificationHelper.shouldBypassArmorForCurrentDealDamage()) {
                event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reductionAmount) -> 0f);
            }
            return;
        }

        if (target instanceof Player player && source.is(DamageTypeTags.IS_FALL)) {
            var comboData = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            if (AbilityManager.isUltimateActive(player) || (comboData != null && comboData.isAttackActive())) {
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

                CombatItem override = ItemHelper.resolveScriptStats(weapon, player);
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

        if (hitType == HitType.SLAM) {
            squashRatio = Mth.clamp(finalDamage / target.getMaxHealth(), 0.1f, 0.95f);
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, new S2C_PacketDamageFlashEffect(
                target.getId(), damageCategory, isCritical,
                hitType, squashRatio, isLethal,
                (float) AttackContext.getMoveDirX(), (float) AttackContext.getMoveDirY(), (float) AttackContext.getMoveDirZ()
        ));

        int hitStopTicks = AttackContext.getHitStopTicks();
        AttackContext.setHitStopTicks(0);
        if (!isZeroDamage && hitStopTicks > 0 && source.getEntity() instanceof ServerPlayer attackerPlayer) {
            CombatVisualActions.sendHitStop(attackerPlayer, target, hitStopTicks);
        }
    }

    public static void modifyAttackKnockback(LivingKnockBackEvent event) {
        if (event.getEntity().getLastAttacker() instanceof Player player) {
            // Cancel all default attack knockback from player attacks.
            // Knockback in HnS is exclusively driven by HnScript attack actions (e.g. 'knockback { strength = [x, y, z] }').
            event.setCanceled(true);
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

                CombatItem override = ItemHelper.resolveScriptStats(weapon, player);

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
                    if ((attackAction == null || !attackAction.hasAnySteps()) && !AttackContext.isHitboxAttack()) {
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
                    CriticalEvaluation critEval = evaluateCriticalHits(event, player);
                    boolean isCritical = critEval.isCritical();

                    float desiredFinalDamage = mainScaledDamage * critEval.totalMultiplier();

                    if (AttackContext.isDualHit()) {
                        float offhandDamage = calculateOffhandDamage(player, targetEntity, event, isCritical, comboMultiplier);
                        desiredFinalDamage += offhandDamage;
                    }

                    event.setAmount(desiredFinalDamage);
                    injectArmorPenetrationModifier(event, player);

                    WeaponComboStep step = PlayerHelper.lastComboStep(player);
                    float weaponCritMult = getTotalWeaponCriticalMultiplier(weapon, player);
                    DamageModificationHelper.DamageModifierState dmgModState = new DamageModificationHelper.DamageModifierState();
                    DamageModificationHelper.DamageModifierState prevScope =
                            DamageModificationHelper.pushAttackModifierScope(dmgModState);
                    boolean effectiveCritical = isCritical;
                    try {
                        Map<String, Object> attackParams = buildAttackEventParams(player, desiredFinalDamage, critEval, step);
                        dispatchAttackPhaseEvents(player, targetEntity, weapon, step, EventPhase.HIT, attackParams);

                        effectiveCritical = isCritical || dmgModState.isForceCritical();
                        if (dmgModState.isForceCritical() && !isCritical) {
                            SoundEffects.playScriptCriticalSound(targetEntity);
                        }

                        if (effectiveCritical) {
                            float effectiveCritMult = dmgModState.resolveEffectiveCriticalMultiplier(
                                    isCritical, weaponCritMult, critEval.totalMultiplier(), CRITICAL_MULTIPLIER_CAP
                            );
                            List<String> effectiveCritTypes = critEval.critTypes();
                            if (!isCritical && dmgModState.isForceCritical()) {
                                effectiveCritTypes = List.of("script_crit");
                            }
                            CriticalEvaluation effectiveCritEval = new CriticalEvaluation(effectiveCritMult, effectiveCritTypes);
                            float critPhaseDamage = dmgModState.applyTo(
                                    desiredFinalDamage, isCritical, weaponCritMult, critEval.totalMultiplier(), CRITICAL_MULTIPLIER_CAP
                            );
                            Map<String, Object> critParams = buildAttackEventParams(player, critPhaseDamage, effectiveCritEval, step);
                            dispatchAttackPhaseEvents(player, targetEntity, weapon, step, EventPhase.CRIT, critParams);
                        }
                    } finally {
                        DamageModificationHelper.popAttackModifierScope(prevScope);
                    }

                    if (dmgModState.isModified()) {
                        event.setAmount(dmgModState.applyTo(
                                desiredFinalDamage, isCritical, weaponCritMult, critEval.totalMultiplier(), CRITICAL_MULTIPLIER_CAP
                        ));
                        if (dmgModState.isBypassArmor()) {
                            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reductionAmount) -> 0f);
                        }
                    }

                    dispatchEntityImpactEvents(player, targetEntity, weapon, step);

                    return effectiveCritical;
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
        CombatItem offOverride = ItemHelper.resolveScriptStats(offhandItem, player);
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

        CombatItem override = ItemHelper.resolveScriptStats(itemStack);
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

        CombatItem override = ItemHelper.resolveScriptStats(itemStack);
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

    private static void dispatchAttackPhaseEvents(
            Player player,
            LivingEntity targetEntity,
            ItemStack weapon,
            WeaponComboStep step,
            EventPhase phase,
            Map<String, Object> attackParams
    ) {
        if (AttackContext.isDualHit()) {
            CombatEventDispatcher.dispatch(player, targetEntity, player.getMainHandItem(), step, CombatEventRegistry.ATTACK, phase, attackParams);
            CombatEventDispatcher.dispatch(player, targetEntity, player.getOffhandItem(), step, CombatEventRegistry.ATTACK, phase, attackParams);
        } else {
            CombatEventDispatcher.dispatch(player, targetEntity, weapon, step, CombatEventRegistry.ATTACK, phase, attackParams);
        }
    }

    private static void dispatchEntityImpactEvents(
            Player player,
            LivingEntity targetEntity,
            ItemStack weapon,
            WeaponComboStep step
    ) {
        if (player == null || targetEntity == null) {
            return;
        }
        String attackTag = step != null && step.tag != null ? step.tag : "";
        boolean isJumpAttack = "jump_attack".equalsIgnoreCase(attackTag) || (!player.onGround() && player.fallDistance > 0.0f);

        List<Double> hitPos = AttackContext.hasExactHitPos()
                ? List.of(AttackContext.getHitX(), AttackContext.getHitY(), AttackContext.getHitZ())
                : List.of(targetEntity.getX(), targetEntity.getY() + targetEntity.getBbHeight() * 0.5, targetEntity.getZ());
        List<Double> tipPos = AttackContext.hasBladePositions()
                ? List.of(AttackContext.getTipX(), AttackContext.getTipY(), AttackContext.getTipZ())
                : hitPos;
        List<Double> basePos = AttackContext.hasBladePositions()
                ? List.of(AttackContext.getBaseX(), AttackContext.getBaseY(), AttackContext.getBaseZ())
                : List.of(player.getX(), player.getEyeY(), player.getZ());

        Vec3 moveVec = new Vec3(AttackContext.getMoveDirX(), AttackContext.getMoveDirY(), AttackContext.getMoveDirZ());
        if (moveVec.lengthSqr() < 1.0E-6) {
            moveVec = new Vec3(
                    hitPos.get(0) - player.getX(),
                    hitPos.get(1) - player.getEyeY(),
                    hitPos.get(2) - player.getZ()
            );
        }
        moveVec = moveVec.lengthSqr() >= 1.0E-6 ? moveVec.normalize() : new Vec3(0.0, 0.0, 1.0);
        List<Double> moveDir = List.of(moveVec.x, moveVec.y, moveVec.z);
        List<Double> hitNormal = List.of(-moveVec.x, -moveVec.y, -moveVec.z);
        String hitType = AttackContext.getCurrentHitType() != null ? AttackContext.getCurrentHitType().name() : HitType.NONE.name();

        if (AttackContext.isDualHit()) {
            dispatchSingleHandEntityImpact(player, targetEntity, player.getMainHandItem(), step,
                    player.getMainArm() == HumanoidArm.LEFT, hitPos, tipPos, basePos, moveDir, hitNormal,
                    hitType, isJumpAttack, attackTag);
            dispatchSingleHandEntityImpact(player, targetEntity, player.getOffhandItem(), step,
                    player.getMainArm() != HumanoidArm.LEFT, hitPos, tipPos, basePos, moveDir, hitNormal,
                    hitType, isJumpAttack, attackTag);
        } else {
            boolean isLeftHand = AttackContext.isOffhand()
                    ? (player.getMainArm() != HumanoidArm.LEFT)
                    : (player.getMainArm() == HumanoidArm.LEFT);
            dispatchSingleHandEntityImpact(player, targetEntity, weapon, step,
                    isLeftHand, hitPos, tipPos, basePos, moveDir, hitNormal,
                    hitType, isJumpAttack, attackTag);
        }
    }

    private static void dispatchSingleHandEntityImpact(
            Player player,
            LivingEntity targetEntity,
            ItemStack weapon,
            WeaponComboStep step,
            boolean isLeftHand,
            List<Double> hitPos,
            List<Double> tipPos,
            List<Double> basePos,
            List<Double> moveDir,
            List<Double> hitNormal,
            String hitType,
            boolean isJumpAttack,
            String attackTag
    ) {
        Map<String, Object> impactParams = new HashMap<>();
        impactParams.put("impactType", "entity");
        impactParams.put("hitPos", hitPos);
        impactParams.put("tipPos", tipPos);
        impactParams.put("basePos", basePos);
        impactParams.put("moveDir", moveDir);
        impactParams.put("hitNormal", hitNormal);
        impactParams.put("hitType", hitType);
        impactParams.put("isJumpAttack", isJumpAttack);
        impactParams.put("dropHeight", (double) player.fallDistance);
        impactParams.put("attackTag", attackTag);
        impactParams.put("isLeftHand", isLeftHand);
        CombatEventDispatcher.dispatchImpact(player, targetEntity, weapon, step, null, impactParams);
    }

    private static Map<String, Object> buildAttackEventParams(
            Player player,
            float damage,
            CriticalEvaluation critEval,
            WeaponComboStep step
    ) {
        String attackTag = step != null && step.tag != null ? step.tag : "";
        String hitType = AttackContext.getCurrentHitType() != null
                ? AttackContext.getCurrentHitType().name()
                : (step != null && step.hitType != null ? step.hitType.name() : HitType.SLASH.name());
        boolean isPowerAttack = AttackContext.isIsPowerAttack();
        boolean isJumpAttack = "jump_attack".equalsIgnoreCase(attackTag)
                || (player != null && !player.onGround() && player.fallDistance > 0.0f);

        Map<String, Object> params = new HashMap<>();
        params.put("damage", (double) damage);
        params.put("isCrit", critEval.isCritical());
        params.put("critType", critEval.primaryType());
        params.put("critTypes", Collections.unmodifiableList(critEval.critTypes()));
        params.put("critMultiplier", (double) critEval.totalMultiplier());
        params.put("attackTag", attackTag);
        params.put("hitType", hitType);
        params.put("isPowerAttack", isPowerAttack);
        params.put("isJumpAttack", isJumpAttack);
        return Collections.unmodifiableMap(params);
    }

    private static CriticalEvaluation evaluateCriticalHits(LivingIncomingDamageEvent event, Player player) {
        float totalDamageMultiplier = 0;
        List<String> appliedCritTypes = new ArrayList<>();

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
            ResourceLocation critKey = criticalRegistry.getKey(criticalHit);
            if (critKey != null) {
                String path = critKey.getPath();
                if (!appliedCritTypes.contains(path)) {
                    appliedCritTypes.add(path);
                }
            }
            criticalHit.applyOnHitFunction(event);
        }

        float clampedMultiplier = Math.max(1.0f, Math.min(totalDamageMultiplier, CRITICAL_MULTIPLIER_CAP));
        return new CriticalEvaluation(clampedMultiplier, appliedCritTypes);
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
