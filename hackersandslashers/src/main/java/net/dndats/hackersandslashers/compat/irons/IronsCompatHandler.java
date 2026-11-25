package net.dndats.hackersandslashers.compat.irons;

import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;

public class IronsCompatHandler {

    public static void register() {
        NeoForge.EVENT_BUS.register(new IronsCompatHandler());
        HackersAndSlashers.LOGGER.info("Loaded compatibility with Iron's Spellbooks");
    }

    @SubscribeEvent
    public void onHealing(SpellHealEvent event) {
        if (event.getEntity() instanceof Player player) {
            HealingDoneEvent healingEvent = new HealingDoneEvent(event.getHealAmount(), player, event.getTargetEntity());
            NeoForge.EVENT_BUS.post(healingEvent);
        }
    }

}
