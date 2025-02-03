package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class TargetSelector {

    public static void targetSelectorBehavior(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && TargetSelectorHelper.hasTargets(mob)) {
            if (mob.isAggressive()) {
                getPrioritizedTarget(mob).ifPresent(mob::setTarget);
            }
        }
    }

    public static void updateTargets(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof Player player) {
            if (!TargetSelectorHelper.containsTarget(player, mob)) {
                TargetSelectorHelper.addTarget(player, mob);
            }
            updateAggroModuleStats(mob, player, event.getAmount(),0, EntityHelper.getDistanceBetweenEntities(mob, player));
        }
    }

    private static Optional<Player> getPrioritizedTarget(Mob mob) {
        HashMap<Player, AggroStats> possibleTargets = TargetSelectorHelper.getTargets(mob);
        Optional<Player> highestScorePlayer = Optional.empty();
        double highestScore = Double.NEGATIVE_INFINITY;

        for (Map.Entry<Player, AggroStats> entry : possibleTargets.entrySet()) {
            Player player = entry.getKey();
            AggroStats stats = entry.getValue();

            double score = stats.getDamageDealt() * 2
                    + stats.getDamageFrequency()
                    - stats.getDistance();

            if (score > highestScore) {
                highestScore = score;
                highestScorePlayer = Optional.of(player);
            }
        }

        return highestScorePlayer;
    }

    private static void updateAggroModuleStats(Mob mob, Player player, double damageDealt, int damageFrequency, double distance) {
        TargetSelectorHelper.getTarget(player, mob).setDamageDealt(damageDealt);
        TargetSelectorHelper.getTarget(player, mob).setDistance(distance);
        TargetSelectorHelper.getTarget(player, mob).setDamageFrequency(damageFrequency);

    }

}
