package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.bash.Bash;
import net.dndats.hackersandslashers.client.effects.VisualEffects;
import net.dndats.hackersandslashers.utils.AnimationHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class BashKeybindHandler {

    /**
     * Handles the bash action keybind and its cooldown
     */

    private static int currentBashCooldown = 0;

    @SubscribeEvent
    public static void handleBashBehavior(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (!Bash.canBash(player)) return;

        if (Bash.canBash(player) && currentBashCooldown < Bash.getCooldown(player)) {
            currentBashCooldown++;
        }

        if (Minecraft.getInstance().options.keyAttack.consumeClick()) {
            if (Bash.canBash(player)) {
                if (currentBashCooldown >= Bash.getCooldown(player)) {
                    currentBashCooldown = 0;
                    AnimationHelper.playBashAnimation(player);
                    VisualEffects.spawnBashParticles(player.level(), player.getX(), player.getY(), player.getZ());
                    Bash.triggerBashing(5, player);
                } else {
                    player.displayClientMessage(Component.literal("Bash is on cooldown!"), true);
                }
            }
        }
    }

}
