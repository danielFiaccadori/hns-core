package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.dndats.hnscript.utils.helper.HnsTimeHelper;

/**
 * Registers built-in immutable core HnScript standard libraries ({@code entity} and {@code time})
 * directly from annotated helpers in the standalone HnScript runtime.
 */
public final class HnsCoreLibraries {

    public static final double DEFAULT_DIRECTIONAL_CONE_DEGREES = HnsEntityHelper.DEFAULT_DIRECTIONAL_CONE_DEGREES;

    private HnsCoreLibraries() {
    }

    /**
     * Registers all built-in generic core libraries onto {@code loader}.
     */
    public static void registerCoreLibraries(ScriptLibraryLoader loader) {
        if (loader == null) {
            return;
        }
        HnsAnnotationManager.registerLibraryClass(loader, HnsEntityHelper.class);
        HnsAnnotationManager.registerLibraryClass(loader, HnsTimeHelper.class);
    }
}
