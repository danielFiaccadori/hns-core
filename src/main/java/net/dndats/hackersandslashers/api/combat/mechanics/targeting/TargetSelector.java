package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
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
                    mob.setTarget(newTarget);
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

    public static void updateDamageAggroStats(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof Player player) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            float multiplier = !TargetSelectorHelper.hasTargets(mob) ? 3F : 1;
            updateStats(AggroParameter.DAMAGE_DEALT, event.getAmount() * multiplier, mob, player);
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
                updateStats(AggroParameter.MITIGATED_DAMAGE, blockedDamage * 1.25F, mob, player);
            }
        }
    }

    public static void updateBlockAggroStats(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof Player player && event.getDamageSource().getEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            float multiplier = !TargetSelectorHelper.hasTargets(mob) ? 1.25F : 1;
            updateStats(AggroParameter.MITIGATED_DAMAGE, event.getBlockedDamage() * multiplier, mob, player);
        }
    }

    public static void updateBashAggroStats(PlayerBashEvent event) {
        if (event.getTarget() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(event.getEntity(), mob)) {
                TargetSelectorHelper.addTarget(event.getEntity(), mob);
            }

            float multiplier = !TargetSelectorHelper.hasTargets(mob) ? 1.25F : 1;
            updateStats(AggroParameter.MITIGATED_DAMAGE, (event.getEntity().getMaxHealth()
                    + event.getEntity().getArmorValue() * 0.25F) * multiplier, mob, event.getEntity());
        }
    }

    public static void updateParryAggroStats(PlayerParryEvent event) {
        if (event.getDamagingEntity() instanceof Mob mob) {
            if (!TargetSelectorHelper.containsTarget(event.getEntity(), mob)) {
                TargetSelectorHelper.addTarget(event.getEntity(), mob);
            }

            float multiplier = !TargetSelectorHelper.hasTargets(mob) ? 1.25F : 1;
            updateStats(AggroParameter.MITIGATED_DAMAGE, event.getMitigatedDamage() * multiplier, mob, event.getEntity());
        }
    }

    private static void updateStats(AggroParameter parameter, float amount, Mob mob, Player player) {
        AggroStats stats = TargetSelectorHelper.getTarget(player, mob);
        if (stats != null) {
            if (parameter == AggroParameter.DAMAGE_DEALT) {
                stats.recordDamage(amount);
                stats.generateThreat(amount * 1.25F, player, mob);
            }
            if (parameter == AggroParameter.MITIGATED_DAMAGE) {
                stats.addMitigatedDamage(amount);
                stats.generateThreat(amount * 0.5F, player, mob);
            }
        }
    }

}
