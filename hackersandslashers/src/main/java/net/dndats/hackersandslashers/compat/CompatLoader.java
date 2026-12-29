package net.dndats.hackersandslashers.compat;

import net.dndats.hackersandslashers.compat.emf.EmfCompatHandler;
import net.dndats.hackersandslashers.compat.geckolib.GeckolibCompatHandler;
import net.dndats.hackersandslashers.compat.irons.IronsCompatHandler;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

public class CompatLoader {

    private static boolean emfEnabled;

    public static boolean isEmfEnabled() {
        return emfEnabled;
    }

    public static void registerClientCompat() {
        emfEnabled = hasVersion("entity_model_features", "3.3.17");
        if (emfEnabled) {
            EmfCompatHandler.register();
        }
    }

    public static boolean hasVersion(String modId, String minimum) {
        return ModList.get().getModContainerById(modId)
                .map(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion(minimum)) >= 0)
                .orElse(false);
    }

    public static void registerCompat() {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            IronsCompatHandler.register();
        }
        if (ModList.get().isLoaded("geckolib")) {
            GeckolibCompatHandler.register();
        }
    }

}
