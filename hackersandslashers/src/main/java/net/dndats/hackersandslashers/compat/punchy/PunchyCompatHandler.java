package net.dndats.hackersandslashers.compat.punchy;

import net.dndats.hackersandslashers.compat.CompatLoader;
import punchy.api.PunchyApi;

public class PunchyCompatHandler {

    private static final boolean INSTALLED = CompatLoader.hasVersion("punchy", "3.2c");

    // Punchy already yields to PAL once the hand transition finishes. Forcing it to
    // leave sooner exposes the vanilla item renderer for the first frames of a swing.
    public static boolean isActive() {
        return INSTALLED && PunchyApi.isActive();
    }
}
