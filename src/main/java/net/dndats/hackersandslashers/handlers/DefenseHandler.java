package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

/**
 * Intercepts server/common combat events related to defense and delegates execution to {@link DefenseManager}.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class DefenseHandler {

    @SubscribeEvent
    public static void updateLostHealth(LivingIncomingDamageEvent event) {
        try {
            if (event.getEntity() instanceof Mob target && event.getSource().getEntity() instanceof Player) {
                EntityHelper.updateLostHealth(target);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onDefenseReduceKnockback(LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (player.getData(ModDataAttachments.IS_PARRYING).getIsParrying()) {
            event.setStrength(0.2F);
        }
    }

    @SubscribeEvent
    public static void handleDefenseBehavior(LivingIncomingDamageEvent event) {
        try {
            DefenseManager.handleIncomingDamage(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}

