package net.dndats.hnscript.scripting.script_classes;

import net.dndats.hnscript.scripting.ast.HnsLibraryCallable;
import net.dndats.hnscript.scripting.ast.NativeLibraryFunction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public class ScriptLibrary {

    public static final String RESERVED_EVENT_NAMESPACE = "event";

    private final ResourceLocation id;
    private final String callAlias;
    private final Map<String, HnsLibraryCallable> callables = new LinkedHashMap<>();

    public ScriptLibrary(ResourceLocation id, String callAlias) {
        this.id = id;
        this.callAlias = callAlias;
    }

    public ResourceLocation getId() {
        return this.id;
    }

    public String getCallAlias() {
        return this.callAlias != null && !this.callAlias.isBlank()
                ? this.callAlias
                : (this.id != null ? this.id.getPath() : "");
    }

    public Map<String, HnsLibraryCallable> getCallables() {
        return Collections.unmodifiableMap(this.callables);
    }

    @Nullable
    public HnsLibraryCallable getCallable(@Nullable String functionName) {
        if (functionName == null || functionName.isBlank()) {
            return null;
        }
        return this.callables.get(functionName);
    }

    public void registerCallable(HnsLibraryCallable callable) {
        if (callable != null && callable.getName() != null) {
            this.callables.put(callable.getName(), callable);
        }
    }

    public void registerNativeFunction(String name, Function<Map<String, Object>, Object> callback) {
        registerCallable(new NativeLibraryFunction(name, callback));
    }

    public void registerNativeFunction(
            String name,
            @Nullable List<String> positionalParamNames,
            Function<Map<String, Object>, Object> callback
    ) {
        registerCallable(new NativeLibraryFunction(name, positionalParamNames, callback));
    }

    public static ResourceLocation resolveCanonicalResourceId(String rawAlias, String defaultNamespace) {
        String namespace = defaultNamespace;
        String path = rawAlias;
        int colon = rawAlias.indexOf(':');
        if (colon > 0) {
            namespace = sanitizeResourceSegment(rawAlias.substring(0, colon), defaultNamespace);
            path = rawAlias.substring(colon + 1);
        }
        String sanitizedPath = sanitizeResourceSegment(path, "unnamed_library");
        return ResourceLocation.fromNamespaceAndPath(namespace, sanitizedPath);
    }

    private static String sanitizeResourceSegment(String input, String fallback) {
        if (input == null || input.isBlank()) {
            return fallback;
        }
        StringBuilder sb = new StringBuilder();
        String lower = input.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '-' || c == '/') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? fallback : sb.toString();
    }
}
