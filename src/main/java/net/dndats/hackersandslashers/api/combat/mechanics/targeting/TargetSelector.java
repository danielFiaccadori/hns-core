package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.HealingDoneEvent;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.manager.stats.rewards.RewardOrbEntity;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public class TargetSelector {

    public static void targetSelectorBehavior(EntityTickEvent.Pre event) {

        if (event.getEntity() instanceof Mob mob && TargetSelectorHelper.hasTargets(mob)) {

            if (mob.getTarget() instanceof Player player) {
                TargetSelectorHelper.getTargets(mob).forEach((target, stats) -> {
                    target.sendSystemMessage(Component.literal(TargetSelectorHelper.getDebugStats(target, mob)));
                });
            }

            // Sets the target to the highest threat player
            if (mob.isAggressive()) {
                Optional<Player> target = getPrioritizedTarget(mob);

                if (target.isPresent()) {
                    Player newTarget = target.get();
                    Player currentTarget = (Player) mob.getTarget();

                    boolean shouldSwitch = currentTarget == null
                            || TargetSelectorHelper.getTarget(newTarget, mob).getThreatLevel() >
                            TargetSelectorHelper.getTarget(currentTarget, mob).getThreatLevel() * 1.05;

                    if (shouldSwitch && newTarget != currentTarget) {
                        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                        mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
                        mob.setLastHurtByMob(null);
                        mob.setTarget(null);
                        mob.setTarget(newTarget);
                        EntityHelper.setCurrentTargetId(mob, newTarget);
                        mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, newTarget);
                        mob.getBrain().setMemory(MemoryModuleType.ANGRY_AT, newTarget.getUUID());

                        HackersAndSlashers.LOGGER.info("Mob {} changed its target to {} due to threat value.",
                                mob.getName().getString(), newTarget.getName().getString());
                    }
                }

            }

            // Decays aggro for each player
            TargetSelectorHelper.getTargets(mob).values().forEach(stats -> {
                stats.updateDPS();
                stats.decayThreat(HackersAndSlashers.serverConfig.default_per_tick_threat_decay);
            });

            // Assign a new aggro leader if the current one dies
            TargetSelectorHelper.getTargets(mob).keySet().forEach(player -> {
                if (!player.isAlive()) {
                    if (TargetSelectorHelper.getTarget(player, mob).isAggroLeader()) {
                        TargetSelectorHelper.setAggroLeader(player, mob, false);

                        Optional<Player> newLeader = TargetSelectorHelper.getTargets(mob).entrySet().stream()
                                .filter(entry -> entry.getKey().isAlive())
                                .max(Comparator.comparingDouble(entry -> entry.getValue().getThreatLevel()))
                                .map(Map.Entry::getKey);

                        newLeader.ifPresent(newAggroLeader -> TargetSelectorHelper.setAggroLeader(newAggroLeader, mob, true));
                    }
                }
            });

            if (TargetSelectorHelper.hasAggroLeader(mob)) {
                TargetSelectorHelper.getTargets(mob).keySet().forEach(player -> {
                    if (TargetSelectorHelper.isAggroLeader(player, mob) && TargetSelectorHelper.getTarget(player, mob).getThreatLevel() == 0) {
                        TargetSelectorHelper.setAggroLeader(player, mob, false);
                    }
                });
            }

            if (mob.getTarget() == null) {
                TargetSelectorHelper.clearTargets(mob);
            }
        }
    }

    // New
    public static void distributeRewardsOnMobDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && HackersAndSlashers.serverConfig.enable_reward_orb) {
            if (TargetSelectorHelper.hasTargets(mob) && TargetSelectorHelper.getTargets(mob).size() > 1) {
                TargetSelectorHelper.getTargets(mob).forEach(
                        (player, combatStats) ->
                                RewardOrbEntity.dropCombatReward(mob.level(), mob.position(), player, combatStats));
            }
            TargetSelectorHelper.clearTargets(mob);
        }
    }

    public static Optional<Player> getPrioritizedTarget(Mob mob) {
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
        if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(player, mob);
            if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(player, mob, true);

            if (event.getEffectInstance() != null) {
                if (!event.getEffectInstance().getEffect().value().isBeneficial()) {
                    TargetSelectorHelper.addTarget(player, mob);

                    if (!mob.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                        updateStats(AggroParameter.EFFECT_APPLIED,
                                event.getEffectInstance().getDuration(), mob, player);
                    }
                }
            }
        } else if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Player targetPlayer) {
            if (event.getEffectInstance() != null) {
                if (event.getEffectInstance().getEffect().value().isBeneficial()) {
                    if (!targetPlayer.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                        player.level().getEntitiesOfClass(Mob.class, targetPlayer.getBoundingBox().inflate(32)).stream().filter(mob ->
                                TargetSelectorHelper.containsTarget(targetPlayer, mob)).forEach(mob ->
                                updateStats(AggroParameter.EFFECT_APPLIED,
                                        event.getEffectInstance().getDuration(), mob, player));
                    }
                }
            }
        }
    }

    public static void updateDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof Player player) {
            TargetSelectorHelper.addTarget(player, mob);
            if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(player, mob, true);

            updateStats(AggroParameter.DAMAGE_DEALT, event.getAmount(), mob, player);
        }
    }

    public static void updateAbsorbedDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(player, mob);

            float rawDamage = event.getOriginalAmount();
            float finalDamage = event.getAmount();
            float blockedDamage = rawDamage - finalDamage;

            if (blockedDamage <= 0) {
                float armor = (float) player.getAttributeValue(Attributes.ARMOR);
                float armorToughness = (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                rawDamage = finalDamage / (1 - (armor * 0.04f / (1 + 0.2f * armorToughness)));
                blockedDamage = rawDamage - finalDamage;
                updateStats(AggroParameter.DAMAGE_ABSORBED, blockedDamage, mob, player);
            }

        }
    }

    public static void updateBlockAggroStats(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof Player player && event.getDamageSource().getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(player, mob);

            if (player.isBlocking()) {
                updateStats(AggroParameter.DAMAGE_ABSORBED, event.getBlockedDamage(), mob, player);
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

    private static void updateStats(AggroParameter parameter, double amount, Mob mob, Player player) {
        CombatStats stats = TargetSelectorHelper.getTarget(player, mob);
        if (stats != null) {

            double dpsMultiplier = 1.0 + (stats.getDPS() / 10.0);

            double distance = EntityHelper.getDistanceBetweenEntities(player, mob);
            double maxDistance = 16.0;
            double clampedDistance = Math.min(distance, maxDistance);
            double proximityBonus = 2.0 - (clampedDistance / maxDistance); // <-- from 1.0 up to 2.0

            double aggroLeaderMultiplier = TargetSelectorHelper.isAggroLeader(player, mob)
                    ? HackersAndSlashers.serverConfig.aggro_leader_multiplier
                    : 1.0;

            double threatBonusMultiplier = dpsMultiplier + proximityBonus + aggroLeaderMultiplier;

            switch (parameter) {
                case DAMAGE_DEALT -> {
                    stats.recordDamage(amount);
                    stats.generateThreat((float) (1 * HackersAndSlashers.serverConfig.damage_dealt_weight * threatBonusMultiplier));
                }
                case TAUNT_APPLIED -> {
                    stats.recordEffectTicksApplied((int) amount);
                    stats.generateThreat((float) (1 * HackersAndSlashers.serverConfig.taunt_applied_weight * threatBonusMultiplier));
                }
                case HEALING_DONE -> {
                    stats.recordHealingDone(amount);
                    stats.generateThreat((float) (amount * HackersAndSlashers.serverConfig.healing_done_weight * threatBonusMultiplier));
                }
                case DAMAGE_ABSORBED -> {
                    stats.recordDamageAbsorbed(amount);
                    stats.generateThreat((float) (1 * HackersAndSlashers.serverConfig.damage_absorbed_weight * threatBonusMultiplier));
                }
                case EFFECT_APPLIED -> {
                    stats.recordEffectTicksApplied((int) amount);
                    stats.generateThreat((float) (1 * HackersAndSlashers.serverConfig.effect_applied_weight * threatBonusMultiplier));
                }
            }

            HackersAndSlashers.LOGGER.info("Player {} generated {} threat of type {}", player.getName(), amount, parameter.name());
        }
    }


}