package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsEvent;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry.ActionParamSpec;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.reflection.HnsPropertyBinder;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsAnnotationDiscoveryHelper;
import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

public final class HnsAnnotationManager {

    private static final Map<Class<?>, Function<HnsActionContext, ?>> CONTEXT_ADAPTERS = new ConcurrentHashMap<>();
    private static final List<Consumer<Class<?>>> RESOURCE_CLASS_HANDLERS = new CopyOnWriteArrayList<>();

    private HnsAnnotationManager() {
    }

    /**
     * Registers a host-specific context adapter allowing {@code @HnsAction} methods to request
     * host context parameter types (such as {@code CombatContext}) directly without tight engine coupling.
     */
    public static <T> void registerContextAdapter(Class<T> type, Function<HnsActionContext, T> adapter) {
        if (type != null && adapter != null) {
            CONTEXT_ADAPTERS.put(type, adapter);
        }
    }

    /**
     * Registers a host handler invoked when {@code @HnsResource} classes are discovered or manually registered.
     */
    public static void registerResourceClassHandler(Consumer<Class<?>> handler) {
        if (handler != null) {
            RESOURCE_CLASS_HANDLERS.add(handler);
        }
    }

    /**
     * Scans all loaded NeoForge mods for HnScript annotations and registers libraries,
     * script actions, and resource providers whose optional {@code requiredMod} is loaded.
     */
    public static void scanAndRegisterAll() {
        HnsBootstrapManager.ensureBootstrapped();
        HnsAnnotationDiscoveryHelper.DiscoveryResult result = HnsAnnotationDiscoveryHelper.discoverAnnotatedClasses();
        ClassLoader classLoader = HnsAnnotationManager.class.getClassLoader();

        for (String className : result.libraryClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "library");
            if (clazz != null) {
                String detectedModId = result.libraryModIds().get(className);
                registerLibraryClass(ScriptLibraryLoader.INSTANCE, clazz, detectedModId);
            }
        }
        for (String className : result.actionClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "action");
            if (clazz != null) {
                registerActionMethods(clazz);
            }
        }
        for (String className : result.resourceClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "resource");
            if (clazz != null) {
                registerResourceClass(clazz);
            }
        }
        for (String className : result.eventClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "event");
            if (clazz != null) {
                registerEventClass(clazz);
            }
        }
        for (String className : result.componentClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "component");
            if (clazz != null) {
                registerComponentClass(clazz);
            }
        }
        for (String className : result.objectClasses()) {
            Class<?> clazz = loadClassQuietly(className, classLoader, "object");
            if (clazz != null) {
                registerObjectClass(clazz);
            }
        }
    }

    public static void registerAnnotatedClass(Class<?>... classes) {
        HnsBootstrapManager.ensureBootstrapped();
        if (classes == null) {
            return;
        }
        for (Class<?> clazz : classes) {
            if (clazz == null) {
                continue;
            }
            if (clazz.isAnnotationPresent(HnsLibrary.class)) {
                registerLibraryClass(ScriptLibraryLoader.INSTANCE, clazz);
            }
            registerActionMethods(clazz);
            if (clazz.isAnnotationPresent(HnsResource.class)) {
                registerResourceClass(clazz);
            }
            if (clazz.isAnnotationPresent(HnsEvent.class)) {
                registerEventClass(clazz);
            }
            if (clazz.isAnnotationPresent(HnsComponent.class)) {
                registerComponentClass(clazz);
            }
            if (clazz.isAnnotationPresent(HnsObject.class)) {
                registerObjectClass(clazz);
            }
        }
    }

    /**
     * Binds all static {@link HnsFunction} methods declared on an {@link HnsLibrary} class
     * into the provided {@link ScriptLibraryLoader}.
     */
    public static void registerLibraryClass(ScriptLibraryLoader loader, Class<?> clazz) {
        registerLibraryClass(loader, clazz, null);
    }

    /**
     * Binds all static {@link HnsFunction} methods declared on an {@link HnsLibrary} class
     * into the provided {@link ScriptLibraryLoader}, using {@code fallbackNamespace} when the
     * annotation omits {@code namespace}.
     */
    public static void registerLibraryClass(
            ScriptLibraryLoader loader,
            Class<?> clazz,
            @Nullable String fallbackNamespace
    ) {
        if (loader == null || clazz == null) {
            return;
        }
        HnsLibrary libraryMeta = clazz.getAnnotation(HnsLibrary.class);
        if (libraryMeta == null) {
            return;
        }
        if (!HnsAnnotationDiscoveryHelper.isModRequirementMet(libraryMeta.requiredMod())) {
            return;
        }

        String rawId = libraryMeta.value().trim();
        if (rawId.isEmpty()) {
            logRegistrationError(clazz.getName(), "@HnsLibrary value cannot be blank.");
            return;
        }
        String explicitNamespace = libraryMeta.namespace().trim();
        String defaultNamespace = !explicitNamespace.isEmpty()
                ? explicitNamespace
                : (fallbackNamespace != null && !fallbackNamespace.isBlank() ? fallbackNamespace.trim() : "");
        String qualifiedId = qualifyIdentifier(defaultNamespace, rawId);

        for (Method method : clazz.getDeclaredMethods()) {
            HnsFunction fnMeta = method.getAnnotation(HnsFunction.class);
            if (fnMeta == null) {
                continue;
            }
            if (!Modifier.isStatic(method.getModifiers())) {
                logRegistrationError(clazz.getSimpleName() + "#" + method.getName(),
                        "@HnsFunction methods must be static.");
                continue;
            }
            String fnName = fnMeta.value().trim().isEmpty() ? method.getName() : fnMeta.value().trim();
            method.setAccessible(true);

            List<String> positionalParams = extractPositionalParamNames(method);
            Function<Map<String, Object>, Object> callback = createFunctionAdapter(qualifiedId, fnName, method);
            if (libraryMeta.core()) {
                loader.registerCoreFunction(rawId, fnName, positionalParams, callback);
            } else {
                loader.registerNativeFunction(
                        rawId,
                        defaultNamespace.isEmpty() ? null : defaultNamespace,
                        fnName,
                        positionalParams,
                        callback
                );
            }
        }
    }

    /**
     * Binds all static {@link HnsAction} methods declared on {@code clazz} into {@link ScriptActionRegistry}.
     */
    public static void registerActionMethods(Class<?> clazz) {
        if (clazz == null) {
            return;
        }
        HnsAction classMeta = clazz.getAnnotation(HnsAction.class);
        if (classMeta != null && !HnsAnnotationDiscoveryHelper.isModRequirementMet(classMeta.requiredMod())) {
            return;
        }

        for (Method method : clazz.getDeclaredMethods()) {
            HnsAction methodMeta = method.getAnnotation(HnsAction.class);
            if (methodMeta == null) {
                continue;
            }
            if (!Modifier.isStatic(method.getModifiers())) {
                logRegistrationError(clazz.getSimpleName() + "#" + method.getName(),
                        "@HnsAction methods must be static.");
                continue;
            }
            if (!HnsAnnotationDiscoveryHelper.isModRequirementMet(methodMeta.requiredMod())) {
                continue;
            }

            String rawName = methodMeta.value().trim().isEmpty() ? method.getName() : methodMeta.value().trim();
            String namespace = !methodMeta.namespace().isBlank()
                    ? methodMeta.namespace()
                    : (classMeta != null ? classMeta.namespace() : "");
            String actionName = qualifyIdentifier(namespace, rawName);

            boolean supportsAudience = methodMeta.supportsAudience()
                    || (classMeta != null && classMeta.supportsAudience());
            boolean visualSafe = methodMeta.visualSafe()
                    || (classMeta != null && classMeta.visualSafe());

            method.setAccessible(true);
            ScriptActionRegistry.ParamsActionCallback adapter = createActionAdapter(actionName, method);
            List<ActionParamSpec> actionParams = extractActionParamSpecs(method);
            ScriptActionRegistry.register(actionName, adapter, supportsAudience, visualSafe, actionParams);
        }
    }

    /**
     * Dispatches an {@link HnsResource}-annotated class to registered host resource handlers.
     */
    public static void registerResourceClass(Class<?> clazz) {
        HnsBootstrapManager.ensureBootstrapped();
        if (clazz == null) {
            return;
        }
        HnsResource resourceMeta = clazz.getAnnotation(HnsResource.class);
        if (resourceMeta == null) {
            return;
        }
        if (!HnsAnnotationDiscoveryHelper.isModRequirementMet(resourceMeta.requiredMod())) {
            return;
        }
        if (RESOURCE_CLASS_HANDLERS.isEmpty()) {
            logRegistrationError(clazz.getName(), "No @HnsResource handler registered to consume provider.");
            return;
        }
        for (Consumer<Class<?>> handler : RESOURCE_CLASS_HANDLERS) {
            handler.accept(clazz);
        }
    }

    /**
     * Registers an {@link HnsComponent}-annotated {@link ScriptComponent} class into {@link ScriptComponentRegistry}.
     */
    @SuppressWarnings("unchecked")
    public static void registerComponentClass(Class<?> clazz) {
        HnsBootstrapManager.ensureBootstrapped();
        if (clazz == null || !clazz.isAnnotationPresent(HnsComponent.class)) {
            return;
        }
        if (!ScriptComponent.class.isAssignableFrom(clazz)) {
            logRegistrationError(
                    clazz.getName(),
                    "@HnsComponent class must implement ScriptComponent for global ScriptComponentRegistry registration."
            );
            return;
        }
        try {
            ScriptComponentRegistry.registerComponentClass((Class<? extends ScriptComponent>) clazz);
        } catch (Exception e) {
            logRegistrationError(clazz.getName(), e.getMessage());
        }
    }

    public static void registerEventClass(Class<?> clazz) {
        HnsBootstrapManager.ensureBootstrapped();
        if (clazz == null) {
            return;
        }
        HnsEvent meta = clazz.getAnnotation(HnsEvent.class);
        if (meta == null || !HnsAnnotationDiscoveryHelper.isModRequirementMet(meta.requiredMod())) {
            return;
        }

        String domainName = resolveEventDomainName(clazz, meta);
        EventDomain domain = ScriptEventRegistry.register(domainName)
                .supports(meta.phase())
                .side(meta.side());
        if (meta.visual()) {
            domain.visualEvent();
        }
        if (!meta.defaultSubject().isBlank()) {
            domain.defaultSubject(meta.defaultSubject().trim());
        }

        boolean registeredAlias = false;
        for (String alias : meta.aliases()) {
            if (alias != null && !alias.isBlank()) {
                domain.alias(alias.trim(), meta.phase());
                registeredAlias = true;
            }
        }
        if (!registeredAlias) {
            String fallbackAlias = !meta.value().isBlank() ? meta.value().trim() : domainName;
            domain.alias(fallbackAlias, meta.phase());
        }

        for (String paramName : meta.params()) {
            if (paramName != null && !paramName.isBlank()) {
                domain.param(paramName.trim(), Object.class, "");
            }
        }
        if (clazz.isRecord()) {
            for (RecordComponent component : clazz.getRecordComponents()) {
                String name = component.getName();
                if (!isImplicitActorParam(name)) {
                    domain.param(name, component.getType(), "");
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static void registerObjectClass(Class<?> clazz) {
        HnsBootstrapManager.ensureBootstrapped();
        if (clazz == null || !clazz.isAnnotationPresent(HnsObject.class)) {
            return;
        }
        if (!ScriptableObject.class.isAssignableFrom(clazz)) {
            logRegistrationError(
                    clazz.getName(),
                    "@HnsObject class must extend ScriptableObject."
            );
            return;
        }
        try {
            Class<? extends ScriptableObject> objectClass = (Class<? extends ScriptableObject>) clazz;
            HnsObjectRegistry.register(objectClass);
            HnsObject meta = clazz.getAnnotation(HnsObject.class);
            if (meta != null && meta.events().length > 0) {
                registerObjectDeclaredEvents(HnsObjectSchema.of(objectClass), meta.events());
            }
        } catch (Exception e) {
            logRegistrationError(clazz.getName(), e.getMessage());
        }
    }

    private static void registerObjectDeclaredEvents(
            HnsObjectSchema<? extends ScriptableObject> schema,
            String[] eventNames
    ) {
        for (String rawEvent : eventNames) {
            if (rawEvent == null || rawEvent.isBlank()) {
                continue;
            }
            String eventName = rawEvent.trim();
            if (ScriptEventRegistry.resolveByAlias(eventName) != null) {
                continue;
            }
            EventDomain domain = ScriptEventRegistry.register(eventName.toLowerCase(Locale.ROOT))
                    .supports(EventPhase.INSTANT)
                    .alias(eventName, EventPhase.INSTANT);
            for (HnsPropertyBinder.PropertyBinding binding : schema.getPropertyBindings()) {
                domain.param(binding.primaryKey(), binding.rawType(), "");
            }
        }
    }

    public static String resolveEventDomainName(Class<?> clazz, HnsEvent meta) {
        if (!meta.domain().isBlank()) {
            return meta.domain().trim();
        }
        if (!meta.value().isBlank()) {
            return meta.value().trim();
        }
        String simple = clazz.getSimpleName();
        if (simple.endsWith("Event") && simple.length() > "Event".length()) {
            simple = simple.substring(0, simple.length() - "Event".length());
        }
        return simple.toLowerCase(Locale.ROOT);
    }

    private static boolean isImplicitActorParam(String name) {
        return "player".equals(name) || "target".equals(name)
                || "subject".equals(name) || "weapon".equals(name);
    }

    private static List<String> extractPositionalParamNames(Method method) {
        List<String> names = new ArrayList<>();
        for (Parameter parameter : method.getParameters()) {
            HnsParam paramMeta = parameter.getAnnotation(HnsParam.class);
            if (paramMeta != null && !paramMeta.value().isBlank()) {
                names.add(paramMeta.value().trim());
            }
        }
        return List.copyOf(names);
    }

    private static List<ActionParamSpec> extractActionParamSpecs(Method method) {
        List<ActionParamSpec> specs = new ArrayList<>();
        for (Parameter parameter : method.getParameters()) {
            HnsParam paramMeta = parameter.getAnnotation(HnsParam.class);
            if (paramMeta == null || paramMeta.value().isBlank()) {
                continue;
            }
            Class<?> rawType = parameter.getType();
            String typeName = describeSimpleType(rawType);
            String defaultVal = describeParamDefault(rawType, paramMeta);
            String fallback = paramMeta.contextFallback().isBlank() ? null : paramMeta.contextFallback().trim();
            specs.add(new ActionParamSpec(paramMeta.value().trim(), typeName, defaultVal, fallback));
        }
        return List.copyOf(specs);
    }

    private static String describeSimpleType(Class<?> rawType) {
        if (rawType == String.class) return "string";
        if (rawType == boolean.class || rawType == Boolean.class) return "boolean";
        if (rawType == int.class || rawType == Integer.class || rawType == long.class || rawType == Long.class) return "integer";
        if (rawType == float.class || rawType == Float.class || rawType == double.class || rawType == Double.class) return "number";
        if (rawType.getSimpleName().equals("ResourceLocation")) return "resourceLocation";
        if (rawType.getSimpleName().equals("Vec3")) return "vec3";
        if (List.class.isAssignableFrom(rawType)) return "array";
        if (Map.class.isAssignableFrom(rawType)) return "object";
        return rawType.getSimpleName();
    }

    @Nullable
    private static String describeParamDefault(Class<?> rawType, HnsParam paramMeta) {
        if ((rawType == double.class || rawType == Double.class || rawType == float.class || rawType == Float.class)
                && !Double.isNaN(paramMeta.defaultDouble())) {
            return String.valueOf(paramMeta.defaultDouble());
        }
        if ((rawType == int.class || rawType == Integer.class || rawType == long.class || rawType == Long.class)
                && paramMeta.defaultInt() != Integer.MIN_VALUE) {
            return String.valueOf(paramMeta.defaultInt());
        }
        if (rawType == boolean.class || rawType == Boolean.class) {
            return String.valueOf(paramMeta.defaultBoolean());
        }
        if (!HnsTypeCoercionHelper.UNSET_STRING_SENTINEL.equals(paramMeta.defaultString())) {
            return paramMeta.defaultString();
        }
        return null;
    }

    private static Function<Map<String, Object>, Object> createFunctionAdapter(
            String libraryId,
            String fnName,
            Method method
    ) {
        Parameter[] parameters = method.getParameters();
        return call -> {
            Object[] args = new Object[parameters.length];
            ScriptExecutionContext execCtx = call.get("__context") instanceof ScriptExecutionContext ctx ? ctx : null;
            @SuppressWarnings("unchecked")
            Set<String> explicitKeys = call.get("__explicitKeys") instanceof Set<?> set ? (Set<String>) set : null;

            for (int i = 0; i < parameters.length; i++) {
                args[i] = resolveFunctionParameter(parameters[i], call, execCtx, explicitKeys);
            }

            try {
                Object result = method.invoke(null, args);
                return method.getReturnType() == void.class ? null : result;
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                FancyLogger.recordDatapackError(
                        "NATIVE_LIBRARY_ERROR",
                        libraryId + "." + fnName,
                        "Annotated @HnsFunction threw an exception: " + cause.getMessage(),
                        "Check parameter annotations and argument types for " + libraryId + "." + fnName + "."
                );
                return null;
            }
        };
    }

    private static ScriptActionRegistry.ParamsActionCallback createActionAdapter(String actionName, Method method) {
        Parameter[] parameters = method.getParameters();
        return (context, params) -> {
            ActionParams safeParams = params != null ? params : ActionParams.EMPTY;
            Object[] args = new Object[parameters.length];
            for (int i = 0; i < parameters.length; i++) {
                args[i] = resolveActionParameter(parameters[i], context, safeParams);
            }

            try {
                method.invoke(null, args);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                FancyLogger.recordDatapackError(
                        "NATIVE_ACTION_ERROR",
                        actionName,
                        "Annotated @HnsAction threw an exception: " + cause.getMessage(),
                        "Check parameter annotations and execution context for action '" + actionName + "'."
                );
            }
        };
    }

    @Nullable
    private static Object resolveFunctionParameter(
            Parameter parameter,
            Map<String, Object> call,
            @Nullable ScriptExecutionContext execCtx,
            @Nullable Set<String> explicitKeys
    ) {
        Class<?> targetType = parameter.getType();

        if (targetType == Map.class && !parameter.isAnnotationPresent(HnsParam.class)
                && !parameter.isAnnotationPresent(HnsContext.class)) {
            return call;
        }
        if (targetType == ScriptExecutionContext.class) {
            return execCtx;
        }

        HnsContext ctxMeta = parameter.getAnnotation(HnsContext.class);
        if (ctxMeta != null) {
            Object rawCtx = resolveFromFunctionContext(ctxMeta.value(), call, execCtx);
            return coerceWithEntityLookup(rawCtx, targetType, null, call, execCtx, null);
        }

        HnsParam paramMeta = parameter.getAnnotation(HnsParam.class);
        if (paramMeta != null) {
            ExplicitArg lookup = findFunctionArg(call, explicitKeys, paramMeta);
            Object raw = lookup.present()
                    ? lookup.value()
                    : resolveContextFallback(paramMeta.contextFallback(), call, execCtx, null);
            return coerceWithEntityLookup(raw, targetType, paramMeta, call, execCtx, null);
        }

        return HnsTypeCoercionHelper.resolveDefault(null, targetType);
    }

    @Nullable
    private static Object resolveActionParameter(
            Parameter parameter,
            @Nullable HnsActionContext context,
            ActionParams params
    ) {
        Class<?> targetType = parameter.getType();

        if (targetType == HnsActionContext.class) {
            return context;
        }
        Function<HnsActionContext, ?> adapter = CONTEXT_ADAPTERS.get(targetType);
        if (adapter != null) {
            return context != null ? adapter.apply(context) : null;
        }
        if (targetType.isInstance(context)) {
            return context;
        }
        if (targetType == ActionParams.class) {
            return params;
        }
        if (targetType == Map.class && !parameter.isAnnotationPresent(HnsParam.class)
                && !parameter.isAnnotationPresent(HnsContext.class)) {
            return params.asMap();
        }

        HnsContext ctxMeta = parameter.getAnnotation(HnsContext.class);
        if (ctxMeta != null) {
            Object rawCtx = resolveFromActionContext(ctxMeta.value(), context);
            return coerceWithEntityLookup(rawCtx, targetType, null, null, null, context);
        }

        HnsParam paramMeta = parameter.getAnnotation(HnsParam.class);
        if (paramMeta != null) {
            ExplicitArg lookup = findActionArg(params.asMap(), paramMeta);
            Object raw = lookup.present()
                    ? lookup.value()
                    : resolveContextFallback(paramMeta.contextFallback(), null, null, context);
            return coerceWithEntityLookup(raw, targetType, paramMeta, null, null, context);
        }

        return HnsTypeCoercionHelper.resolveDefault(null, targetType);
    }

    private record ExplicitArg(boolean present, @Nullable Object value) {
    }

    private static ExplicitArg findFunctionArg(
            Map<String, Object> call,
            @Nullable Set<String> explicitKeys,
            HnsParam param
    ) {
        String primary = param.value();
        if (isFunctionKeyPresent(call, explicitKeys, primary)) {
            return new ExplicitArg(true, call.get(primary));
        }
        return new ExplicitArg(false, null);
    }

    private static boolean isFunctionKeyPresent(
            Map<String, Object> call,
            @Nullable Set<String> explicitKeys,
            @Nullable String key
    ) {
        if (key == null || key.isBlank()) {
            return false;
        }
        return explicitKeys != null ? explicitKeys.contains(key) : call.containsKey(key);
    }

    private static ExplicitArg findActionArg(Map<String, Object> map, HnsParam param) {
        if (map.containsKey(param.value())) {
            return new ExplicitArg(true, map.get(param.value()));
        }
        return new ExplicitArg(false, null);
    }

    @Nullable
    private static Object resolveContextFallback(
            @Nullable String slot,
            @Nullable Map<String, Object> call,
            @Nullable ScriptExecutionContext execCtx,
            @Nullable HnsActionContext actionCtx
    ) {
        if (slot == null || slot.isBlank()) {
            return null;
        }
        if (actionCtx != null) {
            return resolveFromActionContext(slot, actionCtx);
        }
        return call != null ? resolveFromFunctionContext(slot, call, execCtx) : null;
    }

    @Nullable
    private static Object resolveFromFunctionContext(
            String rawSlot,
            Map<String, Object> call,
            @Nullable ScriptExecutionContext execCtx
    ) {
        String slot = rawSlot != null ? rawSlot.trim() : "subject";
        if (slot.isEmpty()) {
            slot = "subject";
        }
        if (execCtx != null) {
            return switch (slot) {
                case "actor", "player" -> execCtx.player();
                case "target" -> execCtx.target();
                case "subject", "self" -> execCtx.subject() != null ? execCtx.subject() : execCtx.player();
                case "level" -> resolveLevel(execCtx.level(), execCtx.player(), execCtx.subject(), execCtx.target());
                case "weapon" -> execCtx.weapon();
                case "event", "parameters" -> execCtx.eventParameters();
                default -> execCtx.eventParameters().get(slot);
            };
        }
        return switch (slot) {
            case "actor", "player" -> call.get("actor");
            case "target" -> call.get("target");
            case "subject", "self" -> call.get("subject") != null ? call.get("subject") : call.get("actor");
            case "level" -> call.get("level");
            case "event", "parameters" -> call.get("event");
            default -> {
                Object eventObj = call.get("event");
                yield eventObj instanceof Map<?, ?> map ? map.get(slot) : call.get(slot);
            }
        };
    }

    @Nullable
    private static Object resolveFromActionContext(String rawSlot, @Nullable HnsActionContext ctx) {
        if (ctx == null) {
            return null;
        }
        String slot = rawSlot != null ? rawSlot.trim() : "subject";
        if (slot.isEmpty()) {
            slot = "subject";
        }
        return switch (slot) {
            case "actor", "player" -> ctx.player();
            case "target" -> ctx.target();
            case "subject", "self" -> ctx.activeEntity();
            case "level" -> ctx.level();
            case "weapon" -> ctx.weapon();
            case "event", "parameters" -> ctx.parameters();
            default -> ctx.getParameter(slot);
        };
    }

    @Nullable
    private static Object coerceWithEntityLookup(
            @Nullable Object raw,
            Class<?> targetType,
            @Nullable HnsParam param,
            @Nullable Map<String, Object> call,
            @Nullable ScriptExecutionContext execCtx,
            @Nullable HnsActionContext actionCtx
    ) {
        if (raw instanceof String name && Entity.class.isAssignableFrom(targetType)) {
            Entity resolved = resolveNamedEntity(name, call, execCtx, actionCtx);
            return targetType.isInstance(resolved) ? resolved : null;
        }
        return HnsTypeCoercionHelper.coerce(raw, targetType, param);
    }

    @Nullable
    private static Entity resolveNamedEntity(
            String name,
            @Nullable Map<String, Object> call,
            @Nullable ScriptExecutionContext execCtx,
            @Nullable HnsActionContext actionCtx
    ) {
        String key = name.trim();
        if (key.isEmpty()) {
            return null;
        }
        if (key.startsWith("event.")) {
            key = key.substring("event.".length()).trim();
        }
        Object resolved = actionCtx != null
                ? resolveFromActionContext(key, actionCtx)
                : (call != null ? resolveFromFunctionContext(key, call, execCtx) : null);
        return resolved instanceof Entity entity ? entity : null;
    }

    @Nullable
    private static Level resolveLevel(@Nullable Level direct, Entity... candidates) {
        if (direct != null) {
            return direct;
        }
        for (Entity candidate : candidates) {
            if (candidate != null && candidate.level() != null) {
                return candidate.level();
            }
        }
        return null;
    }

    private static String qualifyIdentifier(@Nullable String namespace, String rawId) {
        if (rawId.contains(":") || namespace == null || namespace.isBlank()) {
            return rawId;
        }
        return namespace.trim() + ":" + rawId;
    }

    @Nullable
    private static Class<?> loadClassQuietly(String className, ClassLoader loader, String category) {
        try {
            return Class.forName(className, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            FancyLogger.recordDatapackError(
                    "ANNOTATION_LOAD_ERROR",
                    className,
                    "Skipped HnScript " + category + " class '" + className + "': " + e.getMessage(),
                    "Ensure optional mod dependencies match @HnsLibrary/@HnsAction/@HnsResource requiredMod settings."
            );
            return null;
        }
    }

    private static void logRegistrationError(String source, String message) {
        FancyLogger.recordDatapackError(
                "ANNOTATION_REGISTRATION_ERROR",
                source,
                message,
                "Verify @HnsLibrary, @HnsFunction, @HnsAction, and @HnsResource signatures."
        );
    }
}
