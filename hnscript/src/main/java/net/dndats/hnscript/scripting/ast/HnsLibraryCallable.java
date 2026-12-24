package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public interface HnsLibraryCallable {

    String getName();

    @Nullable
    Object invoke(
            ScriptExecutionContext callerContext,
            @Nullable ScriptLibrary ownerLibrary,
            @Nullable Map<String, ScriptExpression> namedArgs,
            @Nullable List<ScriptExpression> positionalArgs
    );
}
