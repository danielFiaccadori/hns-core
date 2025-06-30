package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.extras.MobArmorSounds;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ExtrasHandler {

    @SubscribeEvent
    public static void handleMobArmorSounds(PlayLevelSoundEvent.AtPosition event) {
        try {
            MobArmorSounds.playArmorSounds(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
