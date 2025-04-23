package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.bash.Bash;
import net.dndats.hackersandslashers.client.effects.VisualEffects;
import net.dndats.hackersandslashers.common.network.NetworkHandler;
import net.dndats.hackersandslashers.common.network.packets.PacketServerBashExecute;
import net.dndats.hackersandslashers.utils.helper.AnimationHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class BashKeybindHandler {

    /**
     * Handles the bash action keybind and its cooldown
     */

    private static int currentBashCooldown = 0;

    @SubscribeEvent
    public static void onEntityBash(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (currentBashCooldown < Bash.getCooldown(player)) {
            currentBashCooldown++;
        }

        if (!Bash.canBash(player)) return;

        if (Minecraft.getInstance().options.keyAttack.consumeClick() && HackersAndSlashers.serverConfig.enable_bash_system) {
            if (Bash.canBash(player)) {
                if (currentBashCooldown >= Bash.getCooldown(player)) {
                    currentBashCooldown = 0;
                    AnimationHelper.playBashAnimation(player);
                    VisualEffects.spawnBashParticles(player.level(), player.getX(), player.getY(), player.getZ());
                    Bash.triggerBashing(5, player);
                    PacketDistributor.sendToServer(new PacketServerBashExecute());
                }
            }
        }
    }

    public static double getCurrentBashCooldownPercent() {
        if (Minecraft.getInstance().player == null) return 0;
        int maxCooldown = Bash.getCooldown(Minecraft.getInstance().player);
        return maxCooldown == 0 ? 0 : (double) currentBashCooldown / maxCooldown * 100;
    }

}
