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

public final class ScriptActionRegistry {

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

    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false, List.of());
    }

    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        register(actionName, callback, supportsAudience, visualSafe, List.of());
    }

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

    public static void registerActionParams(String actionName, List<ActionParamSpec> params) {
        if (actionName != null && !actionName.isBlank() && params != null) {
            ACTION_PARAMS.put(actionName, List.copyOf(params));
        }
    }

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

    public static void markVisualSafe(String actionName) {
        if (actionName != null && !actionName.isBlank()) {
            VISUAL_SAFE_ACTIONS.add(actionName);
        }
    }

    public static boolean isRegistered(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && REGISTRY.containsKey(actionName);
    }

    public static boolean supportsAudience(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && MULTI_AUDIENCE_ACTIONS.contains(actionName);
    }

    public static boolean isVisualSafeAction(@Nullable String actionName) {
        HnsBootstrapManager.ensureBootstrapped();
        return actionName != null && VISUAL_SAFE_ACTIONS.contains(actionName);
    }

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
