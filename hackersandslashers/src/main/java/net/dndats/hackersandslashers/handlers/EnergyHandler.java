package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceTickManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class EnergyHandler {

    @SubscribeEvent
    public static void handleEnergyRestoration(ClientTickEvent.Pre event) {
        try {
            EnergyManager.restoreEnergy(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        try {
            Player player = event.getEntity();
            if (player.level().isClientSide()) {
                return;
            }
            ResourceTickManager.tickResources(player);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }
}
