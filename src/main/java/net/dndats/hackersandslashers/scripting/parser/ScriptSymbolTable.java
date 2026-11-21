package net.dndats.hackersandslashers.scripting.parser;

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

/**
 * Compile-time lexical symbol table tracking variable declarations and storage kinds across
 * file constants, root object state, ability/library parameters, and nested statement blocks.
 */
public final class ScriptSymbolTable {

    /**
     * Storage and mutability classification for declared HnScript variables.
     */
    public enum VariableKind {
        STATIC,
        OBJECT_LOCAL,
        PERSISTENT,
        ABILITY_PARAM,
        FRAME_LOCAL,
        LIBRARY_PARAM
    }

    private final Deque<Map<String, VariableKind>> scopes = new ArrayDeque<>();

    /**
     * Creates an empty symbol table with a single root scope.
     */
    public ScriptSymbolTable() {
        this.scopes.push(new HashMap<>());
    }

    /**
     * Builds a symbol table seeded with root declarations collected at file and object scope.
     *
     * @param staticVars     Compile-time {@code static var} declarations.
     * @param localVars      Object-scoped {@code local var} declarations.
     * @param persistentVars Object-scoped {@code persistent var} declarations.
     * @param abilityParams  Ability {@code param var} declarations.
     * @return Populated symbol table ready for compiling procedural blocks.
     */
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

    /**
     * Reconstructs a symbol table from serialized symbol-kind pairs stored inside nested combo-step metadata.
     *
     * @param kindNames Map of variable names to {@link VariableKind#name()} values.
     * @return Reconstructed symbol table.
     */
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

    /**
     * Enters a new nested block scope (e.g., {@code if}, {@code else}, {@code repeatWhile}, {@code afterTicks}, {@code at}).
     */
    public void pushScope() {
        this.scopes.push(new HashMap<>());
    }

    /**
     * Exits the innermost nested block scope while preserving the root scope.
     */
    public void popScope() {
        if (this.scopes.size() > 1) {
            this.scopes.pop();
        }
    }

    /**
     * Registers a variable declaration in the current lexical scope.
     * Fails when the variable name is already visible in the current or any enclosing scope.
     *
     * @param name Variable identifier.
     * @param kind Declared variable storage classification.
     * @return {@code true} if the declaration was accepted, or {@code false} if already declared.
     */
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

    /**
     * Registers or replaces a declaration in the root scope for declarative object/file headers.
     *
     * @param name Variable identifier.
     * @param kind Declared variable storage classification.
     */
    public void declareOrUpdateRoot(@Nullable String name, VariableKind kind) {
        if (name == null || name.isBlank() || kind == null) {
            return;
        }
        Map<String, VariableKind> root = this.scopes.peekLast();
        if (root != null) {
            root.put(name, kind);
        }
    }

    /**
     * Looks up a declared variable from innermost to outermost active scope.
     *
     * @param name Variable identifier.
     * @return The variable classification if declared, or {@code null} otherwise.
     */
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

    /**
     * Checks whether the given identifier is declared in any currently active scope.
     *
     * @param name Variable identifier.
     * @return {@code true} if declared.
     */
    public boolean isDeclared(@Nullable String name) {
        return resolve(name) != null;
    }

    /**
     * Returns an ordered snapshot of all variable names visible in the current scope hierarchy.
     *
     * @return Sorted set of declared variable identifiers.
     */
    public Set<String> getDeclaredNames() {
        Set<String> names = new TreeSet<>();
        for (Map<String, VariableKind> scope : this.scopes) {
            names.addAll(scope.keySet());
        }
        return Collections.unmodifiableSet(names);
    }

    /**
     * Exports visible variable declarations as serializable name-to-kind pairs.
     *
     * @return Ordered map of variable names to {@link VariableKind#name()} strings.
     */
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
