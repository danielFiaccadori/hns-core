package net.dndats.hnscript.scripting.parser;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ScriptSymbolTable {

    public enum VariableKind {
        STATIC,
        OBJECT_LOCAL,
        PERSISTENT,
        ABILITY_PARAM,
        FRAME_LOCAL,
        LIBRARY_PARAM
    }

    private final Deque<Map<String, VariableKind>> scopes = new ArrayDeque<>();

    public ScriptSymbolTable() {
        this.scopes.push(new HashMap<>());
    }

    public static ScriptSymbolTable fromObjectVariables(
            @Nullable Map<String, ?> staticVars,
            @Nullable Map<String, ?> localVars,
            @Nullable Map<String, ?> persistentVars,
            @Nullable Map<String, ?> abilityParams
    ) {
        ScriptSymbolTable table = new ScriptSymbolTable();
        if (staticVars != null) {
            for (String key : staticVars.keySet()) {
                table.declareOrUpdateRoot(key, VariableKind.STATIC);
            }
        }
        if (localVars != null) {
            for (String key : localVars.keySet()) {
                table.declareOrUpdateRoot(key, VariableKind.OBJECT_LOCAL);
            }
        }
        if (persistentVars != null) {
            for (String key : persistentVars.keySet()) {
                table.declareOrUpdateRoot(key, VariableKind.PERSISTENT);
            }
        }
        if (abilityParams != null) {
            for (String key : abilityParams.keySet()) {
                table.declareOrUpdateRoot(key, VariableKind.ABILITY_PARAM);
            }
        }
        return table;
    }

    public static ScriptSymbolTable fromSerializedKinds(@Nullable Map<String, String> kindNames) {
        ScriptSymbolTable table = new ScriptSymbolTable();
        if (kindNames == null) {
            return table;
        }
        for (Map.Entry<String, String> entry : kindNames.entrySet()) {
            try {
                table.declareOrUpdateRoot(entry.getKey(), VariableKind.valueOf(entry.getValue()));
            } catch (IllegalArgumentException ignored) {
                // Ignore unrecognized legacy kind entries
            }
        }
        return table;
    }

    public void pushScope() {
        this.scopes.push(new HashMap<>());
    }

    public void popScope() {
        if (this.scopes.size() > 1) {
            this.scopes.pop();
        }
    }

    public boolean declare(@Nullable String name, VariableKind kind) {
        if (name == null || name.isBlank() || kind == null) {
            return false;
        }
        if (resolve(name) != null) {
            return false;
        }
        this.scopes.peek().put(name, kind);
        return true;
    }

    public void declareOrUpdateRoot(@Nullable String name, VariableKind kind) {
        if (name == null || name.isBlank() || kind == null) {
            return;
        }
        Map<String, VariableKind> root = this.scopes.peekLast();
        if (root != null) {
            root.put(name, kind);
        }
    }

    @Nullable
    public VariableKind resolve(@Nullable String name) {
        if (name == null) {
            return null;
        }
        for (Map<String, VariableKind> scope : this.scopes) {
            VariableKind found = scope.get(name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    public boolean isDeclared(@Nullable String name) {
        return resolve(name) != null;
    }

    public Set<String> getDeclaredNames() {
        Set<String> names = new TreeSet<>();
        for (Map<String, VariableKind> scope : this.scopes) {
            names.addAll(scope.keySet());
        }
        return Collections.unmodifiableSet(names);
    }

    public Map<String, String> serializeVisibleKinds() {
        Map<String, String> out = new LinkedHashMap<>();
        Iterator<Map<String, VariableKind>> it = this.scopes.descendingIterator();
        while (it.hasNext()) {
            for (Map.Entry<String, VariableKind> entry : it.next().entrySet()) {
                out.put(entry.getKey(), entry.getValue().name());
            }
        }
        return out;
    }
}
