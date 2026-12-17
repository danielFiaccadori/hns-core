package net.dndats.hnscript.api;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.HnsCoreActions;
import net.dndats.hnscript.scripting.execution.HnsSoundManager;

import java.util.ServiceLoader;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HnsBootstrapManager {

    private static final AtomicBoolean BOOTSTRAPPED = new AtomicBoolean(false);

    private HnsBootstrapManager() {
    }

    public static void ensureBootstrapped() {
        if (!BOOTSTRAPPED.compareAndSet(false, true)) {
            return;
        }
        HnsAnnotationManager.registerAnnotatedClass(HnsCoreActions.class, HnsSoundManager.class);
        try {
            ServiceLoader<HnsEngineBootstrap> loader = ServiceLoader.load(
                    HnsEngineBootstrap.class,
                    HnsBootstrapManager.class.getClassLoader()
            );
            for (HnsEngineBootstrap provider : loader) {
                try {
                    provider.bootstrap();
                } catch (Throwable t) {
                    HnScriptMod.LOGGER.error("HnScript bootstrap provider '{}' failed: {}",
                            provider.getClass().getName(), t.getMessage(), t);
                }
            }
        } catch (Throwable t) {
            HnScriptMod.LOGGER.error("Failed to load HnScript bootstrap providers: {}", t.getMessage(), t);
        }
    }
}
