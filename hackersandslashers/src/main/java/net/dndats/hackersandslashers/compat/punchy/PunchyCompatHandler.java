package net.dndats.hackersandslashers.compat.punchy;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.minecraft.client.player.LocalPlayer;
import punchy.api.PunchyApi;

public class PunchyCompatHandler {

    private static boolean registered;

    public static void register() {
        PunchyApi.leaveHandsToMinecraft(HackersAndSlashers.MODID, (player, mainHand) ->
                player instanceof LocalPlayer local && PlayerAnimator.isRenderingFirstPersonAnimation(local));
        registered = true;
    }

    public static boolean isActive() {
        return registered && PunchyApi.isActive();
    }
}
