package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Host-agnostic registry of procedural HnScript actions, supporting typed {@link ActionParams},
 * multi-audience scoping ({@code for self}/{@code for all}), and {@code CLIENT_SIDE} safety validation.
 */
public final class ScriptActionRegistry {

    /**
     * Schema metadata for a single named parameter accepted by a procedural script action.
     */
    public record ActionParamSpec(
            String name,
            String type,
            @Nullable String defaultValue,
            @Nullable String contextFallback,
            @Nullable Class<?> nestedSchemaClass
    ) {
        public ActionParamSpec(
                String name,
                String type,
                @Nullable String defaultValue,
                @Nullable String contextFallback
        ) {
            this(name, type, defaultValue, contextFallback, null);
        }
    }

    /**
     * Declarative metadata describing a registered procedural action for schema/IDE introspection.
     */
    public record ActionMetadata(
            String name,
            boolean supportsAudience,
            boolean visualSafe,
            List<ActionParamSpec> params
    ) {
    }

    @FunctionalInterface
    public interface ParamsActionCallback {
        void execute(HnsActionContext context, ActionParams params);
    }

    private static final Map<String, ParamsActionCallback> REGISTRY = new ConcurrentHashMap<>();
    private static final Set<String> MULTI_AUDIENCE_ACTIONS = ConcurrentHashMap.newKeySet();
    private static final Set<String> VISUAL_SAFE_ACTIONS = ConcurrentHashMap.newKeySet();
    private static final Map<String, List<ActionParamSpec>> ACTION_PARAMS = new ConcurrentHashMap<>();

    private ScriptActionRegistry() {
    }

    /**
     * Registers a script action with default audience and visual safety flags ({@code false}).
     */
    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false, List.of());
    }

    /**
     * Registers a script action callback along with its audience and visual safety metadata.
     *
     * @param actionName       Unique action identifier.
     * @param callback         Typed action executor callback.
     * @param supportsAudience Whether {@code for self}/{@code for all} clauses are supported.
     * @param visualSafe       Whether the action is permitted inside {@code CLIENT_SIDE} scripts.
     */
    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        register(actionName, callback, supportsAudience, visualSafe, List.of());
    }

    /**
     * Registers a script action callback along with audience, visual safety, and IDE schema parameter metadata.
     */
    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe,
            @Nullable List<ActionParamSpec> params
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
        if (params != null && !params.isEmpty()) {
            ACTION_PARAMS.put(actionName, List.copyOf(params));
        }
    }

    /**
     * Associates IDE/schema parameter descriptors with an action (useful for actions consuming {@link ActionParams}).
     */
    public static void registerActionParams(String actionName, List<ActionParamSpec> params) {
        if (actionName != null && !actionName.isBlank() && params != null) {
            ACTION_PARAMS.put(actionName, List.copyOf(params));
        }
    }

    /**
     * Returns read-only metadata for all registered HnScript actions.
     */
    public static Map<String, ActionMetadata> getAllActionMetadata() {
        HnsBootstrapManager.ensureBootstrapped();
        Map<String, ActionMetadata> snapshot = new LinkedHashMap<>();
        REGISTRY.keySet().stream().sorted().forEach(name -> snapshot.put(name, new ActionMetadata(
                name,
                MULTI_AUDIENCE_ACTIONS.contains(name),
                VISUAL_SAFE_ACTIONS.contains(name),
                ACTION_PARAMS.getOrDefault(name, List.of())
        )));
        return Collections.unmodifiableMap(snapshot);
    }

    /**
     * Marks an already registered action as visually safe for {@code CLIENT_SIDE} scripts.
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
     * Returns whether the given action is allowed inside {@code CLIENT_SIDE} VFX scripts.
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
