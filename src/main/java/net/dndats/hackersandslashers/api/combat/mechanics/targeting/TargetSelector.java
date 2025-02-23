package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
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
                stats.decayThreat(HackersAndSlashers.serverConfig.default_tick_threat_decay);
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

    public static Optional<Player> getPrioritizedTarget(Mob mob) {
        return TargetSelectorHelper.getTargets(mob).entrySet().stream()
                .max(Comparator.comparingDouble(entry -> entry.getValue().getThreatLevel()))
                .map(Map.Entry::getKey);
    }

    public static void effectAppliedAggroStats(MobEffectEvent.Added event) {
        if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.hasAggroLeader(mob)) TargetSelectorHelper.setAggroLeader(player, mob, true);

            if (event.getEffectInstance() != null) {
                if (!event.getEffectInstance().getEffect().value().isBeneficial()) {
                    TargetSelectorHelper.addTarget(player, mob);

                    updateStats(AggroParameter.STATUS_EFFECT_APPLIED, event.getEffectInstance().getAmplifier() * 3, mob, player);
                }
            }
        } else if (event.getEffectSource() instanceof Player player && event.getEntity() instanceof Player targetPlayer) {
            if (event.getEffectInstance() != null) {
                if (event.getEffectInstance().getEffect().value().isBeneficial()) {
                    player.level().getEntitiesOfClass(Mob.class, targetPlayer.getBoundingBox().inflate(32)).stream().filter(mob ->
                            TargetSelectorHelper.containsTarget(targetPlayer, mob)).forEach(mob ->
                            updateStats(AggroParameter.PLAYER_ACTION, event.getEffectInstance().getAmplifier(), mob, player));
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
        if (event.getEntity() instanceof Player interactor && event.getTarget() instanceof Player interacted) {

            interactor.level().getEntitiesOfClass(Mob.class, interacted.getBoundingBox().inflate(32)).stream().filter(mob ->
                    TargetSelectorHelper.containsTarget(interacted, mob)).forEach(mob -> {
                TargetSelectorHelper.addTarget(interactor, mob);
                updateStats(AggroParameter.PLAYER_ACTION, HackersAndSlashers.serverConfig.player_interaction_base_value, mob, interactor);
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

            updateStats(AggroParameter.PLAYER_ACTION, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue() * HackersAndSlashers.serverConfig.player_action_bonus_value_multiplier) + HackersAndSlashers.serverConfig.player_action_base_value, mob, event.getEntity());
        }
    }

    public static void updateParryAggroStats(PlayerParryEvent event) {
        if (event.getDamagingEntity() instanceof Mob mob) {
            TargetSelectorHelper.addTarget(event.getEntity(), mob);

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
                    TargetSelectorHelper.isAggroLeader(player, mob) ? HackersAndSlashers.serverConfig.aggro_leader_bonus_multiplier : 1;

            if (parameter == AggroParameter.DAMAGE_DEALT) {
                stats.recordDamage(amount);
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.damage_dealt_weight)) * dpsMultiplier)) * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.PLAYER_ACTION) {
                stats.generateThreat((float) (amount * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.STATUS_EFFECT_APPLIED) {
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.status_effect_applied_weight)))) * aggroLeaderMultiplier - distanceFactor));
            }
            if (parameter == AggroParameter.DAMAGE_ABSORBED) {
                stats.recordMitigatedDamage(amount);
                stats.generateThreat((float) ((float)
                        (((amount * (HackersAndSlashers.serverConfig.damage_absorbed_weight)))) * aggroLeaderMultiplier - distanceFactor));
            }

        }
    }

}
