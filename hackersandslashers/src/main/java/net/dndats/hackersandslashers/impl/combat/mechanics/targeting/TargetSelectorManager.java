package net.dndats.hackersandslashers.impl.combat.mechanics.targeting;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.events.PlayerBashEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public class TargetSelectorManager {

    public static void targetSelectorBehavior(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;

        if (event.getEntity() instanceof Mob mob) {

            if (TargetSelectorHelper.hasTargets(mob)) {

                //Removes stealth targets from the aggro list
                if (mob.getTarget() instanceof Player player) {
                    double alertLevel = EntityHelper.getSightLevel(player, mob);

                    if (alertLevel < 90) {
                        TargetSelectorHelper.stopTargeting(mob, player);
                    }
                }

                // Sets the target to the highest threat entity
                if (mob.isAggressive()) {
                    if (DatapackHelper.canChangeTarget(mob)){
                        Optional<LivingEntity> target = getPrioritizedTarget(mob);

                        LivingEntity currentTargetEntity = mob.getTarget();
                        LivingEntity currentTarget = null;
                        if (currentTargetEntity instanceof LivingEntity) {
                            currentTarget = currentTargetEntity;
                        }

                        if (target.isPresent()) {
                            LivingEntity newTarget = target.get();

                            CombatStats newTargetStats = TargetSelectorHelper.getTarget(newTarget, mob);
                            CombatStats currentTargetStats = (currentTarget != null) ? TargetSelectorHelper.getTarget(currentTarget, mob) : null;

                            boolean shouldSwitch = false;
                            if (currentTarget == null || currentTargetStats == null) {
                                shouldSwitch = true;
                            } else if (newTargetStats != null) {
                                shouldSwitch = newTargetStats.getThreatLevel() > currentTargetStats.getThreatLevel();
                            }

                            if (shouldSwitch && newTarget != currentTarget
                                    && !TargetSelectorHelper.isFriendly(mob, newTarget)
                                    && TargetSelectorHelper.canTarget(mob, newTarget)) {
                                TargetSelectorHelper.changeTargetTo(mob, newTarget);
                            }
                        }
                    }
                }

                // Decays aggro for each entity
                TargetSelectorHelper.getTargets(mob).values().forEach(stats -> {
                    stats.updateDPS();
                    stats.decayThreat(ServerConfig.DEFAULT_PER_TICK_THREAT_DECAY.get());
                });

                // Assign a new aggro leader if the current one dies
                TargetSelectorHelper.getTargets(mob).keySet().forEach(target -> {
                    if (!target.isAlive()) {
                        if (TargetSelectorHelper.getTarget(target, mob).isAggroLeader()) {
                            TargetSelectorHelper.setAggroLeader(target, mob, false);

                            Optional<LivingEntity> newLeader = TargetSelectorHelper.getTargets(mob).entrySet().stream()
                                    .filter(entry -> entry.getKey().isAlive())
                                    .max(Comparator.comparingDouble(entry -> entry.getValue().getThreatLevel()))
                                    .map(Map.Entry::getKey);

                            newLeader.ifPresent(newAggroLeader -> TargetSelectorHelper.setAggroLeader(newAggroLeader, mob, true));
                        }
                    }
                });

                if (TargetSelectorHelper.hasAggroLeader(mob)) {
                    TargetSelectorHelper.getTargets(mob).keySet().forEach(target -> {
                        if (TargetSelectorHelper.isAggroLeader(target, mob) && TargetSelectorHelper.getTarget(target, mob).getThreatLevel() == 0) {
                            TargetSelectorHelper.setAggroLeader(target, mob, false);
                        }
                    });
                }

                if (mob.getTarget() == null && !mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
                    TargetSelectorHelper.clearTargets(mob);
                }
            }
        }
    }

    public static Optional<LivingEntity> getPrioritizedTarget(Mob mob) {
        return TargetSelectorHelper.getTargets(mob).entrySet().stream()
                .max(Comparator.comparingDouble(entry -> entry.getValue().getThreatLevel()))
                .map(Map.Entry::getKey);
    }

    public static void onHealingDoneAggroStats(HealingDoneEvent event) {
        if (event.getTargetEntity() instanceof LivingEntity target) {
            target.level().getEntitiesOfClass(Mob.class, event.getEntity().getBoundingBox().inflate(32)).stream().filter(mob ->
                    TargetSelectorHelper.containsTarget(event.getEntity(), mob)).forEach(mob -> {
                        TargetSelectorHelper.addTarget(event.getEntity(), mob);
                        updateStats(AggroParameter.HEALING_DONE, event.getHealingAmount(), mob, event.getEntity());
                    }
            );
        }
    }

    public static void effectAppliedAggroStats(MobEffectEvent.Added event) {
        if (event.getEffectSource() instanceof LivingEntity effectApplier && event.getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(effectApplier, mob);
            if (!TargetSelectorHelper.hasAggroLeader(mob))
                TargetSelectorHelper.setAggroLeader(effectApplier, mob, true);

            event.getEffectInstance();
            if (!event.getEffectInstance().getEffect().value().isBeneficial()) {
                TargetSelectorHelper.addTarget(effectApplier, mob);

                if (!mob.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                    updateStats(AggroParameter.EFFECT_APPLIED,
                            event.getEffectInstance().getDuration(), mob, effectApplier);
                }
            }
        } else if (event.getEffectSource() instanceof LivingEntity effectApplier && event.getEntity() instanceof Player targetPlayer) {
            event.getEffectInstance();
            if (event.getEffectInstance().getEffect().value().isBeneficial()) {
                if (!targetPlayer.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                    effectApplier.level().getEntitiesOfClass(Mob.class, targetPlayer.getBoundingBox().inflate(32)).stream().filter(mob ->
                            TargetSelectorHelper.containsTarget(targetPlayer, mob)).forEach(mob ->
                            updateStats(AggroParameter.EFFECT_APPLIED,
                                    event.getEffectInstance().getDuration(), mob, effectApplier));
                }
            }
        }
    }

    public static void updateDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof LivingEntity attacker) {
            Entity directAttacker = event.getSource().getDirectEntity();

            if (directAttacker instanceof LivingEntity directEntity) {
                TargetSelectorHelper.addTarget(directEntity, mob);
                if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(directEntity, mob, true);

                if (event.getAmount() > 1) {
                    updateStats(AggroParameter.DAMAGE_DEALT, event.getAmount(), mob, directEntity);
                }
            } else if (directAttacker == null) {
                TargetSelectorHelper.addTarget(attacker, mob);
                if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(attacker, mob, true);

                if (event.getAmount() > 1) {
                    updateStats(AggroParameter.DAMAGE_DEALT, event.getAmount(), mob, attacker);
                }
            }
        }
    }

    public static void updateAbsorbedDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof LivingEntity absorber && event.getSource().getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(absorber, mob);

            float rawDamage = event.getOriginalAmount();
            float finalDamage = event.getAmount();
            float blockedDamage = rawDamage - finalDamage;

            if (blockedDamage <= 0) {
                float armor = (float) absorber.getAttributeValue(Attributes.ARMOR);
                float armorToughness = (float) absorber.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                rawDamage = finalDamage / (1 - (armor * 0.04f / (1 + 0.2f * armorToughness)));
                blockedDamage = rawDamage - finalDamage;
                updateStats(AggroParameter.DAMAGE_ABSORBED, blockedDamage, mob, absorber);
            }

        }
    }

    public static void updateBlockAggroStats(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof LivingEntity blocker && event.getDamageSource().getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(blocker, mob);

            if (blocker.isBlocking()) {
                updateStats(AggroParameter.DAMAGE_ABSORBED, event.getBlockedDamage(), mob, blocker);
            }
        }
    }

    public static void updateBashAggroStats(PlayerBashEvent event) {
        if (event.getTarget() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(event.getEntity(), mob);

            updateStats(AggroParameter.TAUNT_APPLIED, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue()), mob, event.getEntity());
        }
    }

    private static void updateStats(AggroParameter parameter, double amount, Mob mob, LivingEntity toUpdateStats) {
        CombatStats stats = TargetSelectorHelper.getTarget(toUpdateStats, mob);
        if (stats != null) {

            double dpsMultiplier = 1.0 + (stats.getDPS() / 10.0);

            double distance = EntityHelper.getDistanceBetweenEntities(toUpdateStats, mob);
            double maxDistance = 16.0;
            double clampedDistance = Math.min(distance, maxDistance);
            double proximityBonus = 2.0 - (clampedDistance / maxDistance); // <-- from 1.0 up to 2.0

            double aggroLeaderMultiplier = TargetSelectorHelper.isAggroLeader(toUpdateStats, mob)
                    ? ServerConfig.AGGRO_LEADER_MULTIPLIER.get()
                    : 1.0;

            double threatBonusMultiplier = dpsMultiplier + proximityBonus + aggroLeaderMultiplier;

            switch (parameter) {
                case DAMAGE_DEALT -> {
                    stats.recordDamage(amount);
                    stats.generateThreat((float) (1 * ServerConfig.DAMAGE_DEALT_WEIGHT.get() * threatBonusMultiplier));
                }
                case TAUNT_APPLIED -> {
                    stats.recordEffectTicksApplied((int) amount);
                    stats.generateThreat((float) (1 * ServerConfig.TAUNT_APPLIED_WEIGHT.get() * threatBonusMultiplier));
                }
                case HEALING_DONE -> {
                    stats.recordHealingDone(amount);
                    stats.generateThreat((float) (amount * ServerConfig.HEALING_DONE_WEIGHT.get() * threatBonusMultiplier));
                }
                case DAMAGE_ABSORBED -> {
                    stats.recordDamageAbsorbed(amount);
                    stats.generateThreat((float) (1 * ServerConfig.DAMAGE_ABSORBED_WEIGHT.get() * threatBonusMultiplier));
                }
                case EFFECT_APPLIED -> {
                    stats.recordEffectTicksApplied((int) amount);
                    stats.generateThreat((float) (1 * ServerConfig.EFFECT_APPLIED_WEIGHT.get() * threatBonusMultiplier));
                }
            }
        }
    }

}