package net.dndats.hackersandslashers.handlers;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketServerBashExecute;
import net.dndats.hackersandslashers.impl.combat.mechanics.bash.BashManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.helper.Animator;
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

        if (currentBashCooldown < BashManager.getCooldown(player)) {
            currentBashCooldown++;
        }

        if (!BashManager.canBash(player)) return;

        if (Minecraft.getInstance().options.keyAttack.consumeClick()) {
            tryExecuteBash(player);
        }
    }

    public static boolean tryExecuteBash(LocalPlayer player) {
        if (!ServerConfig.ENABLE_BASH_SYSTEM.get()) return false;
        if (!BashManager.canBash(player)) return false;

        if (currentBashCooldown >= BashManager.getCooldown(player)) {
            float energyCost = 10;
            if (EnergyHelper.tryConsume(player, energyCost)) {
                currentBashCooldown = 0;
                Animator.playBashAnimation(player);
                BashManager.triggerBashing(5, player);
                PacketDistributor.sendToServer(new C2S_PacketServerBashExecute());
            }
        }
        return true;
    }

    public static double getCurrentBashCooldownPercent() {
        if (Minecraft.getInstance().player == null) return 0;
        int maxCooldown = BashManager.getCooldown(Minecraft.getInstance().player);
        return maxCooldown == 0 ? 0 : (double) currentBashCooldown / maxCooldown * 100;
    }

}
