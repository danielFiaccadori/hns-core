package net.dndats.hackersandslashers.scripting.ast;

import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Polymorphic callable contract shared by HnScript-defined library functions
 * ({@link ScriptLibraryFunction}) and native Java bridge functions ({@link NativeLibraryFunction}).
 */
public interface HnsLibraryCallable {

    /**
     * Returns the exported function name within its owning {@link ScriptLibrary}.
     *
     * @return The function identifier.
     */
    String getName();

    /**
     * Invokes this library callable within the caller's execution context and returns an optional value.
     *
     * @param callerContext  Active execution context from the calling script frame.
     * @param ownerLibrary   Owning library providing metadata and static variables, if available.
     * @param namedArgs      Named argument expressions ({@code lib.fn { param = expr }}).
     * @param positionalArgs Positional argument expressions ({@code lib.fn(expr1, expr2)}).
     * @return Returned value, or {@code null} for void/action procedures.
     */
    @Nullable
    Object invoke(
            ScriptExecutionContext callerContext,
            @Nullable ScriptLibrary ownerLibrary,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    );
}
