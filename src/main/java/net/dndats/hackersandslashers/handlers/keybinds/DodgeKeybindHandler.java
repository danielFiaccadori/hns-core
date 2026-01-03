package net.dndats.hackersandslashers.handlers.keybinds;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.dodge.DodgeManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.parry.ParryManager;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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
            if (currentDodgeCooldown >= 20) {
                currentDodgeCooldown = 0;

                Animator.playDodgeAnimation(player);
                DodgeManager.triggerDodge(player);
            }
        }
    }

}
