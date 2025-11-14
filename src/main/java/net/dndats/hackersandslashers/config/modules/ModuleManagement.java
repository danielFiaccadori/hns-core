package net.dndats.hackersandslashers.config.modules;

import net.neoforged.fml.ModList;

public class ModuleManagement {

    public static boolean hasModule(HnsModule module) {
        return ModList.get().isLoaded(module.name());
    }

}
