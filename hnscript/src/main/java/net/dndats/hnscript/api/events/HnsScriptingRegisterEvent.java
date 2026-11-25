package net.dndats.hnscript.api.events;

import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Typed NeoForge bus event fired during common setup allowing external mods
 * to register native {@code library} functions, custom script actions, and resource providers into HnScript.
 */
public class HnsScriptingRegisterEvent extends Event {

    private static final List<Consumer<ICombatResourceProvider>> RESOURCE_HANDLERS = new CopyOnWriteArrayList<>();

    /**
     * Registers a host-mod callback handling programmatic {@link #registerResource(ICombatResourceProvider)} calls.
     */
    public static void registerResourceHandler(Consumer<ICombatResourceProvider> handler) {
        if (handler != null) {
            RESOURCE_HANDLERS.add(handler);
        }
    }

    /**
     * Registers a native Java callback inside an HnScript {@code library}.
     */
    public void registerLibraryFunction(
            String libraryAlias,
            String functionName,
            Function<Map<String, Object>, Object> callback
    ) {
        ScriptLibraryLoader.INSTANCE.registerNativeFunction(libraryAlias, null, functionName, List.of(), callback);
    }

    /**
     * Registers a native Java callback inside an HnScript {@code library} with explicit namespace
     * and positional argument name mappings.
     */
    public void registerLibraryFunction(
            String libraryAlias,
            @Nullable String namespace,
            String functionName,
            @Nullable List<String> positionalParamNames,
            Function<Map<String, Object>, Object> callback
    ) {
        ScriptLibraryLoader.INSTANCE.registerNativeFunction(
                libraryAlias, namespace, functionName, positionalParamNames, callback
        );
    }

    /**
     * Registers a custom procedural HnScript action callback.
     */
    public void registerAction(String actionName, ScriptActionRegistry.ParamsActionCallback callback) {
        ScriptActionRegistry.register(actionName, callback);
    }

    /**
     * Registers a custom procedural HnScript action callback with explicit audience and visual-only safety flags.
     */
    public void registerAction(
            String actionName,
            ScriptActionRegistry.ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        ScriptActionRegistry.register(actionName, callback, supportsAudience, visualSafe);
    }

    /**
     * Registers a polymorphic resource provider into the active host resource registry.
     */
    public void registerResource(ICombatResourceProvider provider) {
        HnsBootstrapManager.ensureBootstrapped();
        for (Consumer<ICombatResourceProvider> handler : RESOURCE_HANDLERS) {
            handler.accept(provider);
        }
    }
}
