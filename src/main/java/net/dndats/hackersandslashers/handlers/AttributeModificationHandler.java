package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.MobAttributeModifier;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class AttributeModificationHandler {

    @SubscribeEvent
    public static void handleModifyAttributes(EntityJoinLevelEvent event) {
        try {
            MobAttributeModifier.replaceFollowRange(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
