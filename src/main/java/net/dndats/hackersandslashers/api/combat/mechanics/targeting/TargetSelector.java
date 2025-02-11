package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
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

            if (mob.getTarget() instanceof Player player) {
                AggroStats stats = TargetSelectorHelper.getTarget(player, mob);
                mob.setCustomNameVisible(true);
                mob.setCustomName(Component.literal(stats.getThreatStats()));
            }

            if (mob.isAggressive()) {
                Optional<Player> target = getPrioritizedTarget(mob);

                if (target.isPresent()) {
                    Player newTarget = target.get();
                    Player currentTarget = (Player) mob.getTarget();

                    if (currentTarget == null ||
                            TargetSelectorHelper.getTarget(newTarget, mob).getThreatLevel() >
                                    TargetSelectorHelper.getTarget(currentTarget, mob).getThreatLevel() * 1.1) {
                        mob.setTarget(newTarget);
                    }
                }
            }

            TargetSelectorHelper.getTargets(mob).values().forEach(stats -> {
                stats.updateDPS();
                stats.decayThreat(0.1);
            });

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
            if (event.getEffectInstance() != null) {
                if (!event.getEffectInstance().getEffect().value().isBeneficial()) {
                if (!TargetSelectorHelper.containsTarget(player, mob)) {
                    TargetSelectorHelper.addTarget(player, mob);
                }

                updateStats(AggroParameter.INTERACTION, 10, mob, player);
                }
            }
        }
    }


    public static void updateDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof Player player) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            updateStats(AggroParameter.DAMAGE_DEALT, event.getAmount(), mob, player);
        }
    }

    public static void updateReducedDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            float rawDamage = event.getOriginalAmount();
            float finalDamage = event.getAmount();
            float blockedDamage = rawDamage - finalDamage;

            if (blockedDamage <= 0) {
                float armor = (float) player.getAttributeValue(Attributes.ARMOR);
                float armorToughness = (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                rawDamage = finalDamage / (1 - (armor * 0.04f / (1 + 0.2f * armorToughness)));
                blockedDamage = rawDamage - finalDamage;
            }

            if (blockedDamage > 0) {
                updateStats(AggroParameter.MITIGATED_DAMAGE, blockedDamage, mob, player);
            }
        }
    }

    public static void updatePlayerInteractionAggroStats(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof Player interactor && event.getTarget() instanceof Player interacted) {

            interactor.level().getEntitiesOfClass(Mob.class, interacted.getBoundingBox().inflate(32)).stream().filter(mob ->
                    TargetSelectorHelper.containsTarget(interacted, mob)).forEach(mob ->
                    updateStats(AggroParameter.INTERACTION, 5, mob, interactor));
        }
    }

    public static void updateBlockAggroStats(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof Player player && event.getDamageSource().getEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            updateStats(AggroParameter.MITIGATED_DAMAGE, event.getBlockedDamage(), mob, player);
        }
    }

    public static void updateBashAggroStats(PlayerBashEvent event) {
        if (event.getTarget() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(event.getEntity(), mob)) {
                TargetSelectorHelper.addTarget(event.getEntity(), mob);
            }

            updateStats(AggroParameter.MITIGATED_DAMAGE, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue() * 0.25F), mob, event.getEntity());
        }
    }

    public static void updateParryAggroStats(PlayerParryEvent event) {
        if (event.getDamagingEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(event.getEntity(), mob)) {
                TargetSelectorHelper.addTarget(event.getEntity(), mob);
            }

            updateStats(AggroParameter.MITIGATED_DAMAGE, event.getMitigatedDamage(), mob, event.getEntity());
        }
    }

    private static void updateStats(AggroParameter parameter, float amount, Mob mob, Player player) {
        AggroStats stats = TargetSelectorHelper.getTarget(player, mob);
        if (stats != null) {
            float multiplier = !TargetSelectorHelper.hasTargets(mob) ? 3F : 1;

            if (parameter == AggroParameter.DAMAGE_DEALT) {
                stats.recordDamage(amount);
                stats.generateThreat((amount * 1.25F) * multiplier, player, mob);
            }
            if (parameter == AggroParameter.INTERACTION) {
                stats.addMitigatedDamage(amount);
                stats.generateThreat((amount * 0.75F) * multiplier, player, mob);
            }
            if (parameter == AggroParameter.MITIGATED_DAMAGE) {
                stats.generateThreat((amount * 0.5F) * multiplier, player, mob);
            }
        }
    }

}
