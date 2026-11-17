package net.dndats.hackersandslashers.scripting.ast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.events.ActionAudience;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.TickScheduler;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Common interface representing an executable procedural statement within HnS scripts.
 */
@FunctionalInterface
public interface ScriptStatement {

    /**
     * Executes this statement against the provided script context.
     *
     * @param context The active script execution context.
     */
    void execute(ScriptExecutionContext context);

    /**
     * Variable assignment statement: varName = expression
     */
    record AssignmentStatement(String variableName, ScriptExpression expression) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object evaluated = this.expression.evaluate(context);
            context.setVariable(this.variableName, evaluated);
        }
    }

    /**
     * Action call statement invoking native combat callbacks: {@code actionName [for self|all] { param = expr }}.
     */
    record ActionStatement(
            String actionName,
            Map<String, ScriptExpression> parameters,
            @Nullable ActionAudience audience
    ) implements ScriptStatement {

        public ActionStatement(String actionName, Map<String, ScriptExpression> parameters) {
            this(actionName, parameters, null);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            JsonObject paramsObj = new JsonObject();
            for (Map.Entry<String, ScriptExpression> entry : this.parameters.entrySet()) {
                JsonElement jsonVal = toJsonElement(entry.getValue().evaluate(context));
                if (jsonVal != null && !jsonVal.isJsonNull()) {
                    paramsObj.add(entry.getKey(), jsonVal);
                }
            }
            if (this.audience != null && !paramsObj.has("audience")) {
                paramsObj.addProperty("audience", this.audience.id());
            }
            CombatContext combatCtx = context.toCombatContext();
            ActionExecutor.executeAction(combatCtx, this.actionName, paramsObj);
        }

        /**
         * Recursively converts an evaluated {@link ScriptExpression} value into a {@link JsonElement}.
         * Supports primitives, lists ({@link JsonArray}), and nested parameter maps ({@link JsonObject}).
         *
         * @param value Evaluated script value.
         * @return Converted JSON element, or {@link JsonNull#INSTANCE} if null.
         */
        public static JsonElement toJsonElement(@Nullable Object value) {
            if (value == null) {
                return JsonNull.INSTANCE;
            }
            if (value instanceof JsonElement existing) {
                return existing;
            }
            if (value instanceof Number n) {
                return new JsonPrimitive(n);
            }
            if (value instanceof Boolean b) {
                return new JsonPrimitive(b);
            }
            if (value instanceof Map<?, ?> map) {
                JsonObject obj = new JsonObject();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (entry.getKey() == null) {
                        continue;
                    }
                    JsonElement child = toJsonElement(entry.getValue());
                    if (!child.isJsonNull()) {
                        obj.add(String.valueOf(entry.getKey()), child);
                    }
                }
                return obj;
            }
            if (value instanceof List<?> list) {
                JsonArray arr = new JsonArray();
                for (Object item : list) {
                    JsonElement child = toJsonElement(item);
                    if (!child.isJsonNull()) {
                        arr.add(child);
                    }
                }
                return arr;
            }
            return new JsonPrimitive(String.valueOf(value));
        }
    }

    /**
     * Target scope statement rebinding the active execution subject to a named event parameter:
     * {@code at defender { ... }}.
     */
    record TargetScopeStatement(String targetParam, List<ScriptStatement> statements) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Entity resolved = context.resolveEntity(this.targetParam);
            if (resolved == null) {
                return;
            }
            ScriptExecutionContext scoped = context.withSubject(resolved);
            if (this.statements != null) {
                for (ScriptStatement stmt : this.statements) {
                    stmt.execute(scoped);
                }
            }
        }
    }

    /**
     * Branch descriptor for 'else if' blocks.
     */
    record ElseIfBranch(ScriptExpression condition, List<ScriptStatement> statements) {}

    /**
     * Conditional branching statement: if condition { ... } else if { ... } else { ... }
     */
    record IfStatement(
            ScriptExpression condition,
            List<ScriptStatement> thenBranch,
            List<ElseIfBranch> elseIfBranches,
            List<ScriptStatement> elseBranch
    ) implements ScriptStatement {

        @Override
        public void execute(ScriptExecutionContext context) {
            if (ScriptExecutionContext.toBoolean(this.condition.evaluate(context))) {
                for (ScriptStatement stmt : this.thenBranch) {
                    stmt.execute(context);
                }
                return;
            }

            if (this.elseIfBranches != null) {
                for (ElseIfBranch branch : this.elseIfBranches) {
                    if (ScriptExecutionContext.toBoolean(branch.condition().evaluate(context))) {
                        for (ScriptStatement stmt : branch.statements()) {
                            stmt.execute(context);
                        }
                        return;
                    }
                }
            }

            if (this.elseBranch != null) {
                for (ScriptStatement stmt : this.elseBranch) {
                    stmt.execute(context);
                }
            }
        }
    }

    /**
     * Safe Repetition Structure (SRS): repeatWhile condition { ... } onEveryInteraction { ... } stopWhen condition
     */
    record SrsStatement(
            ScriptExpression repeatWhile,
            List<ScriptStatement> repeatBlock,
            List<ScriptStatement> onEveryInteraction,
            ScriptExpression stopWhen,
            int maxIterations
    ) implements ScriptStatement {

        public SrsStatement(
                ScriptExpression repeatWhile,
                List<ScriptStatement> repeatBlock,
                List<ScriptStatement> onEveryInteraction,
                ScriptExpression stopWhen
        ) {
            // .hns scripts has a safe limit blocker at 1000 interactions
            this(repeatWhile, repeatBlock, onEveryInteraction, stopWhen, 1000);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            int iteration = 0;
            while (ScriptExecutionContext.toBoolean(this.repeatWhile.evaluate(context))) {
                if (this.stopWhen != null && ScriptExecutionContext.toBoolean(this.stopWhen.evaluate(context))) {
                    break;
                }

                if (this.repeatBlock != null) {
                    for (ScriptStatement stmt : this.repeatBlock) {
                        stmt.execute(context);
                    }
                }

                if (this.onEveryInteraction != null) {
                    for (ScriptStatement stmt : this.onEveryInteraction) {
                        stmt.execute(context);
                    }
                }

                if (++iteration >= this.maxIterations) {
                    FancyLogger.recordDatapackError(
                            "SRS_MAX_ITERATIONS",
                            "SRS Safe Loop",
                            "Safe Repetition Structure hit safety limit of " + this.maxIterations + " iterations.",
                            "Check stopWhen condition logic to ensure the loop terminates cleanly."
                    );
                    break;
                }
            }
        }
    }

    /**
     * Delayed statement block scheduled to execute after a specified number of ticks: afterTicks { ticks = expr ... }
     */
    record AfterTicksStatement(ScriptExpression ticksExpression, List<ScriptStatement> statements) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object ticksVal = this.ticksExpression != null ? this.ticksExpression.evaluate(context) : 0;
            int ticks = (ticksVal instanceof Number n) ? n.intValue() : 0;
            if (ticks <= 0) {
                if (this.statements != null) {
                    for (ScriptStatement stmt : this.statements) {
                        stmt.execute(context);
                    }
                }
                return;
            }

            TickScheduler.schedule(() -> {
                if (this.statements != null) {
                    for (ScriptStatement stmt : this.statements) {
                        stmt.execute(context);
                    }
                }
            }, ticks);
        }
    }

    /**
     * Block statement wrapping a sequence of statements.
     */
    record BlockStatement(List<ScriptStatement> statements) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            if (this.statements != null) {
                for (ScriptStatement stmt : this.statements) {
                    stmt.execute(context);
                }
            }
        }
    }

    /**
     * Invocation statement calling a reusable function inside a registered {@link ScriptLibrary}:
     * {@code libraryId.functionName { param = expr }} or {@code libraryId.functionName(arg1, arg2)}.
     */
    record LibraryCallStatement(
            String libraryId,
            String functionName,
            Map<String, ScriptExpression> namedArguments,
            List<ScriptExpression> positionalArguments
    ) implements ScriptStatement {

        @Override
        public void execute(ScriptExecutionContext context) {
            ScriptLibrary library = ScriptLibraryLoader.INSTANCE.getLibrary(this.libraryId);
            if (library == null) {
                FancyLogger.recordDatapackError(
                        "LIBRARY_NOT_FOUND",
                        this.libraryId + "." + this.functionName,
                        "Referenced script library '" + this.libraryId + "' is not registered.",
                        "Ensure a library with setup.id = \"" + this.libraryId + "\" exists under data/<namespace>/libraries/."
                );
                return;
            }

            ScriptLibraryFunction fn = library.getFunction(this.functionName);
            if (fn == null) {
                FancyLogger.recordDatapackError(
                        "LIBRARY_FUNCTION_NOT_FOUND",
                        this.libraryId + "." + this.functionName,
                        "Library '" + library.getCallAlias() + "' does not declare action '" + this.functionName + "'.",
                        "Available actions: " + library.getFunctions().keySet()
                );
                return;
            }

            fn.execute(context, library, this.namedArguments, this.positionalArguments);
        }
    }
}
