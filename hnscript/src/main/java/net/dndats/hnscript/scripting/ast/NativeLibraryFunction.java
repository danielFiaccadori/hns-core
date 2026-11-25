package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Native Java implementation of {@link HnsLibraryCallable} allowing mods and internal adapters
 * to expose typed callbacks into a {@link ScriptLibrary} using standard JDK interfaces.
 */
public class NativeLibraryFunction implements HnsLibraryCallable {

    private final String name;
    private final List<String> positionalParameterNames;
    private final Function<Map<String, Object>, Object> callback;

    public NativeLibraryFunction(String name, Function<Map<String, Object>, Object> callback) {
        this(name, List.of(), callback);
    }

    public NativeLibraryFunction(
            String name,
            @Nullable List<String> positionalParameterNames,
            Function<Map<String, Object>, Object> callback
    ) {
        this.name = Objects.requireNonNull(name, "Function name cannot be null");
        this.positionalParameterNames = positionalParameterNames != null
                ? List.copyOf(positionalParameterNames)
                : List.of();
        this.callback = Objects.requireNonNull(callback, "Native callback cannot be null");
    }

    @Override
    public String getName() {
        return this.name;
    }

    public List<String> getPositionalParameterNames() {
        return this.positionalParameterNames;
    }

    @Override
    @Nullable
    public Object invoke(
            ScriptExecutionContext callerContext,
            @Nullable ScriptLibrary ownerLibrary,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    ) {
        String libraryLabel = ownerLibrary != null ? ownerLibrary.getCallAlias() : "native_library";
        Map<String, Object> callPayload = new LinkedHashMap<>();
        Set<String> explicitKeys = new LinkedHashSet<>();

        if (callerContext != null) {
            Entity subject = callerContext.subject() != null ? callerContext.subject() : callerContext.player();
            callPayload.put("actor", callerContext.player());
            callPayload.put("target", callerContext.target());
            callPayload.put("subject", subject);
            callPayload.put("level", callerContext.level());
            callPayload.put("event", callerContext.eventParameters());
            callPayload.put("__context", callerContext);
        } else {
            callPayload.put("event", Collections.emptyMap());
        }

        List<Object> evaluatedPositional = new ArrayList<>();
        if (positionalArgs != null && !positionalArgs.isEmpty() && callerContext != null) {
            for (int i = 0; i < positionalArgs.size(); i++) {
                ScriptExpression expr = positionalArgs.get(i);
                Object val = expr != null ? expr.evaluate(callerContext) : null;
                evaluatedPositional.add(val);
                if (i < this.positionalParameterNames.size()) {
                    String paramName = this.positionalParameterNames.get(i);
                    callPayload.put(paramName, val);
                    explicitKeys.add(paramName);
                }
            }
        }
        callPayload.put("args", Collections.unmodifiableList(evaluatedPositional));

        if (namedArgs != null && !namedArgs.isEmpty() && callerContext != null) {
            for (Map.Entry<String, ScriptExpression> entry : namedArgs.entrySet()) {
                ScriptExpression expr = entry.getValue();
                callPayload.put(entry.getKey(), expr != null ? expr.evaluate(callerContext) : null);
                explicitKeys.add(entry.getKey());
            }
        }
        callPayload.put("__explicitKeys", Collections.unmodifiableSet(explicitKeys));

        try {
            return this.callback.apply(Collections.unmodifiableMap(callPayload));
        } catch (Exception e) {
            FancyLogger.recordDatapackError(
                    "NATIVE_LIBRARY_ERROR",
                    libraryLabel + "." + this.name,
                    "Native function threw an exception: " + e.getMessage(),
                    "Check external mod bridge handler types and parameters."
            );
            return null;
        }
    }
}
