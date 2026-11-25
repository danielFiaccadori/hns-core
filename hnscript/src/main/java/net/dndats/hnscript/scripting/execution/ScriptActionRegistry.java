package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Host-agnostic registry of procedural HnScript actions, supporting typed {@link ActionParams},
 * multi-audience scoping ({@code for self}/{@code for all}), and {@code VISUAL_ONLY} safety validation.
 */
public final class ScriptActionRegistry {

    @FunctionalInterface
    public interface ParamsActionCallback {
        void execute(HnsActionContext context, ActionParams params);
    }

    private static final Map<String, ParamsActionCallback> REGISTRY = new ConcurrentHashMap<>();
    private static final Set<String> MULTI_AUDIENCE_ACTIONS = ConcurrentHashMap.newKeySet();
    private static final Set<String> VISUAL_SAFE_ACTIONS = ConcurrentHashMap.newKeySet();

    private ScriptActionRegistry() {
    }

    /**
     * Registers a script action with default audience and visual safety flags ({@code false}).
     */
    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false);
    }

    /**
     * Registers a script action callback along with its audience and visual safety metadata.
     *
     * @param actionName       Unique action identifier.
     * @param callback         Typed action executor callback.
     * @param supportsAudience Whether {@code for self}/{@code for all} clauses are supported.
     * @param visualSafe       Whether the action is permitted inside {@code VISUAL_ONLY} scripts.
     */
    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        if (actionName == null || actionName.isBlank() || callback == null) {
            return;
        }
        REGISTRY.put(actionName, callback);
        if (supportsAudience) {
            MULTI_AUDIENCE_ACTIONS.add(actionName);
        } else {
            MULTI_AUDIENCE_ACTIONS.remove(actionName);
        }
        if (visualSafe) {
            VISUAL_SAFE_ACTIONS.add(actionName);
        } else {
            VISUAL_SAFE_ACTIONS.remove(actionName);
        }
    }

    /**
     * Marks an already registered action as visually safe for {@code VISUAL_ONLY} scripts.
     */
    public static void markVisualSafe(String actionName) {
        if (actionName != null && !actionName.isBlank()) {
            VISUAL_SAFE_ACTIONS.add(actionName);
        }
    }

    /**
     * Returns whether an action identifier is registered in any host or addon mod.
     */
    public static boolean isRegistered(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && REGISTRY.containsKey(actionName);
    }

    /**
     * Returns whether the given action permits {@code for self}/{@code for all} audience clauses.
     */
    public static boolean supportsAudience(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && MULTI_AUDIENCE_ACTIONS.contains(actionName);
    }

    /**
     * Returns whether the given action is allowed inside {@code VISUAL_ONLY} VFX scripts.
     */
    public static boolean isVisualSafeAction(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && VISUAL_SAFE_ACTIONS.contains(actionName);
    }

    /**
     * Executes a registered script action against the supplied host context and evaluated parameters.
     */
    public static void executeAction(@Nullable HnsActionContext context, @Nullable String actionName, @Nullable ActionParams params) {
        HnsBootstrapManager.ensureBootstrapped();
        if (actionName == null || context == null) {
            return;
        }
        ParamsActionCallback callback = REGISTRY.get(actionName);
        if (callback != null) {
            callback.execute(context, params != null ? params : ActionParams.EMPTY);
        }
    }
}
