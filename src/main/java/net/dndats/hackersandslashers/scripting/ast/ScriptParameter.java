package net.dndats.hackersandslashers.scripting.ast;

import org.jetbrains.annotations.Nullable;

/**
 * Declares an input parameter ({@code param var name [= defaultExpr]}) inside a
 * {@code library} action/function, along with its optional default expression.
 */
public record ScriptParameter(String name, @Nullable ScriptExpression defaultExpression) {
}

