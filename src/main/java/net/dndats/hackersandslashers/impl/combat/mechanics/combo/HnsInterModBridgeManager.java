package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.scripting.ast.ActionParams;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptExpression;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.InterModComms;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Pure bridge logic manager connecting external mods to HnScript libraries, actions,
 * abilities, and combat resources using standard JDK types so external mods require zero
 * compile-time or runtime dependency on Hackers 'n Slashers.
 */
public final class HnsInterModBridgeManager {

    public static final String METHOD_REGISTER_LIBRARY = "register_library";
    public static final String METHOD_REGISTER_ACTION = "register_action";
    public static final String METHOD_REGISTER_RESOURCE = "register_resource";
    public static final String METHOD_BIND_BRIDGE = "bind_bridge";

    private HnsInterModBridgeManager() {
    }

    /**
     * Processes queued NeoForge {@link InterModComms.IMCMessage} registrations received during startup.
     *
     * @param messages Stream of incoming IMC messages addressed to this mod.
     */
    public static void processMessages(Stream<InterModComms.IMCMessage> messages) {
        if (messages == null) {
            return;
        }
        messages.forEach(msg -> handleMessage(msg.senderModId(), msg.method(), msg.messageSupplier().get()));
    }

    /**
     * Handles a single bridge registration or handshake payload cleanly with diagnostic safety.
     *
     * @param senderModId Originating mod ID for fallback namespacing and diagnostics.
     * @param method      Bridge operation name ({@code register_library}, {@code register_action}, {@code bind_bridge}).
     * @param payload     Unwrapped IMC payload object.
     */
    public static void handleMessage(String senderModId, String method, @Nullable Object payload) {
        if (method == null || payload == null) {
            return;
        }
        String sender = (senderModId != null && !senderModId.isBlank()) ? senderModId.trim() : "external_mod";
        try {
            switch (method.trim().toLowerCase(Locale.ROOT)) {
                case METHOD_REGISTER_LIBRARY -> handleRegisterLibrary(sender, payload);
                case METHOD_REGISTER_ACTION -> handleRegisterAction(sender, payload);
                case METHOD_REGISTER_RESOURCE -> handleRegisterResource(sender, payload);
                case METHOD_BIND_BRIDGE -> handleBindBridge(sender, payload);
                default -> {
                    // Unrecognized IMC methods are ignored safely to avoid disrupting external traffic.
                }
            }
        } catch (Exception e) {
            FancyLogger.recordDatapackError(
                    "IMC_BRIDGE_ERROR",
                    sender + ":" + method,
                    "Failed processing IMC bridge payload: " + e.getMessage(),
                    "Verify payload map structure matches HnScript bridge specification."
            );
        }
    }

    /**
     * Builds the read-only map of JDK functional handles delivered to external mods via {@code bind_bridge}.
     *
     * @return Unmodifiable map exposing {@code callLibrary}, {@code dispatchAction}, introspection predicates,
     * and resource helpers.
     */
    public static Map<String, Object> createReverseBridgeMap() {
        Map<String, Object> bridge = new LinkedHashMap<>();
        bridge.put("callLibrary", (Function<Map<String, Object>, Object>) HnsInterModBridgeManager::invokeBridgeLibraryCall);
        bridge.put("dispatchAction", (Consumer<Map<String, Object>>) HnsInterModBridgeManager::invokeBridgeAction);
        bridge.put("hasLibrary", (Predicate<String>) id -> id != null && ScriptLibraryLoader.INSTANCE.getLibrary(id) != null);
        bridge.put("hasFunction", (Predicate<String>) HnsInterModBridgeManager::hasLibraryFunction);
        bridge.put("hasAbility", (Predicate<String>) id -> id != null && AbilityLoader.INSTANCE.getAbility(id) != null);
        bridge.put("hasResource", (Predicate<String>) HnsInterModBridgeManager::hasKnownResource);
        bridge.put("tryConsumeResource", (Function<Map<String, Object>, Boolean>) HnsInterModBridgeManager::bridgeTryConsumeResource);
        bridge.put("restoreResource", (Function<Map<String, Object>, Double>) HnsInterModBridgeManager::bridgeRestoreResource);
        bridge.put("getResource", (Function<Map<String, Object>, Double>) HnsInterModBridgeManager::bridgeGetResource);
        bridge.put("getMaxResource", (Function<Map<String, Object>, Double>) HnsInterModBridgeManager::bridgeGetMaxResource);
        return Collections.unmodifiableMap(bridge);
    }

    @SuppressWarnings("unchecked")
    private static void handleRegisterLibrary(String senderModId, Object payload) {
        if (!(payload instanceof Map<?, ?> rawMap)) {
            FancyLogger.recordDatapackError(
                    "IMC_BRIDGE_ERROR",
                    senderModId + ":" + METHOD_REGISTER_LIBRARY,
                    "Expected Map payload for register_library",
                    "Send Map.of(\"id\", \"...\", \"functions\", Map.of(...))."
            );
            return;
        }
        String libraryId = rawMap.get("id") != null ? String.valueOf(rawMap.get("id")).trim() : senderModId;
        String namespace = rawMap.get("namespace") != null ? String.valueOf(rawMap.get("namespace")).trim() : senderModId;
        Object rawFunctions = rawMap.get("functions");
        if (!(rawFunctions instanceof Map<?, ?> fnMap)) {
            return;
        }

        for (Map.Entry<?, ?> entry : fnMap.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String fnName = String.valueOf(entry.getKey()).trim();
            Object fnSpec = entry.getValue();
            List<String> paramNames = List.of();
            Object rawCallback = fnSpec;

            if (fnSpec instanceof Map<?, ?> descriptor) {
                rawCallback = descriptor.get("callback");
                if (descriptor.get("params") instanceof List<?> list) {
                    List<String> resolvedNames = new ArrayList<>(list.size());
                    for (Object item : list) {
                        if (item != null) {
                            resolvedNames.add(String.valueOf(item));
                        }
                    }
                    paramNames = resolvedNames;
                }
            }

            Function<Map<String, Object>, Object> adapted = adaptLibraryCallback(senderModId, libraryId + "." + fnName, rawCallback);
            if (adapted != null) {
                ScriptLibraryLoader.INSTANCE.registerNativeFunction(libraryId, namespace, fnName, paramNames, adapted);
            }
        }
    }

    private static void handleRegisterAction(String senderModId, Object payload) {
        if (!(payload instanceof Map<?, ?> rawMap)) {
            return;
        }
        Object rawId = rawMap.get("id");
        if (rawId == null) {
            return;
        }
        String rawActionId = String.valueOf(rawId).trim();
        String fullActionId = rawActionId.contains(":") ? rawActionId : senderModId + ":" + rawActionId;
        ActionExecutor.ParamsActionCallback callback = adaptActionCallback(senderModId, fullActionId, rawMap.get("callback"));
        if (callback == null) {
            return;
        }
        boolean supportsAudience = rawMap.get("supportsAudience") instanceof Boolean b && b;
        boolean visualSafe = rawMap.get("visualSafe") instanceof Boolean b && b;
        ActionExecutor.register(fullActionId, callback, supportsAudience, visualSafe);
    }

    @SuppressWarnings("unchecked")
    private static void handleBindBridge(String senderModId, Object payload) {
        if (payload instanceof Consumer<?> consumer) {
            ((Consumer<Map<String, Object>>) consumer).accept(createReverseBridgeMap());
        } else {
            FancyLogger.recordDatapackError(
                    "IMC_BRIDGE_ERROR",
                    senderModId + ":" + METHOD_BIND_BRIDGE,
                    "Expected Consumer<Map<String, Object>> for bind_bridge",
                    "Pass a Consumer receiving the bridge method map."
            );
        }
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static Function<Map<String, Object>, Object> adaptLibraryCallback(
            String senderModId,
            String qualifiedName,
            @Nullable Object rawCallback
    ) {
        if (rawCallback == null) {
            return null;
        }
        if (rawCallback instanceof Function<?, ?> fn) {
            Function<Map<String, Object>, Object> typed = (Function<Map<String, Object>, Object>) fn;
            return call -> {
                try {
                    return typed.apply(call);
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                    return null;
                }
            };
        }
        if (rawCallback instanceof BiFunction<?, ?, ?> biFn) {
            BiFunction<LivingEntity, Map<String, Object>, Object> typed =
                    (BiFunction<LivingEntity, Map<String, Object>, Object>) biFn;
            return call -> {
                try {
                    LivingEntity subject = resolveLivingSubject(call);
                    return typed.apply(subject, call);
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                    return null;
                }
            };
        }
        if (rawCallback instanceof BiConsumer<?, ?> biCons) {
            BiConsumer<LivingEntity, Map<String, Object>> typed =
                    (BiConsumer<LivingEntity, Map<String, Object>>) biCons;
            return call -> {
                try {
                    typed.accept(resolveLivingSubject(call), call);
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                }
                return null;
            };
        }
        if (rawCallback instanceof Consumer<?> cons) {
            Consumer<Map<String, Object>> typed = (Consumer<Map<String, Object>>) cons;
            return call -> {
                try {
                    typed.accept(call);
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                }
                return null;
            };
        }
        if (rawCallback instanceof Supplier<?> supplier) {
            return call -> {
                try {
                    return supplier.get();
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                    return null;
                }
            };
        }
        if (rawCallback instanceof Runnable runnable) {
            return call -> {
                try {
                    runnable.run();
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, qualifiedName, e);
                }
                return null;
            };
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static ActionExecutor.ParamsActionCallback adaptActionCallback(
            String senderModId,
            String actionId,
            @Nullable Object rawCallback
    ) {
        if (rawCallback instanceof Consumer<?> cons) {
            Consumer<Map<String, Object>> typed = (Consumer<Map<String, Object>>) cons;
            return (context, params) -> {
                Map<String, Object> call = new LinkedHashMap<>(params.asMap());
                call.putIfAbsent("actor", context.player());
                call.putIfAbsent("target", context.target());
                call.putIfAbsent("subject", context.activeEntity());
                call.putIfAbsent("event", context.parameters());
                try {
                    typed.accept(Collections.unmodifiableMap(call));
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, actionId, e);
                }
            };
        }
        if (rawCallback instanceof BiConsumer<?, ?> biCons) {
            BiConsumer<Entity, Map<String, Object>> typed = (BiConsumer<Entity, Map<String, Object>>) biCons;
            return (context, params) -> {
                try {
                    typed.accept(context.activeEntity(), params.asMap());
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, actionId, e);
                }
            };
        }
        if (rawCallback instanceof Runnable runnable) {
            return (context, params) -> {
                try {
                    runnable.run();
                } catch (Exception e) {
                    recordBridgeInvocationError(senderModId, actionId, e);
                }
            };
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static Object invokeBridgeLibraryCall(@Nullable Map<String, Object> request) {
        if (request == null) {
            return null;
        }
        String qualifiedCall = request.get("call") != null ? String.valueOf(request.get("call")).trim() : null;
        String libraryId;
        String fnName;
        if (qualifiedCall != null && qualifiedCall.contains(".")) {
            int dot = qualifiedCall.lastIndexOf('.');
            libraryId = qualifiedCall.substring(0, dot).trim();
            fnName = qualifiedCall.substring(dot + 1).trim();
        } else {
            libraryId = request.get("library") != null ? String.valueOf(request.get("library")).trim() : "";
            fnName = request.get("function") != null ? String.valueOf(request.get("function")).trim() : "";
        }
        if (libraryId.isEmpty() || fnName.isEmpty()) {
            return null;
        }

        ScriptExecutionContext context = buildBridgeScriptContext(request);
        Map<String, ScriptExpression> namedExprs = new LinkedHashMap<>();
        List<ScriptExpression> positionalExprs = new ArrayList<>();

        Object rawArgs = request.get("args");
        if (rawArgs instanceof Map<?, ?> argMap) {
            for (Map.Entry<?, ?> entry : argMap.entrySet()) {
                if (entry.getKey() != null) {
                    namedExprs.put(String.valueOf(entry.getKey()), new ScriptExpression.LiteralExpression(entry.getValue()));
                }
            }
        } else if (rawArgs instanceof List<?> argList) {
            for (Object item : argList) {
                positionalExprs.add(new ScriptExpression.LiteralExpression(item));
            }
        }

        boolean optional = request.get("optional") instanceof Boolean b && b;
        return ScriptStatement.invokeLibraryCallable(context, libraryId, fnName, namedExprs, positionalExprs, optional);
    }

    @SuppressWarnings("unchecked")
    private static void invokeBridgeAction(@Nullable Map<String, Object> request) {
        if (request == null) {
            return;
        }
        String actionName = request.get("action") != null ? String.valueOf(request.get("action")).trim() : "";
        if (actionName.isEmpty()) {
            return;
        }
        Entity actorEntity = request.get("actor") instanceof Entity e ? e : null;
        Player player = actorEntity instanceof Player p ? p : null;
        Entity target = request.get("target") instanceof Entity e ? e : null;
        Map<String, Object> eventMap = request.get("event") instanceof Map<?, ?> m
                ? (Map<String, Object>) m
                : Collections.emptyMap();

        CombatContext combatContext = new CombatContext(
                player,
                target,
                actorEntity,
                player != null ? player.getMainHandItem() : null,
                null,
                eventMap
        );
        Map<String, Object> paramMap = request.get("params") instanceof Map<?, ?> m
                ? (Map<String, Object>) m
                : Collections.emptyMap();
        ActionExecutor.executeAction(combatContext, actionName, ActionParams.of(paramMap));
    }

    @SuppressWarnings("unchecked")
    private static ScriptExecutionContext buildBridgeScriptContext(Map<String, Object> request) {
        Entity actorEntity = request.get("actor") instanceof Entity e ? e : null;
        Player player = actorEntity instanceof Player p ? p : null;
        Entity target = request.get("target") instanceof Entity e ? e : null;
        Level level = request.get("level") instanceof Level lvl ? lvl : null;
        Map<String, Object> eventMap = request.get("event") instanceof Map<?, ?> m
                ? (Map<String, Object>) m
                : Collections.emptyMap();
        CombatContext combatContext = new CombatContext(
                player,
                target,
                actorEntity,
                player != null ? player.getMainHandItem() : null,
                null,
                eventMap
        );
        return new ScriptExecutionContext(
                player,
                target,
                player != null ? player.getMainHandItem() : null,
                level,
                combatContext,
                "imc_bridge",
                eventMap,
                Collections.emptyMap(),
                Collections.emptySet()
        );
    }

    private static boolean hasLibraryFunction(@Nullable String qualifiedCall) {
        if (qualifiedCall == null || qualifiedCall.isBlank()) {
            return false;
        }
        int dot = qualifiedCall.lastIndexOf('.');
        if (dot <= 0 || dot >= qualifiedCall.length() - 1) {
            return false;
        }
        ScriptLibrary lib = ScriptLibraryLoader.INSTANCE.getLibrary(qualifiedCall.substring(0, dot).trim());
        return lib != null && lib.getCallable(qualifiedCall.substring(dot + 1).trim()) != null;
    }

    private static void handleRegisterResource(String senderModId, Object payload) {
        if (!(payload instanceof Map<?, ?> rawMap)) {
            FancyLogger.recordDatapackError(
                    "IMC_BRIDGE_ERROR",
                    senderModId + ":" + METHOD_REGISTER_RESOURCE,
                    "Expected Map payload for register_resource",
                    "Send Map.of(\"id\", \"...\", \"getCurrent\", ..., \"getMax\", ..., \"tryConsume\", ..., \"restore\", ...)."
            );
            return;
        }
        CombatResourceRegistry.registerImcResource(senderModId, rawMap);
    }

    private static boolean hasKnownResource(@Nullable String resourceId) {
        return CombatResourceRegistry.hasAvailableResource(resourceId);
    }

    private static boolean bridgeTryConsumeResource(@Nullable Map<String, Object> request) {
        if (request == null || !(request.get("entity") instanceof LivingEntity entity)) {
            return false;
        }
        String resource = normalizeResourceKey(request.get("resource"));
        double amount = Math.max(0.0, ScriptExecutionContext.toDouble(request.get("amount")));
        boolean simulate = request.get("simulate") instanceof Boolean b && b;
        boolean requireResource = request.get("requireResource") instanceof Boolean b && b;
        return CombatResourceHelper.tryConsume(entity, resource, amount, simulate, requireResource);
    }

    private static double bridgeRestoreResource(@Nullable Map<String, Object> request) {
        if (request == null || !(request.get("entity") instanceof LivingEntity entity)) {
            return 0.0;
        }
        String resource = normalizeResourceKey(request.get("resource"));
        double amount = Math.max(0.0, ScriptExecutionContext.toDouble(request.get("amount")));
        return CombatResourceHelper.restore(entity, resource, amount);
    }

    private static double bridgeGetResource(@Nullable Map<String, Object> request) {
        if (request == null || !(request.get("entity") instanceof LivingEntity entity)) {
            return 0.0;
        }
        return CombatResourceHelper.getCurrent(entity, normalizeResourceKey(request.get("resource")));
    }

    private static double bridgeGetMaxResource(@Nullable Map<String, Object> request) {
        if (request == null) {
            return 0.0;
        }
        LivingEntity entity = request.get("entity") instanceof LivingEntity living ? living : null;
        if (entity != null) {
            return CombatResourceHelper.getMax(entity, normalizeResourceKey(request.get("resource")));
        }
        var resolved = CombatResourceRegistry.resolveFirstAvailable(normalizeResourceKey(request.get("resource")));
        return resolved != null ? resolved.provider().getMax(null) / resolved.scale() : 0.0;
    }

    private static String normalizeResourceKey(@Nullable Object raw) {
        return raw != null ? String.valueOf(raw).trim() : "";
    }

    @Nullable
    private static LivingEntity resolveLivingSubject(Map<String, Object> call) {
        Object subject = call.get("subject");
        if (subject instanceof LivingEntity le) {
            return le;
        }
        Object actor = call.get("actor");
        return actor instanceof LivingEntity le ? le : null;
    }

    private static void recordBridgeInvocationError(String senderModId, String target, Exception e) {
        FancyLogger.recordDatapackError(
                "IMC_BRIDGE_INVOCATION_ERROR",
                senderModId + " -> " + target,
                e.getMessage(),
                "Check external bridge callback arguments and entity state."
        );
    }
}
