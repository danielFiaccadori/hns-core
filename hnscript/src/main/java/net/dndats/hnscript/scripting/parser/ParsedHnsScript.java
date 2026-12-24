package net.dndats.hnscript.scripting.parser;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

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

    public boolean isType(String expectedType) {
        if (expectedType == null || this.rootType == null) {
            return false;
        }
        if (this.rootType.equalsIgnoreCase(expectedType)) {
            return true;
        }
        String canonicalExpected = ScriptDomainRegistry.canonicalizeRootType(expectedType);
        String canonicalActual = ScriptDomainRegistry.canonicalizeRootType(this.rootType);
        return canonicalExpected != null && canonicalExpected.equalsIgnoreCase(canonicalActual);
    }
}
