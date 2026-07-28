package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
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
            Player player = event.getEntity();
            if (player.level().isClientSide()) return;

            boolean isCharging = player.getPersistentData().getBoolean("hns_is_charging");

            if (isCharging) {
                float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
                float newEnergy = Math.max(0, currentEnergy - 0.25f);
                player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);

                player.getPersistentData().putLong("hns_last_energy_usage", player.level().getGameTime());
            } else {
                float regen = EnergyHelper.calculateRegenPerTick(player);

                if (regen > 0) {
                    EnergyHelper.restoreAdditionalEnergy(player, regen, false);
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}