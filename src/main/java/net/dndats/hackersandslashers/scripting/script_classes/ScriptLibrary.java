package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.ast.ScriptLibraryFunction;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reusable {@code library} script object exporting parameterized {@link ScriptLibraryFunction}s
 * that can be invoked from event blocks using {@code <libraryId>.<functionName> { ... }}
 * or {@code <libraryId>.<functionName>(...)}.
 */
public class ScriptLibrary extends ScriptableObject {

    public static final String RESERVED_EVENT_NAMESPACE = "event";

    private String callAlias;
    private final Map<String, ScriptLibraryFunction> functions = new LinkedHashMap<>();

    public ScriptLibrary() {
        super();
    }

    public ScriptLibrary(ResourceLocation id, String callAlias) {
        super(id);
        this.callAlias = callAlias;
    }

    public String getCallAlias() {
        return this.callAlias != null && !this.callAlias.isBlank()
                ? this.callAlias
                : (this.id != null ? this.id.getPath() : "");
    }

    public void setCallAlias(String callAlias) {
        this.callAlias = callAlias;
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.NONE;
    }

    public Map<String, ScriptLibraryFunction> getFunctions() {
        return Collections.unmodifiableMap(this.functions);
    }

    @Nullable
    public ScriptLibraryFunction getFunction(@Nullable String functionName) {
        if (functionName == null || functionName.isBlank()) {
            return null;
        }
        return this.functions.get(functionName);
    }

    public void registerFunction(ScriptLibraryFunction function) {
        if (function != null && function.getName() != null) {
            this.functions.put(function.getName(), function);
        }
    }

    @Override
    public void populateFromParsedScript(ParsedHnsScript parsedScript) {
        super.populateFromParsedScript(parsedScript);
        if (parsedScript != null && parsedScript.libraryFunctions() != null) {
            this.functions.putAll(parsedScript.libraryFunctions());
        }
    }

    /**
     * Parses a {@link ScriptLibrary} from its compiled {@link ParsedHnsScript}.
     * Enforces mandatory {@code setup { id = "..." }} and forbids the reserved {@code "event"} alias.
     *
     * @param parsedScript Parsed HnScript AST result.
     * @param fallbackId   Optional fallback resource ID derived from file path.
     * @return Populated {@link ScriptLibrary}.
     */
    public static ScriptLibrary fromParsedScript(ParsedHnsScript parsedScript, @Nullable ResourceLocation fallbackId) {
        JsonObject rootObj = parsedScript != null ? parsedScript.rootObject() : new JsonObject();
        ScriptLibrary library = fromJson(rootObj, fallbackId);
        library.populateFromParsedScript(parsedScript);
        return library;
    }

    /**
     * Parses a {@link ScriptLibrary} header from JSON payload, enforcing {@code setup { id = "..." }}.
     *
     * @param rootObj    Parsed root JSON object of the {@code library} block.
     * @param fallbackId Optional fallback resource ID for namespace resolution.
     * @return Populated {@link ScriptLibrary}.
     */
    public static ScriptLibrary fromJson(JsonObject rootObj, @Nullable ResourceLocation fallbackId) {
        JsonObject setup = SetupValidator.requireSetupBlock(rootObj, "ScriptLibrary");
        String trimmedAlias = SetupValidator.requireNonBlankString(setup, "id", "ScriptLibrary");
        if (RESERVED_EVENT_NAMESPACE.equalsIgnoreCase(trimmedAlias)) {
            throw new IllegalArgumentException("ScriptLibrary id cannot be reserved namespace '" + RESERVED_EVENT_NAMESPACE + "'.");
        }

        String defaultNamespace = fallbackId != null ? fallbackId.getNamespace() : HackersAndSlashers.MODID;
        ResourceLocation canonicalId = resolveCanonicalResourceId(trimmedAlias, defaultNamespace);

        ScriptLibrary library = new ScriptLibrary(canonicalId, trimmedAlias);
        return library;
    }

    /**
     * Resolves a valid lowercase {@link ResourceLocation} even when {@code setup.id} uses camelCase aliases
     * such as {@code "combatUtils"}.
     */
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

