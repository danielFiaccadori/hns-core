package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.dndats.hnscript.utils.helper.HnsTimeHelper;

public final class HnsCoreLibraries {

    public static final double DEFAULT_DIRECTIONAL_CONE_DEGREES = HnsEntityHelper.DEFAULT_DIRECTIONAL_CONE_DEGREES;

    private HnsCoreLibraries() {
    }

    public static void registerCoreLibraries(ScriptLibraryLoader loader) {
        if (loader == null) {
            return;
        }
        HnsAnnotationManager.registerLibraryClass(loader, HnsEntityHelper.class);
        HnsAnnotationManager.registerLibraryClass(loader, HnsTimeHelper.class);
    }
}
