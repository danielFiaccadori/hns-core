package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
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

        public static void generateDamageThreat(LivingIncomingDamageEvent event) {
            if (event.getEntity() instanceof Mob mob && event.getSource().getEntity() instanceof Player player) {
                if (!TargetSelectorHelper.containsTarget(player, mob)) {
                    TargetSelectorHelper.addTarget(player, mob);
                }
                updateAggroStats(
                        mob,
                        player,
                        event.getAmount(),
                        EntityHelper.getDistanceBetweenEntities(mob, player));
            }
        }

        private static Optional<Player> getPrioritizedTarget(Mob mob) {
            return TargetSelectorHelper.getTargets(mob).entrySet().stream()
                    .max(Comparator.comparingDouble(entry -> entry.getValue().getThreatLevel()))
                    .map(Map.Entry::getKey);
        }

        private static void updateAggroStats(Mob mob, Player player, double damageDealt, double distance) {
            TargetSelectorHelper.getTarget(player, mob).generateThreat(damageDealt, distance);
        }

    }
