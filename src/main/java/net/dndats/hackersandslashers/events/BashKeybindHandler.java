package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.bash.Bash;
import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class BashKeybindHandler {

    /**
     * Handles the bash action keybind and its cooldown
     */

    private static int currentCooldown = Bash.getCooldown();

    @SubscribeEvent
    public static void handleBashBehavior(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;;
        if (player == null) return;
        if (!Bash.canBash(player)) return;

        if (Bash.canBash(player) && currentCooldown < Bash.getCooldown()) {
            currentCooldown++;
        }

        if (Minecraft.getInstance().options.keyAttack.consumeClick()) {
            if (Bash.canBash(player)) {
                if (currentCooldown >= Parry.getCooldown()) {
                    currentCooldown = 0;
                    Bash.triggerBashing(5, player);
                } else {
                    player.displayClientMessage(Component.literal("Bash is on cooldown!"), true);
                }
            }
        }
    }

}
