package net.dndats.hnscript.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ScriptComponentRegistry {

    @FunctionalInterface
    public interface ComponentExtractor {
        ScriptComponent extract(ScriptableObject owner, JsonObject rootJson);
    }

    private static final List<ComponentExtractor> EXTRACTORS = new CopyOnWriteArrayList<>();
    private static final Set<Class<? extends ScriptComponent>> REGISTERED_CLASSES = ConcurrentHashMap.newKeySet();
    private static final List<HnsComponentSchema<? extends ScriptComponent>> REGISTERED_SCHEMAS = new CopyOnWriteArrayList<>();

    private ScriptComponentRegistry() {
    }

    public static void registerExtractor(ComponentExtractor extractor) {
        if (extractor != null) {
            EXTRACTORS.add(extractor);
        }
    }

    public static void registerComponentClass(Class<? extends ScriptComponent> componentClass) {
        if (componentClass == null) {
            return;
        }
        if (!ScriptComponent.class.isAssignableFrom(componentClass)) {
            throw new IllegalArgumentException(
                    "Class '" + componentClass.getName() + "' must implement ScriptComponent."
            );
        }
        if (!componentClass.isAnnotationPresent(HnsComponent.class)) {
            throw new IllegalArgumentException(
                    "Class '" + componentClass.getName() + "' is missing required @HnsComponent annotation."
            );
        }
        if (!REGISTERED_CLASSES.add(componentClass)) {
            return;
        }
        HnsComponentSchema<? extends ScriptComponent> schema = HnsComponentSchema.of(componentClass);
        REGISTERED_SCHEMAS.add(schema);
        registerExtractor((owner, rootJson) -> {
            if (owner == null || owner.hasComponent(componentClass)) {
                return null;
            }
            return schema.extractFromOwnerJson(owner, rootJson);
        });
    }

    public static boolean isComponentClassRegistered(Class<? extends ScriptComponent> componentClass) {
        return componentClass != null && REGISTERED_CLASSES.contains(componentClass);
    }

    public static List<HnsComponentSchema<? extends ScriptComponent>> getRegisteredSchemas() {
        HnsBootstrapManager.ensureBootstrapped();
        return List.copyOf(REGISTERED_SCHEMAS);
    }

    public static void collectAllowedOwnerKeys(
            ScriptableObject owner,
            PropertyScope targetScope,
            Set<String> sink
    ) {
        HnsBootstrapManager.ensureBootstrapped();
        if (owner == null || targetScope == null || sink == null) {
            return;
        }
        for (HnsComponentSchema<? extends ScriptComponent> schema : REGISTERED_SCHEMAS) {
            if (schema.acceptsOwner(owner)) {
                schema.collectAllowedOwnerKeys(targetScope, sink);
            }
        }
    }

    public static void populateLooseComponents(ScriptableObject owner, JsonObject rootJson) {
        HnsBootstrapManager.ensureBootstrapped();
        if (owner == null || rootJson == null) {
            return;
        }
        for (ComponentExtractor extractor : EXTRACTORS) {
            ScriptComponent component = extractor.extract(owner, rootJson);
            if (component != null) {
                owner.addComponent(component);
            }
        }
    }

    public static ComponentExtractor extractForAny(String key, Function<JsonElement, ScriptComponent> parser) {
        return (owner, root) -> root.has(key) ? parser.apply(root.get(key)) : null;
    }

    public static ComponentExtractor objectExtractor(
            Class<?> primaryType,
            Class<?> secondaryType,
            String key,
            Function<JsonObject, ScriptComponent> parser
    ) {
        return (owner, root) -> {
            if (!primaryType.isInstance(owner) && (secondaryType == null || !secondaryType.isInstance(owner))) {
                return null;
            }
            if (root.has(key) && root.get(key).isJsonObject()) {
                return parser.apply(root.getAsJsonObject(key));
            }
            return null;
        };
    }

    public static ComponentExtractor elementExtractor(
            Predicate<ScriptableObject> ownerGuard,
            Function<JsonElement, ScriptComponent> parser,
            String... keys
    ) {
        return (owner, root) -> {
            if (!ownerGuard.test(owner)) {
                return null;
            }
            for (String key : keys) {
                if (root.has(key) && !root.get(key).isJsonNull()) {
                    return parser.apply(root.get(key));
                }
            }
            return null;
        };
    }

    public static ComponentExtractor stringExtractor(
            Predicate<ScriptableObject> ownerGuard,
            Function<String, ScriptComponent> factory,
            String... keys
    ) {
        return (owner, root) -> {
            if (!ownerGuard.test(owner)) {
                return null;
            }
            for (String key : keys) {
                if (root.has(key) && !root.get(key).isJsonNull()) {
                    return factory.apply(root.get(key).getAsString());
                }
            }
            return null;
        };
    }
}
