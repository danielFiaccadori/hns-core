package net.dndats.api.scripting;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Typed NeoForge bus event fired during common setup allowing external mods (or {@code compileOnly} addons)
 * to register native {@code library} functions and custom script actions directly into HnScript.
 */
public class HnsScriptingRegisterEvent extends Event {

    /**
     * Registers a native Java callback inside an HnScript {@code library} (creating or extending it cleanly).
     *
     * @param libraryAlias Library identifier or alias used in scripts (e.g. {@code "mod_x"} or {@code "tools"}).
     * @param functionName Exported function name (e.g. {@code "castSpell"}).
     * @param callback     Java callback receiving evaluated context and arguments and returning an optional value.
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
     *
     * @param libraryAlias         Library identifier or alias used in scripts.
     * @param namespace            Default namespace when {@code libraryAlias} omits one.
     * @param functionName         Exported function name.
     * @param positionalParamNames Optional parameter names mapped from positional arguments.
     * @param callback             Java callback receiving evaluated context and arguments.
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
     *
     * @param actionName Unique namespaced action identifier (e.g. {@code "mod_x:cast_nova"}).
     * @param callback   Typed action callback.
     */
    public void registerAction(String actionName, ActionExecutor.ParamsActionCallback callback) {
        ActionExecutor.register(actionName, callback);
    }

    /**
     * Registers a custom procedural HnScript action callback with explicit audience and visual-only safety flags.
     *
     * @param actionName       Unique namespaced action identifier.
     * @param callback         Typed action callback.
     * @param supportsAudience Whether {@code for self} / {@code for all} modifiers are permitted.
     * @param visualSafe       Whether the action is allowed inside {@code VISUAL_ONLY} VFX scripts.
     */
    public void registerAction(
            String actionName,
            ActionExecutor.ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        ActionExecutor.register(actionName, callback, supportsAudience, visualSafe);
    }

    /**
     * Registers a polymorphic combat resource provider into the unified resource registry.
     *
     * @param provider Custom {@link ICombatResourceProvider} implementation.
     */
    public void registerResource(ICombatResourceProvider provider) {
        CombatResourceRegistry.registerNativeProvider(provider);
    }
}
