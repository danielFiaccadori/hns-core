package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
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
            if (event.getEntity().level().isClientSide) return;

            Player player = event.getEntity();

            float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
            float maxEnergy = (float) player.getAttributeValue(ModAttributes.MAX_ENERGY);

            float regen = EnergyHelper.calculateRegenPerTick(player);

            if (currentEnergy < maxEnergy) {
                float newEnergy = Math.min(maxEnergy, currentEnergy + regen);
                player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
