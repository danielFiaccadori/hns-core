package net.dndats.hackersandslashers.compat.punchy;

import net.dndats.hackersandslashers.compat.CompatLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import punchy.api.PunchyApi;
import punchy.config.PunchyConfig;

public class PunchyCompatHandler {

    private static final boolean INSTALLED = CompatLoader.hasVersion("punchy", "3.2c");

    // Punchy already yields to PAL once the hand transition finishes. Forcing it to
    // leave sooner exposes the vanilla item renderer for the first frames of a swing.
    public static boolean isActive() {
        return INSTALLED && PunchyApi.isActive();
    }

    // PAL draws the visible arms during an attack. Keep their sleeves consistent with Punchy's idle.
    public static boolean shouldShowArmArmor(Player player) {
        return player == Minecraft.getInstance().player && isActive() && PunchyConfig.renderArmorArmsFP();
    }
}
