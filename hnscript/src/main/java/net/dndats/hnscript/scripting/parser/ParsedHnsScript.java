package net.dndats.hnscript.scripting.parser;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Represents the parsed output of an .hns script file.
 * Encapsulates the root object type, the root JsonObject payload, static constants,
 * initial local variables, persistent variable declarations, compiled event blocks,
 * optional ability parameter declarations, and {@code public}-qualified variable names.
 */
public record ParsedHnsScript(
        String rootType,
        JsonObject rootObject,
        String sourceName,
        Map<String, Object> staticVariables,
        Map<String, Object> initialLocalVariables,
        Map<String, Object> persistentVariables,
        Map<String, ScriptEventBlock> eventBlocks,
        Map<String, Object> abilityParameters,
        Set<String> publicVariables
) {

    public ParsedHnsScript(String rootType, JsonObject rootObject) {
        this(rootType, rootObject, "", Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet());
    }

    public ParsedHnsScript(String rootType, JsonObject rootObject, Map<String, Object> staticVariables) {
        this(rootType, rootObject, "", staticVariables, Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet());
    }

    public ParsedHnsScript(String rootType, JsonObject rootObject, Map<String, Object> staticVariables,
                           Map<String, Object> initialLocalVariables, Map<String, Object> persistentVariables,
                           Map<String, ScriptEventBlock> eventBlocks) {
        this(rootType, rootObject, "", staticVariables, initialLocalVariables, persistentVariables, eventBlocks, Collections.emptyMap(), Collections.emptySet());
    }

    public ParsedHnsScript(String rootType, JsonObject rootObject, String sourceName,
                           Map<String, Object> staticVariables, Map<String, Object> initialLocalVariables,
                           Map<String, Object> persistentVariables, Map<String, ScriptEventBlock> eventBlocks) {
        this(rootType, rootObject, sourceName, staticVariables, initialLocalVariables, persistentVariables, eventBlocks, Collections.emptyMap(), Collections.emptySet());
    }

    public ParsedHnsScript(String rootType, JsonObject rootObject, String sourceName,
                           Map<String, Object> staticVariables, Map<String, Object> initialLocalVariables,
                           Map<String, Object> persistentVariables, Map<String, ScriptEventBlock> eventBlocks,
                           Map<String, Object> abilityParameters) {
        this(rootType, rootObject, sourceName, staticVariables, initialLocalVariables, persistentVariables, eventBlocks, abilityParameters, Collections.emptySet());
    }

    /**
     * Checks if this parsed script matches an expected root object type.
     * Supports polymorphic matching for {@code "ability"} against {@code "basic_ability"} and {@code "passive_ability"},
     * as well as the legacy {@code "combat_item"} / {@code "combat_script"} alias.
     *
     * @param expectedType The expected root type identifier.
     * @return True if the root type matches case-insensitively, false otherwise.
     */
    public boolean isType(String expectedType) {
        if (expectedType == null || this.rootType == null) {
            return false;
        }
        if (this.rootType.equalsIgnoreCase(expectedType)) {
            return true;
        }
        if ("ability".equalsIgnoreCase(expectedType)
                && ("basic_ability".equalsIgnoreCase(this.rootType) || "passive_ability".equalsIgnoreCase(this.rootType))) {
            return true;
        }
        // Backward compatibility alias for combat_item <-> combat_script
        if (("combat_item".equalsIgnoreCase(expectedType) || "combat_script".equalsIgnoreCase(expectedType))
                && ("combat_item".equalsIgnoreCase(this.rootType) || "combat_script".equalsIgnoreCase(this.rootType))) {
            return true;
        }
        return false;
    }
}
