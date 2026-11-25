package net.dndats.hnscript.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Extensible central registry responsible for parsing loose root-level {@link ScriptComponent} blocks
 * from {@link JsonObject} definitions and attaching them to {@link ScriptableObject} instances.
 */
public final class ScriptComponentRegistry {

    /**
     * Functional extractor producing an optional {@link ScriptComponent} from an owner and root JSON.
     */
    @FunctionalInterface
    public interface ComponentExtractor {
        ScriptComponent extract(ScriptableObject owner, JsonObject rootJson);
    }

    private static final List<ComponentExtractor> EXTRACTORS = new CopyOnWriteArrayList<>();

    private ScriptComponentRegistry() {
    }

    /**
     * Registers a host component extractor invoked when populating loose scriptable components.
     */
    public static void registerExtractor(ComponentExtractor extractor) {
        if (extractor != null) {
            EXTRACTORS.add(extractor);
        }
    }

    /**
     * Extracts all matching loose root-level components from {@code rootJson} and registers them on {@code owner}.
     */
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
