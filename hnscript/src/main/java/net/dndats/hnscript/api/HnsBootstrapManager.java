package net.dndats.hnscript.api;

import net.dndats.hnscript.HnScriptMod;

import java.util.ServiceLoader;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates one-time discovery and execution of {@link HnsEngineBootstrap} implementations
 * via {@link ServiceLoader}, ensuring both full modpacks and unit tests initialize host domains automatically.
 */
public final class HnsBootstrapManager {

    private static final AtomicBoolean BOOTSTRAPPED = new AtomicBoolean(false);

    private HnsBootstrapManager() {
    }

    /**
     * Ensures all {@link HnsEngineBootstrap} providers on the classpath have executed once.
     */
    public static void ensureBootstrapped() {
        if (!BOOTSTRAPPED.compareAndSet(false, true)) {
            return;
        }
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
