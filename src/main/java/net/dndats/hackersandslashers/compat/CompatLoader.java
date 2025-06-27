package net.dndats.hackersandslashers.compat;

import net.dndats.hackersandslashers.compat.geckolib.GeckolibCompatHandler;
import net.dndats.hackersandslashers.compat.irons.IronsCompatHandler;
import net.neoforged.fml.ModList;

public class CompatLoader {

    public static void registerCompat() {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            IronsCompatHandler.register();
        }
        if (ModList.get().isLoaded("geckolib")) {
            GeckolibCompatHandler.register();
        }
    }

}
