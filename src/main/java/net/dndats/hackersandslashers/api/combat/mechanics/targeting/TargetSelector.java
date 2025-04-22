package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.HealingDoneEvent;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.api.manager.stats.rewards.RewardOrbEntity;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public class TargetSelector {

    public static void targetSelectorBehavior(EntityTickEvent.Pre event) {

        if (event.getEntity() instanceof Mob mob && TargetSelectorHelper.hasTargets(mob)) {

            if (mob.getTarget() instanceof Player player) {
                player.sendSystemMessage(Component.literal(TargetSelectorHelper.getDebugStats(player, mob)));
            }

            // Sets the target to the highest threat player
            if (mob.isAggressive()) {
                Optional<Player> target = getPrioritizedTarget(mob);

                if (target.isPresent() && target.get().getTeam() != mob.getTeam()) {

                    Player newTarget = target.get();
                    Player currentTarget = (Player) mob.getTarget();

                    if (currentTarget == null ||
                            TargetSelectorHelper.getTarget(newTarget, mob).getThreatLevel() >
                                    TargetSelectorHelper.getTarget(currentTarget, mob).getThreatLevel() * 1.05) {
                        mob.setTarget(newTarget);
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
        if (event.getEntity() instanceof Mob mob && HackersAndSlashers.serverConfig.enable_combat_participation_bonus_exp) {
            if (TargetSelectorHelper.hasTargets(mob) && TargetSelectorHelper.getTargets(mob).size() > 0) {
                TargetSelectorHelper.getTargets(mob).forEach(
                        (player, combatStats) -> {
                            RewardOrbEntity.dropCombatReward(mob.level(), mob.position(), player, combatStats);
                        });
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
                        event.getEntity().sendSystemMessage(Component.literal("You healed someone in " + event.getHealingAmount()));
                        updateStats(AggroParameter.HEALING_DONE, event.getHealingAmount(), mob, event.getEntity());
                    }
            );
        }
    }

    public static void effectAppliedAggroStats(MobEffectEvent.Added event) {
        HackersAndSlashers.LOGGER.info("Effect applied: {}, with source {}", event.getEffectInstance(), event.getEffectSource());
        if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(player, mob);
            if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(player, mob, true);

            if (event.getEffectInstance() != null) {
                if (!event.getEffectInstance().getEffect().value().isBeneficial()) {
                    TargetSelectorHelper.addTarget(player, mob);

                    if (!mob.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                        updateStats(AggroParameter.ASSISTANCE,
                                event.getEffectInstance().getAmplifier() + event.getEffectInstance().getDuration(), mob, player);
                    }
                }
            }
        } else if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Player targetPlayer) {
            if (event.getEffectInstance() != null) {
                if (event.getEffectInstance().getEffect().value().isBeneficial()) {
                    if (!targetPlayer.hasEffect(event.getEffectInstance().getEffect()) || event.getEffectInstance().getEffect().value().isInstantenous()) {
                        player.level().getEntitiesOfClass(Mob.class, targetPlayer.getBoundingBox().inflate(32)).stream().filter(mob ->
                                TargetSelectorHelper.containsTarget(targetPlayer, mob)).forEach(mob ->
                                updateStats(AggroParameter.ASSISTANCE,
                                        event.getEffectInstance().getAmplifier() + event.getEffectInstance().getDuration(), mob, player));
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

    public static void updateReducedDamageAggroStats(LivingIncomingDamageEvent event) {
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

    public static void updatePlayerInteractionAggroStats(PlayerInteractEvent.EntityInteractSpecific event) {
        HackersAndSlashers.LOGGER.info("Player interaction detected!");
        if (event.getEntity() instanceof Player interactor && event.getTarget() instanceof Player interacted) {

            interactor.level().getEntitiesOfClass(Mob.class, interacted.getBoundingBox().inflate(32)).stream().filter(mob ->
                    TargetSelectorHelper.containsTarget(interacted, mob)).forEach(mob -> {
                TargetSelectorHelper.addTarget(interactor, mob);
                updateStats(AggroParameter.ASSISTANCE, HackersAndSlashers.serverConfig.player_interaction_base_value, mob, interactor);
            });
        }
    }

    public static void updateBlockAggroStats(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof Player player && event.getDamageSource().getEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(player, mob);

            if (player.isBlocking()) {
                updateStats(AggroParameter.DAMAGE_ABSORBED, (event.getEntity().getMaxHealth()
                        + event.getEntity().getArmorValue() * HackersAndSlashers.serverConfig.player_action_bonus_value_multiplier) + HackersAndSlashers.serverConfig.player_action_base_value, mob, player);
            }
        }
    }

    public static void updateBashAggroStats(PlayerBashEvent event) {
        if (event.getTarget() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(event.getEntity(), mob);

            updateStats(AggroParameter.ASSISTANCE, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue() * HackersAndSlashers.serverConfig.player_action_bonus_value_multiplier) + HackersAndSlashers.serverConfig.player_action_base_value, mob, event.getEntity());
        }
    }

    public static void updateParryAggroStats(PlayerParryEvent event) {
        if (event.getDamagingEntity() instanceof Mob mob) {

            updateStats(AggroParameter.DAMAGE_ABSORBED, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue() * HackersAndSlashers.serverConfig.player_action_bonus_value_multiplier) + HackersAndSlashers.serverConfig.player_action_base_value, mob, event.getEntity());
        }
    }

    private static void updateStats(AggroParameter parameter, double amount, Mob mob, Player player) {
        CombatStats stats = TargetSelectorHelper.getTarget(player, mob);
        if (stats != null) {

            double dpsMultiplier = 1.0 + (stats.getDPS() / 10.0);

            double distance = EntityHelper.getDistanceBetweenEntities(player, mob);
            boolean isRanged = distance > 5;
            double distanceFactor = isRanged ? (distance * 0.5) : 0;

            double aggroLeaderMultiplier =
                    TargetSelectorHelper.isAggroLeader(player, mob) ? HackersAndSlashers.serverConfig.aggro_leader_multiplier : 1;

            if (parameter == AggroParameter.DAMAGE_DEALT) {
                stats.recordDamage(amount);
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.damage_dealt_weight)) * dpsMultiplier)) * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.ASSISTANCE) {
                if (amount == 1) {
                    stats.addPlayerAssistance();
                } else {
                    stats.recordEffectsApplied((int) amount);
                }
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.player_interaction_weight)) * dpsMultiplier)) * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.HEALING_DONE) {
                stats.recordHealingDone(amount);
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.healing_done_weight)))) * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.DAMAGE_ABSORBED) {
                stats.recordMitigatedDamage(amount);
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.damage_absorbed_weight)))) * aggroLeaderMultiplier - distanceFactor));
            }

        }
    }

}