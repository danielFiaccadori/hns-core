package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@OnlyIn(Dist.CLIENT)
public class EnergyManager {

    private static float currentEnergy = 20.0f;

    public static float getCurrentEnergy() {
        return currentEnergy;
    }

    public static void consumeEnergy(float amount) {
        currentEnergy = Math.max(0, currentEnergy - amount);
    }

    public static void restoreEnergy(ClientTickEvent.Pre event) {
        Player player = Minecraft.getInstance().player;

        if (player != null && player.isAlive()) {
            float maxEnergy = (float) player.getAttributeValue(ModAttributes.MAX_ENERGY);

            float baseRegen = player.getFoodData().getFoodLevel() * 0.005F;

            float saturation = Math.min(20, player.getFoodData().getSaturationLevel());
            float saturationMultiplier = 1.0F + (saturation / 20.0f);

            float energyRegenTick = baseRegen * saturationMultiplier;

            if (currentEnergy < maxEnergy) {
                currentEnergy = Math.min(maxEnergy, currentEnergy + energyRegenTick);
            }
        }
    }
}