package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.reward.RewardManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Intercepts mob death and XP drop events to delegate group XP distribution
 * to the RewardManager. Cancels vanilla XP when group rewards are distributed.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class RewardHandler {

    /**
     * Tracks mobs that had their XP replaced by RewardOrbs this tick.
     * Uses a WeakHashMap to avoid memory leaks if entities aren't cleaned up.
     */
    private static final Set<Mob> groupRewardedMobs =
            Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void onMobDeath(LivingDeathEvent event) {
        try {
            if (event.getEntity().level().isClientSide()) return;

            if (event.getEntity() instanceof Mob mob) {
                boolean distributed = RewardManager.tryDistributeGroupRewards(mob, event.getSource().getEntity());
                if (distributed) {
                    groupRewardedMobs.add(mob);
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        try {
            if (event.getEntity() instanceof Mob mob) {
                if (groupRewardedMobs.remove(mob)) {
                    event.setCanceled(true);
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }
}
