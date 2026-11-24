package net.dndats.hackersandslashers.scripting.ast;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.FancyLogger;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a reusable parameterized action or value-returning function declared inside a {@link ScriptLibrary}.
 * Runs in an isolated local frame while inheriting the caller's event parameters and subject target.
 */
public class ScriptLibraryFunction implements HnsLibraryCallable {

    private final String name;
    private final List<ScriptParameter> parameters;
    private final Map<String, ScriptParameter> parameterIndex;
    private final ScriptEventBlock body;

    public ScriptLibraryFunction(String name, List<ScriptParameter> parameters, ScriptEventBlock body) {
        this.name = name;
        this.parameters = parameters != null ? List.copyOf(parameters) : List.of();
        Map<String, ScriptParameter> index = new LinkedHashMap<>();
        for (ScriptParameter param : this.parameters) {
            index.put(param.name(), param);
        }
        this.parameterIndex = Collections.unmodifiableMap(index);
        this.body = body != null ? body : new ScriptEventBlock();
    }

    @Override
    public String getName() {
        return this.name;
    }

    public List<ScriptParameter> getParameters() {
        return this.parameters;
    }

    public ScriptEventBlock getBody() {
        return this.body;
    }

    public boolean hasParameter(String paramName) {
        return paramName != null && this.parameterIndex.containsKey(paramName);
    }

    /**
     * Executes this library function against the caller's active context inside an isolated local scope.
     *
     * @param callerContext Active execution context from the calling event or parent library call.
     * @param ownerLibrary  Owning script library providing static variables.
     * @param namedArgs     Named argument expressions ({@code lib.fn { param = expr }}).
     * @param positionalArgs Positional argument expressions ({@code lib.fn(expr1, expr2)}).
     */
    public void execute(
            ScriptExecutionContext callerContext,
            @Nullable ScriptLibrary ownerLibrary,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    ) {
        invoke(callerContext, ownerLibrary, namedArgs, positionalArgs);
    }

    @Override
    @Nullable
    public Object invoke(
            ScriptExecutionContext callerContext,
            @Nullable ScriptLibrary ownerLibrary,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    ) {
        if (callerContext == null) {
            return null;
        }
        String libraryLabel = ownerLibrary != null ? ownerLibrary.getCallAlias() : "library";
        if (!callerContext.canDescendCallStack()) {
            FancyLogger.recordDatapackError(
                    "LIBRARY_RECURSION_LIMIT",
                    libraryLabel + "." + this.name,
                    "Library call exceeded maximum call depth (" + ScriptExecutionContext.MAX_CALL_DEPTH + ").",
                    "Check for cyclic calls between library functions."
            );
            return null;
        }

        Map<String, Object> frameLocals = new HashMap<>();
        if (ownerLibrary != null && ownerLibrary.getInitialLocalVariables() != null) {
            frameLocals.putAll(ownerLibrary.getInitialLocalVariables());
        }

        Map<String, Object> evaluatedInputs = evaluateCallerArguments(callerContext, libraryLabel, namedArgs, positionalArgs);
        Map<String, Object> libraryStatics = ownerLibrary != null ? ownerLibrary.getStaticVariables() : Collections.emptyMap();
        ScriptExecutionContext libraryFrame = callerContext.enterLibraryFrame(frameLocals, libraryStatics);

        for (ScriptParameter param : this.parameters) {
            if (evaluatedInputs.containsKey(param.name())) {
                frameLocals.put(param.name(), evaluatedInputs.get(param.name()));
            } else if (param.defaultExpression() != null) {
                frameLocals.put(param.name(), param.defaultExpression().evaluate(libraryFrame));
            } else {
                frameLocals.put(param.name(), null);
            }
        }

        this.body.execute(libraryFrame);
        return libraryFrame.isReturned() ? libraryFrame.getReturnValue() : null;
    }

    private Map<String, Object> evaluateCallerArguments(
            ScriptExecutionContext callerContext,
            String libraryLabel,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    ) {
        Map<String, Object> evaluated = new LinkedHashMap<>();

        if (positionalArgs != null && !positionalArgs.isEmpty()) {
            if (positionalArgs.size() > this.parameters.size()) {
                HackersAndSlashers.LOGGER.warn(
                        "Library call '{}.{}' received {} positional argument(s) but only declares {}. Extra arguments will be ignored.",
                        libraryLabel, this.name, positionalArgs.size(), this.parameters.size()
                );
            }
            int count = Math.min(positionalArgs.size(), this.parameters.size());
            for (int i = 0; i < count; i++) {
                ScriptParameter targetParam = this.parameters.get(i);
                ScriptExpression expr = positionalArgs.get(i);
                evaluated.put(targetParam.name(), expr != null ? expr.evaluate(callerContext) : null);
            }
        }

        if (namedArgs != null && !namedArgs.isEmpty()) {
            for (Map.Entry<String, ScriptExpression> entry : namedArgs.entrySet()) {
                String argName = entry.getKey();
                if (!this.parameterIndex.containsKey(argName)) {
                    HackersAndSlashers.LOGGER.warn(
                            "Library call '{}.{}' received unknown parameter '{}'; declared parameters: {}",
                            libraryLabel, this.name, argName, this.parameterIndex.keySet()
                    );
                    continue;
                }
                ScriptExpression expr = entry.getValue();
                evaluated.put(argName, expr != null ? expr.evaluate(callerContext) : null);
            }
        }

        return evaluated;
    }
}

