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

public class HnsScriptingRegisterEvent extends Event {

    private static final List<Consumer<ICombatResourceProvider>> RESOURCE_HANDLERS = new CopyOnWriteArrayList<>();

    public static void registerResourceHandler(Consumer<ICombatResourceProvider> handler) {
        if (handler != null) {
            RESOURCE_HANDLERS.add(handler);
        }
    }

    public void registerLibraryFunction(
            String libraryAlias,
            String functionName,
            Function<Map<String, Object>, Object> callback
    ) {
        ScriptLibraryLoader.INSTANCE.registerNativeFunction(libraryAlias, null, functionName, List.of(), callback);
    }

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

    public void registerAction(String actionName, ScriptActionRegistry.ParamsActionCallback callback) {
        ScriptActionRegistry.register(actionName, callback);
    }

    public void registerAction(
            String actionName,
            ScriptActionRegistry.ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        ScriptActionRegistry.register(actionName, callback, supportsAudience, visualSafe);
    }

    public void registerResource(ICombatResourceProvider provider) {
        HnsBootstrapManager.ensureBootstrapped();
        for (Consumer<ICombatResourceProvider> handler : RESOURCE_HANDLERS) {
            handler.accept(provider);
        }
    }
}
