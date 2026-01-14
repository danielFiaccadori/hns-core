package net.dndats.hackersandslashers.handlers.keybinds;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.dodge.DodgeManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DodgeKeybindHandler {

    /**
     * Handles the parry action keybind and its cooldown
     */

    private static int currentDodgeCooldown = 0;

    public static void setCurrentDodgeCooldown(int currentCooldown) {
        currentDodgeCooldown = currentCooldown;
    }

    public static int getCurrentDodgeCooldown() {
        return currentDodgeCooldown;
    }

    @SubscribeEvent
    public static void onEntityDodge(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (currentDodgeCooldown < 20) {
            currentDodgeCooldown++;
        }

        if (ModKeybinds.DODGE.consumeClick()) {
            boolean hasInput = Math.abs(player.input.forwardImpulse) > 0.01f
                    || Math.abs(player.input.leftImpulse) > 0.01f;

            if (!hasInput) {
                return;
            }

            if (currentDodgeCooldown >= 20 && DodgeManager.canDodge(player)) {
                float energyCost = player.isCrouching() ? 10 : 5;

                if (EnergyHelper.tryConsume(player, energyCost)) {
                    currentDodgeCooldown = 0;

                    DodgeManager.triggerDodge(player);
                }
            }
        }
    }

}
