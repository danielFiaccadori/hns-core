package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.api.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.utils.AnimationHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ParryKeybindHandler {

    /**
     * Handles the parry action keybind and its cooldown
     */

    private static int currentParryCooldown = 0;

    @SubscribeEvent
    public static void onEntityParry(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (Parry.canParry(player) && currentParryCooldown < Parry.getCooldown(player)) {
            currentParryCooldown++;
        }

        if (ModKeybinds.PARRY.consumeClick()) {
            if (Parry.canParry(player)) {
                if (currentParryCooldown >= Parry.getCooldown(player)) {
                    currentParryCooldown = 0;
                    AnimationHelper.playBlockAnimation(player);
                    Parry.triggerDefensive(10, player);
                } else {
                    player.displayClientMessage(Component.literal("Parry is on cooldown!"), true);
                }
            }
        }
    }

}
