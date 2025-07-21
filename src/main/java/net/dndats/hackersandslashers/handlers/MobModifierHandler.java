package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.modifier.MobModifierBehavior;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class MobModifierHandler {

    @SubscribeEvent
    public static void handleRedirectArrowStrength(EntityJoinLevelEvent event) {
        try {
            MobModifierBehavior.redirectProjectileStrength(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
