package net.dndats.hackersandslashers.impl.manager;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.api.assets.AbstractCriticalHit;
import net.dndats.api.assets.SoundEffects;
import net.dndats.api.events.LivingAttackCriticalEvent;
import net.dndats.api.registry.CriticalRegistries;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnAttackParticle;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnDamageNumber;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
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
        String damageCategory = "generic";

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

                float mountedBonusMultiplier = 1.0f;

                // Apply mounted modifiers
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
                WeaponComboStep shakeStep = PlayerHelper.lastComboStep(player);
                float stepMult = (shakeStep != null && shakeStep.damageMultiplier != null) ? shakeStep.damageMultiplier : 1.0f;
                float shakeIntensity = isCritical ? stepMult + 1 : stepMult;

                if (AttackContext.isHitboxAttack()) {
                    PacketDistributor.sendToPlayer((ServerPlayer) player, new S2C_PacketPlayCameraShake(5, shakeIntensity * 0.25F));
                }

                double dirX = 0;
                double dirY = 0;
                double dirZ = 0;

                if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                    Vec3 projVelocity = projectile.getDeltaMovement().normalize();
                    dirX = -projVelocity.x * 0.5;
                    dirY = -projVelocity.y * 0.5 + 0.1;
                    dirZ = -projVelocity.z * 0.5;

                    PacketDistributor.sendToPlayersInDimension((ServerLevel) player.level(), new S2C_PacketSpawnAttackParticle(target.getId(), 10, isCritical, dirX, dirY, dirZ, AttackContext.hasExactHitPos(), AttackContext.getHitX(), AttackContext.getHitY(), AttackContext.getHitZ()));
                } else if (ItemHelper.isMeleeWeapon(weapon) || ItemHelper.isRangedWeapon(weapon)) {
                    WeaponComboStep step = PlayerHelper.lastComboStep(player);
                    float rotationOffset = 0f;

                    if (step != null) {
                        String animName = step.moveId.toLowerCase();
                        if (animName.contains("right")) {
                            rotationOffset = 45f;
                        } else if (animName.contains("left")) {
                            rotationOffset = -45f;
                        } else if (animName.contains("overhead") || animName.contains("slam")) {
                            dirY = 0.5;
                        }
                    }

                    float yaw = player.getYRot() + rotationOffset;
                    float rad = yaw * ((float) Math.PI / 180F);

                    if (dirY == 0) {
                        dirX = -Math.sin(rad) * 0.4;
                        dirZ = Math.cos(rad) * 0.4;
                        dirY = 0.1;
                    }

                    PacketDistributor.sendToPlayersInDimension((ServerLevel) player.level(), new S2C_PacketSpawnAttackParticle(target.getId(), 10, isCritical, dirX, dirY, dirZ, AttackContext.hasExactHitPos(), AttackContext.getHitX(), AttackContext.getHitY(), AttackContext.getHitZ()));
                    SoundEffects.playDamageImpactSound(target);
                }

                double x = target.getX();
                double y = target.getY() + target.getBbHeight();
                double z = target.getZ();

                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSpawnDamageNumber(event.getAmount(), isCritical, x, y, z));
                }
            }
        }

        if (source.is(DamageTypeTags.IS_FIRE)) {
            damageCategory = source.toString().toLowerCase();
        } else if (source.is(DamageTypes.MAGIC)) {
            damageCategory = source.toString().toLowerCase();
        }

        net.dndats.hackersandslashers.datapacks.enums.HitType hitType = AttackContext.getCurrentHitType();
        float squashRatio = 0f;
        boolean isLethal = false;
        
        if (hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH || hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.SLAM) {
            squashRatio = Mth.clamp((float)event.getAmount() / target.getMaxHealth(), 0.1f, 0.95f);
            isLethal = (target.getHealth() - event.getAmount()) <= 0;
        }

        PacketDistributor.sendToPlayersTrackingEntity(target, new S2C_PacketDamageFlashEffect(
                target.getId(), damageCategory, isCritical, 
                hitType, squashRatio, isLethal, 
                (float)AttackContext.getMoveDirX(), (float)AttackContext.getMoveDirY(), (float)AttackContext.getMoveDirZ()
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
        } else if (event.getEntity().getLastAttacker() instanceof net.minecraft.world.entity.Mob) {
            Float mobKbMult = net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager.CURRENT_MOB_KNOCKBACK_MULTIPLIER.get();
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

                boolean isRangedOrMeleeWeapon = ItemHelper.isMeleeWeapon(weapon)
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

                    WeaponStatOverride override = ItemHelper.resolvePresetStats(weapon);

                    // Calculates combo multipliers
                    float comboMultiplier;
                    float haste;

                    var attackAction = override != null && override.moveset != null ? override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event") : null;
                    if (attackAction == null || attackAction.oneHanded.isEmpty()) {
                        comboMultiplier = 1;
                    } else {
                        WeaponComboStep step = PlayerHelper.lastComboStep(player);

                        if (step != null) {
                            comboMultiplier = step.damageMultiplier != null ? step.damageMultiplier : 1.0f;
                            haste = step.haste;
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

                    float baseDamage = AttackContext.isIsPowerAttack() ? (event.getAmount()) * AttackContext.getPowerMultiplier() : event.getAmount() * comboMultiplier;
                    float totalDamageMultiplier = Math.max(1, processCriticalHitMultiplier(event, player));

                    float desiredFinalDamage = baseDamage * totalDamageMultiplier;

                    event.setAmount(desiredFinalDamage);
                    injectArmorPenetrationModifier(event, player);

                    net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step = net.dndats.hackersandslashers.utils.helper.PlayerHelper.lastComboStep(player);
                    if (step != null) {
                        net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor.executeEvent(player, targetEntity, step, "onAttackHit");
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
                ItemStack weapon;
                if (event.getSource().getDirectEntity() instanceof Projectile) {
                    weapon = player.getMainHandItem();
                } else {
                    ItemStack cachedWeapon = PlayerHelper.getLastAttackItem(player);
                    weapon = cachedWeapon.isEmpty() ? player.getMainHandItem() : cachedWeapon;
                }
            if (weapon.isEmpty()) return;

            PiercingStats generatedStats = calculatePiercingStats(weapon, player);
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(weapon.getItem());
            WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemId);

            float armorPen = (override != null && override.weaponAttributes != null && override.weaponAttributes.armorPenetration != null)
                    ? override.weaponAttributes.armorPenetration
                    : generatedStats.armorPenetration;

            float lethality = (override != null && override.weaponAttributes != null && override.weaponAttributes.lethality != null)
                    ? override.weaponAttributes.lethality
                    : generatedStats.lethality;

            if (armorPen <= 0f && lethality <= 0f) return;

            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reductionAmount) -> {
                int baseArmor = event.getEntity().getArmorValue();
                int reducedArmor = Math.max(0, baseArmor - (int) lethality);
                float finalArmor = reducedArmor * (1f - armorPen / 100f);
                float adjustedReduction = Math.min(finalArmor * 0.04f, 0.8f);

                float vanillaReduction = Math.min(baseArmor * 0.04f, 0.8f);
                if (vanillaReduction <= 0f) return 0f;

                return reductionAmount * (adjustedReduction / vanillaReduction);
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

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemId);

        if (override != null && override.weaponAttributes != null) {
            if (override.weaponAttributes.lethality != null) stats.lethality = override.weaponAttributes.lethality;
            if (override.weaponAttributes.armorPenetration != null) stats.armorPenetration = override.weaponAttributes.armorPenetration;
            return stats;
        }

        if (ServerConfig.ENABLE_AUTOGENERATED_ARMOR_PEN_ATTRIBUTES.get()) {
            float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
            float attackDamage = ItemHelper.getBaseAttackDamage(itemStack, player);
            WeaponWeight category = ItemHelper.getWeaponWeight(player, itemStack);

            if (category != null) {
                switch (category) {
                    case LIGHT -> {
                        float speedFactor = (float) Math.log(attackSpeed + 1.0);
                        float damageFactor = (float) Math.sqrt(attackDamage) * 0.35f;
                        stats.lethality = Math.min((speedFactor + damageFactor) * 2.75f, 80f);
                    }
                    case MEDIUM -> {
                        if (attackSpeed > 1.7f) {
                            float speedFactor = (float) Math.log(attackSpeed + 3.0);
                            float damageFactor = (float) Math.sqrt(attackDamage);
                            stats.armorPenetration = Math.min((speedFactor + damageFactor) * 2.75f, 80f);
                        }
                    }
                    default -> {}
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
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(itemId);

        boolean isMelee = ItemHelper.isMeleeWeapon(itemStack);
        boolean isRanged = ItemHelper.isRangedWeapon(itemStack);

        if (override != null && override.weaponAttributes != null && override.weaponAttributes.criticalMultiplier != null) {
            stats.baseMultiplier = override.weaponAttributes.criticalMultiplier;
        } else if (ServerConfig.ENABLE_AUTOGENERATED_CRITICAL_MULTIPLIER.get()) {
            if (isMelee) {
                float attackSpeed = ItemHelper.getAttackSpeed(itemStack, player);
                float attackDamage = ItemHelper.getBaseAttackDamage(itemStack, player);
                float attackSpeedFactor = (float) (Math.pow(attackSpeed - 1, 2) * 0.8f + Math.log(attackSpeed + 1) * 0.2f);
                float damageFactor = (float) Math.sqrt(attackDamage) * 0.025f;
                float categoryBonus = switch (ItemHelper.getWeaponWeight(player, itemStack)) {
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

        if (isMelee) {
            int sharpness = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "sharpness"));
            stats.enchantmentBonus = 1 + sharpness * 0.05f;
        } else if (isRanged) {
            int power = itemStack.getEnchantmentLevel(ItemHelper.getEnchantmentHolder(player.level(), "power"));
            stats.enchantmentBonus = 1 + power * 0.075f;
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
