package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEnergySync;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class EnergyHelper {

    public static float calculateRegenPerTick(Player player) {
        if (player == null || !player.isAlive()) return 0;

        float foodLevel = player.getFoodData().getFoodLevel();

        if (foodLevel <= 6) return 0;

        float saturation = Math.min(20, player.getFoodData().getSaturationLevel());

        float baseRegen = foodLevel * 0.005F;
        float saturationMultiplier = 1.0F + (saturation / 20.0f);

        return baseRegen * saturationMultiplier;
    }

    public static boolean tryConsume(Player player, float amount) {
        if (player.level().isClientSide()) {
            return handleClientSide(player, amount);
        } else {
            return handleServerSide((ServerPlayer) player, amount);
        }
    }

    public static void restoreAdditionalEnergy(Player player, float amount) {
        if (player.level().isClientSide()) return;

        if (player instanceof ServerPlayer serverPlayer) {
            float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
            float maxEnergy = (float) player.getAttributeValue(ModAttributes.MAX_ENERGY);

            float newEnergy = Math.min(maxEnergy, currentEnergy + amount);

            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);

            PacketDistributor.sendToPlayer(serverPlayer,
                    new C2S_PacketEnergySync(newEnergy));
        }
    }

    public static void consumeAdditionalEnergy(Player player, float amount) {
        if (player.level().isClientSide()) return;

        if (player instanceof ServerPlayer serverPlayer) {
            float currentEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);
            float maxEnergy = (float) player.getAttributeValue(ModAttributes.MAX_ENERGY);

            float newEnergy = Math.max(0, currentEnergy - amount);

            player.setData(ModDataAttachments.CURRENT_ENERGY, newEnergy);

            PacketDistributor.sendToPlayer(serverPlayer,
                    new C2S_PacketEnergySync(newEnergy));
        }
    }

    // Helpers

    private static boolean handleClientSide(Player player, float amount) {
        if (EnergyManager.getCurrentEnergy() >= amount) {
            EnergyManager.consumeEnergy(amount);
            return true;
        } else {
            player.playSound(SoundEvents.DISPENSER_FAIL, 0.5f, 2.0f);
            return false;
        }
    }

    private static boolean handleServerSide(ServerPlayer player, float amount) {
        float currentServerEnergy = player.getData(ModDataAttachments.CURRENT_ENERGY);

        if (currentServerEnergy >= amount) {
            player.setData(ModDataAttachments.CURRENT_ENERGY, currentServerEnergy - amount);
            return true;
        } else {
            PacketDistributor.sendToPlayer(player, new C2S_PacketEnergySync(currentServerEnergy));
            return false;
        }
    }

}
