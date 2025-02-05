package net.dndats.hackersandslashers.api.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.events.DealCriticalHitEvent;
import net.dndats.hackersandslashers.api.interfaces.ICritical;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// MANAGES CRITICAL TYPES REGISTERED
public class CriticalManager {

    private static final float MULTIPLIER_CAP = 50;

    /// To add a new critical hit, create a new logic and an object. After that, register it in the mod constructor.
    /// This class is a registerer and manager for the critical types, putting them at the list above:

    private static final List<ICritical> criticalTypes = new ArrayList<>();

    /**
     * Registers a critical type at the list
     * @param critical Carries a Critical hit
     */

    public static void registerCritical(ICritical critical) {
        criticalTypes.add(critical);
    }

    /**
     * This method is important! It intermediates the critical to the list.
     * It searches for all critical types applicable on that condition and call the applier of the respective critical type.
     * @param event Triggers at a damage event
     */

    public static boolean applyCriticalHit(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() instanceof Player player) {
                float totalDamageMultiplier = processCriticalHitMultiplier(event, player);

                if (totalDamageMultiplier <= 0) return false;

                float finalAmount = CombatHelper.dealCriticalDamage(totalDamageMultiplier, event);
                HackersAndSlashers.LOGGER.info("Dealt {} with multiplier of {}", finalAmount, totalDamageMultiplier);
                return true;
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to process critical: {}", e.getMessage());
        }
        return false;
    }

    /**
     * This helper method is used to calculate the total damage multiplier of the critical hits.
     *
     * @param event: the damage event
     * @param player: the player attempting to deal a critical
     * @return the final value of the multiplier
     */

    private static float processCriticalHitMultiplier(LivingIncomingDamageEvent event, Player player) {
        float totalDamageMultiplier = 0;
        for (ICritical critical : criticalTypes) {
            ICriticalLogic logic = critical.getLogic();

            if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                if (!logic.canBeApplied(projectile, event.getEntity())) continue;
            }
            if (!logic.canBeApplied(player, event.getEntity())) continue;

            float baseMultiplier = logic.getDamageMultiplier();
            float additionalMultiplier = HackersAndSlashers.serverConfig.enable_additional_multipliers ? logic.getAdditionalModifiers(event) : 0;
            float finalMultiplier = baseMultiplier + additionalMultiplier;

            DealCriticalHitEvent triggeredEvent;

            if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                triggeredEvent = triggerCriticalEvent(event.getEntity(),
                        event.getAmount(), finalMultiplier, event.getAmount(), logic, projectile);
            } else {
                triggeredEvent = triggerCriticalEvent(event.getEntity(),
                        event.getAmount(), finalMultiplier, event.getAmount(), logic, null);
            }

            if (triggeredEvent.isCanceled()) {
                continue;
            }

            totalDamageMultiplier += triggeredEvent.getMultiplier();
            logic.applyOnHitFunction(event);

        }

        return Math.min(totalDamageMultiplier, MULTIPLIER_CAP);
    }

    private static DealCriticalHitEvent triggerCriticalEvent(LivingEntity sourceEntity,
                                             float amount,
                                             float multiplier,
                                             float finalAmount,
                                             ICriticalLogic condition,
                                             Entity directSourceEntity) {

        DealCriticalHitEvent event;

        if (directSourceEntity != null) {
            event = new DealCriticalHitEvent(
                    sourceEntity, amount, multiplier, finalAmount, directSourceEntity, condition
            );
        } else {
            event = new DealCriticalHitEvent(
                    sourceEntity, amount, multiplier, finalAmount, condition
            );
        }

        NeoForge.EVENT_BUS.post(event);

        return event;
    }

}
