package net.dndats.hnscript.scripting.ast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.execution.HnsClientSchedulerBridge;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.SimpleHnsContext;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.TickScheduler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
     * Executes a list of child statements while honoring early {@code return} signals.
     *
     * @param statements Statements to run sequentially.
     * @param context    Active script execution context.
     */
    static void executeBlockStatements(@Nullable List<ScriptStatement> statements, ScriptExecutionContext context) {
        if (statements == null || context == null) {
            return;
        }
        for (ScriptStatement stmt : statements) {
            if (context.isReturned()) {
                break;
            }
            stmt.execute(context);
        }
    }

    /**
     * Block-scoped local variable declaration statement: {@code local var name = expression} or {@code var name = expression}.
     * Binds strictly to the current execution frame without persisting to entity or ItemStack storage.
     */
    record FrameLocalDeclarationStatement(String variableName, ScriptExpression expression) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object evaluated = this.expression.evaluate(context);
            context.declareFrameVariable(this.variableName, evaluated);
        }
    }

    /**
     * Variable assignment statement: {@code varName = expression}.
     */
    record AssignmentStatement(String variableName, ScriptExpression expression) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object evaluated = this.expression.evaluate(context);
            context.setVariable(this.variableName, evaluated);
        }
    }

    /**
     * Compound assignment statement: {@code varName += expression}, {@code -=}, {@code *=}, {@code /=}, or {@code %=}.
     */
    record CompoundAssignmentStatement(
            String variableName,
            ScriptExpression.BinaryOp operator,
            ScriptExpression expression
    ) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object current = context.getVariable(this.variableName);
            Object rhs = this.expression.evaluate(context);
            Object updated = ScriptExpression.BinaryExpression.apply(this.operator, current, rhs);
            context.setVariable(this.variableName, updated);
        }
    }

    /**
     * Cross-script {@code public} variable assignment statement ({@code scriptId.varName = expression}).
     */
    record QualifiedAssignmentStatement(
            String targetScriptId,
            String variableName,
            ScriptExpression expression
    ) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object evaluated = this.expression.evaluate(context);
            context.setQualifiedVariable(this.targetScriptId, this.variableName, evaluated);
        }
    }

    /**
     * Cross-script {@code public} variable compound assignment statement ({@code scriptId.varName += expression}, etc.).
     */
    record QualifiedCompoundAssignmentStatement(
            String targetScriptId,
            String variableName,
            ScriptExpression.BinaryOp operator,
            ScriptExpression expression
    ) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object current = context.getQualifiedVariable(this.targetScriptId, this.variableName);
            Object rhs = this.expression.evaluate(context);
            Object updated = ScriptExpression.BinaryExpression.apply(this.operator, current, rhs);
            context.setQualifiedVariable(this.targetScriptId, this.variableName, updated);
        }
    }

    /**
     * Early return statement terminating execution of the active event block or library function frame,
     * optionally returning an evaluated value from a library {@code func}.
     */
    record ReturnStatement(@Nullable ScriptExpression valueExpression) implements ScriptStatement {
        public ReturnStatement() {
            this(null);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            Object value = this.valueExpression != null ? this.valueExpression.evaluate(context) : null;
            context.requestReturn(value);
        }
    }

    /**
     * Action call statement invoking native combat callbacks: {@code actionName [for self|all] { param = expr }}.
     * Performs compile-time constant folding into an immutable {@link ActionParams} when all argument expressions are constant.
     */
    final class ActionStatement implements ScriptStatement {

        private final String actionName;
        private Map<String, ScriptExpression> parameters;
        @Nullable
        private final ActionAudience audience;
        private final boolean optional;
        @Nullable
        private ActionParams cachedConstantParams;

        public ActionStatement(String actionName, Map<String, ScriptExpression> parameters) {
            this(actionName, parameters, null, false);
        }

        public ActionStatement(
                String actionName,
                Map<String, ScriptExpression> parameters,
                @Nullable ActionAudience audience
        ) {
            this(actionName, parameters, audience, false);
        }

        public ActionStatement(
                String actionName,
                Map<String, ScriptExpression> parameters,
                @Nullable ActionAudience audience,
                boolean optional
        ) {
            this.actionName = actionName;
            this.parameters = parameters != null ? Collections.unmodifiableMap(parameters) : Collections.emptyMap();
            this.audience = audience;
            this.optional = optional;
            this.cachedConstantParams = tryFoldConstantParams(this.parameters, audience);
        }

        public String actionName() {
            return this.actionName;
        }

        public Map<String, ScriptExpression> parameters() {
            return this.parameters;
        }

        /**
         * Replaces this action's parameter expressions (e.g., after resolving script-relative asset paths)
         * and refreshes the constant-folded {@link ActionParams} cache.
         */
        public void replaceParameters(@Nullable Map<String, ScriptExpression> updatedParams) {
            this.parameters = updatedParams != null ? Collections.unmodifiableMap(updatedParams) : Collections.emptyMap();
            this.cachedConstantParams = tryFoldConstantParams(this.parameters, this.audience);
        }

        @Nullable
        public ActionAudience audience() {
            return this.audience;
        }

        public boolean isOptional() {
            return this.optional;
        }

        /**
         * Returns whether all parameter expressions were folded into an immutable constant {@link ActionParams} at parse time.
         */
        public boolean hasConstantParams() {
            return this.cachedConstantParams != null;
        }

        /**
         * Resolves effective {@link ActionParams} for execution, returning the pre-folded cache with zero allocations
         * when all parameter expressions are constant.
         *
         * @param context Active script execution context.
         * @return Evaluated {@link ActionParams}.
         */
        public ActionParams evaluateParams(ScriptExecutionContext context) {
            if (this.cachedConstantParams != null) {
                return this.cachedConstantParams;
            }
            Map<String, Object> evaluated = new LinkedHashMap<>(this.parameters.size() + (this.audience != null ? 1 : 0));
            for (Map.Entry<String, ScriptExpression> entry : this.parameters.entrySet()) {
                Object val = entry.getValue().evaluate(context);
                if (val != null) {
                    evaluated.put(entry.getKey(), val);
                }
            }
            if (this.audience != null && !evaluated.containsKey("audience")) {
                evaluated.put("audience", this.audience.id());
            }
            return ActionParams.of(evaluated);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            if (this.optional && !ScriptActionRegistry.isRegistered(this.actionName)) {
                return;
            }
            HnsActionContext combatCtx = context.toActionContext();
            ActionParams params = evaluateParams(context);
            ScriptActionRegistry.executeAction(combatCtx, this.actionName, params);
        }

        @Nullable
        private static ActionParams tryFoldConstantParams(
                Map<String, ScriptExpression> parameters,
                @Nullable ActionAudience audience
        ) {
            for (ScriptExpression expr : parameters.values()) {
                if (!isConstantExpression(expr)) {
                    return null;
                }
            }
            if (parameters.isEmpty() && audience == null) {
                return ActionParams.EMPTY;
            }
            ScriptExecutionContext dummyCtx = new ScriptExecutionContext(null, null, null, null);
            Map<String, Object> folded = new LinkedHashMap<>(parameters.size() + (audience != null ? 1 : 0));
            for (Map.Entry<String, ScriptExpression> entry : parameters.entrySet()) {
                Object val = entry.getValue().evaluate(dummyCtx);
                if (val != null) {
                    folded.put(entry.getKey(), val);
                }
            }
            if (audience != null && !folded.containsKey("audience")) {
                folded.put("audience", audience.id());
            }
            return ActionParams.of(folded);
        }

        private static boolean isConstantExpression(@Nullable ScriptExpression expr) {
            if (expr instanceof ScriptExpression.LiteralExpression) {
                return true;
            }
            if (expr instanceof ScriptExpression.ArrayExpression arr) {
                for (ScriptExpression elem : arr.elements()) {
                    if (!isConstantExpression(elem)) {
                        return false;
                    }
                }
                return true;
            }
            if (expr instanceof ScriptExpression.ObjectExpression obj) {
                for (ScriptExpression val : obj.entries().values()) {
                    if (!isConstantExpression(val)) {
                        return false;
                    }
                }
                return true;
            }
            if (expr instanceof ScriptExpression.InterpolatedStringExpression interp) {
                for (ScriptExpression part : interp.parts()) {
                    if (!isConstantExpression(part)) {
                        return false;
                    }
                }
                return true;
            }
            if (expr instanceof ScriptExpression.UnaryExpression unary) {
                return isConstantExpression(unary.target());
            }
            if (expr instanceof ScriptExpression.BinaryExpression binary) {
                return isConstantExpression(binary.left()) && isConstantExpression(binary.right());
            }
            if (expr instanceof ScriptExpression.BuiltinCallExpression call) {
                ScriptBuiltins.BuiltinSpec spec = ScriptBuiltins.getSpec(call.functionName());
                if (spec == null || !spec.deterministic()) {
                    return false;
                }
                for (ScriptExpression arg : call.arguments()) {
                    if (!isConstantExpression(arg)) {
                        return false;
                    }
                }
                return true;
            }
            return false;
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

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ActionStatement other)) return false;
            return Objects.equals(this.actionName, other.actionName)
                    && Objects.equals(this.parameters, other.parameters)
                    && this.audience == other.audience;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.actionName, this.parameters, this.audience);
        }

        @Override
        public String toString() {
            return "ActionStatement[actionName=" + this.actionName
                    + ", parameters=" + this.parameters
                    + ", audience=" + this.audience + "]";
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
            ScriptExecutionContext scopedContext = context.withSubject(resolved);
            try {
                executeBlockStatements(this.statements, scopedContext);
            } finally {
                if (scopedContext != context) {
                    scopedContext.flushPersistentVariables();
                }
            }
        }
    }

    /**
     * Spatial target selection filter used by AoE scope blocks ({@code at entitiesInRadius(...)},
     * {@code at hostilesInRadius(...)}, {@code at alliesInRadius(...)}).
     */
    enum SpatialFilter {
        ALL_LIVING,
        HOSTILES,
        ALLIES
    }

    /**
     * Spatial AoE scope statement iterating over living entities within a spherical radius of the active anchor entity,
     * always excluding the origin entity itself.
     */
    record SpatialScopeStatement(
            SpatialFilter filter,
            ScriptExpression radiusExpression,
            List<ScriptStatement> statements
    ) implements ScriptStatement {

        @Override
        public void execute(ScriptExecutionContext context) {
            Entity origin = context.subject() != null
                    ? context.subject()
                    : (context.player() != null ? context.player() : context.target());
            Level level = context.level() != null ? context.level() : (origin != null ? origin.level() : null);
            double radius = Math.max(0.0, ScriptExecutionContext.toDouble(this.radiusExpression.evaluate(context)));
            if (origin == null || level == null || radius <= 0.0) {
                return;
            }

            double maxDistSq = radius * radius;
            AABB bounds = origin.getBoundingBox().inflate(radius);
            List<LivingEntity> candidates = level.getEntitiesOfClass(
                    LivingEntity.class,
                    bounds,
                    candidate -> matchesFilter(origin, candidate, maxDistSq, this.filter)
            );

            for (LivingEntity candidate : candidates) {
                if (context.isReturned()) {
                    break;
                }
                ScriptExecutionContext scopedContext = context.withSubject(candidate);
                try {
                    executeBlockStatements(this.statements, scopedContext);
                } finally {
                    if (scopedContext != context) {
                        scopedContext.flushPersistentVariables();
                    }
                }
            }
        }

        private static boolean matchesFilter(
                Entity origin,
                LivingEntity candidate,
                double maxDistSq,
                SpatialFilter filter
        ) {
            if (candidate == null || candidate == origin || !candidate.isAlive() || candidate.isRemoved()) {
                return false;
            }
            if (candidate instanceof Player player && player.isSpectator()) {
                return false;
            }
            if (candidate.distanceToSqr(origin) > maxDistSq) {
                return false;
            }

            return switch (filter) {
                case ALL_LIVING -> true;
                case ALLIES -> isAllied(origin, candidate);
                case HOSTILES -> isHostile(origin, candidate);
            };
        }

        private static boolean isAllied(Entity origin, LivingEntity candidate) {
            if (origin.isAlliedTo(candidate) || candidate.isAlliedTo(origin)) {
                return true;
            }
            if (candidate instanceof TamableAnimal tamable && origin instanceof LivingEntity owner && tamable.isOwnedBy(owner)) {
                return true;
            }
            return origin instanceof Mob mob && ((mob instanceof TamableAnimal tame && tame.isOwnedBy(candidate)) || mob.isAlliedTo(candidate));
        }

        private static boolean isHostile(Entity origin, LivingEntity candidate) {
            if (isAllied(origin, candidate)) {
                return false;
            }
            if (candidate instanceof Enemy) {
                return true;
            }
            if (candidate instanceof Mob mob && mob.getTarget() == origin) {
                return true;
            }
            return candidate instanceof Player targetPlayer
                    && origin instanceof Player
                    && !targetPlayer.isCreative();
        }
    }

    /**
     * Branch descriptor for {@code else if} blocks.
     */
    record ElseIfBranch(ScriptExpression condition, List<ScriptStatement> statements) {}

    /**
     * Conditional branching statement: {@code if condition { ... } else if { ... } else { ... }}.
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
                executeBlockStatements(this.thenBranch, context);
                return;
            }

            if (this.elseIfBranches != null) {
                for (ElseIfBranch branch : this.elseIfBranches) {
                    if (ScriptExecutionContext.toBoolean(branch.condition().evaluate(context))) {
                        executeBlockStatements(branch.statements(), context);
                        return;
                    }
                }
            }

            if (this.elseBranch != null) {
                executeBlockStatements(this.elseBranch, context);
            }
        }
    }

    /**
     * Single case arm inside a {@link SwitchStatement} matching one or more candidate expressions.
     */
    record SwitchCase(List<ScriptExpression> matchExpressions, List<ScriptStatement> statements) {}

    /**
     * Multi-branch selector statement: {@code switch expr { "A", "B" { ... } default { ... } }}
     * with no implicit fall-through.
     */
    record SwitchStatement(
            ScriptExpression selector,
            List<SwitchCase> cases,
            @Nullable List<ScriptStatement> defaultBranch
    ) implements ScriptStatement {

        @Override
        public void execute(ScriptExecutionContext context) {
            Object selectorVal = this.selector.evaluate(context);
            if (this.cases != null) {
                for (SwitchCase arm : this.cases) {
                    for (ScriptExpression candidateExpr : arm.matchExpressions()) {
                        Object candidateVal = candidateExpr.evaluate(context);
                        if (ScriptExpression.BinaryExpression.areEqual(selectorVal, candidateVal)) {
                            executeBlockStatements(arm.statements(), context);
                            return;
                        }
                    }
                }
            }
            if (this.defaultBranch != null) {
                executeBlockStatements(this.defaultBranch, context);
            }
        }
    }

    /**
     * Safe Repetition Structure (SRS): {@code repeatWhile condition { ... } onEveryInteraction { ... } stopWhen condition}.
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
            // .hns scripts enforce a hard loop safety ceiling at 1000 iterations
            this(repeatWhile, repeatBlock, onEveryInteraction, stopWhen, 1000);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            int iteration = 0;
            while (!context.isReturned() && ScriptExecutionContext.toBoolean(this.repeatWhile.evaluate(context))) {
                if (this.stopWhen != null && ScriptExecutionContext.toBoolean(this.stopWhen.evaluate(context))) {
                    break;
                }

                executeBlockStatements(this.repeatBlock, context);
                if (context.isReturned()) {
                    break;
                }

                executeBlockStatements(this.onEveryInteraction, context);
                if (context.isReturned()) {
                    break;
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
     * Delayed statement block scheduled to execute after a specified number of ticks: {@code afterTicks { ticks = expr ... }}.
     * Routes to {@link ClientScriptActionBridge} when running client-side or {@link TickScheduler} on the server,
     * and aborts execution if the owning player or scoped subject died or changed dimensions before firing.
     */
    record AfterTicksStatement(ScriptExpression ticksExpression, List<ScriptStatement> statements) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            Object ticksVal = this.ticksExpression != null ? this.ticksExpression.evaluate(context) : 0;
            int ticks = (ticksVal instanceof Number n) ? n.intValue() : 0;
            if (ticks <= 0) {
                executeIfAlive(context);
                return;
            }

            Runnable delayedTask = () -> executeIfAlive(context);
            if (context.level() != null && context.level().isClientSide()) {
                HnsClientSchedulerBridge.scheduleClientTicks(delayedTask, ticks);
                return;
            }
            TickScheduler.schedule(delayedTask, ticks);
        }

        private void executeIfAlive(ScriptExecutionContext context) {
            if (!isContextLifecycleValid(context)) {
                return;
            }
            try {
                executeBlockStatements(this.statements, context);
            } finally {
                context.flushPersistentVariables();
            }
        }

        private static boolean isContextLifecycleValid(ScriptExecutionContext context) {
            if (context == null) {
                return false;
            }
            if (context.player() != null) {
                if (!context.player().isAlive() || context.player().isRemoved()) {
                    return false;
                }
                if (context.level() != null && context.player().level() != context.level()) {
                    return false;
                }
            }
            if (context.subject() != null && (!context.subject().isAlive() || context.subject().isRemoved())) {
                return false;
            }
            return true;
        }
    }

    /**
     * Block statement wrapping a sequence of statements.
     */
    record BlockStatement(List<ScriptStatement> statements) implements ScriptStatement {
        @Override
        public void execute(ScriptExecutionContext context) {
            executeBlockStatements(this.statements, context);
        }
    }

    /**
     * Shared library invocation helper used by both {@link LibraryCallStatement}
     * and {@link ScriptExpression.LibraryCallExpression}.
     *
     * @return The invoked function's return value, or {@code null}.
     */
    @Nullable
    public static Object invokeLibraryCallable(
            ScriptExecutionContext context,
            String libraryId,
            String functionName,
            @Nullable Map<String, ScriptExpression> namedArguments,
            @Nullable List<ScriptExpression> positionalArguments,
            boolean optional
    ) {
        ScriptLibrary library = ScriptLibraryLoader.INSTANCE.getLibrary(libraryId);
        if (library == null) {
            if (!optional) {
                FancyLogger.recordDatapackError(
                        "LIBRARY_NOT_FOUND",
                        libraryId + "." + functionName,
                        "Referenced script library '" + libraryId + "' is not registered.",
                        "Ensure a Java @HnsLibrary(\"" + libraryId + "\") class is registered."
                );
            }
            return null;
        }

        HnsLibraryCallable callable = library.getCallable(functionName);
        if (callable == null) {
            if (!optional) {
                FancyLogger.recordDatapackError(
                        "LIBRARY_FUNCTION_NOT_FOUND",
                        libraryId + "." + functionName,
                        "Library '" + library.getCallAlias() + "' does not declare action '" + functionName + "'.",
                        "Available actions: " + library.getCallables().keySet()
                );
            }
            return null;
        }

        return callable.invoke(context, library, namedArguments, positionalArguments);
    }

    /**
     * Invocation statement calling a reusable function inside a registered {@link ScriptLibrary}:
     * {@code [optional] libraryId.functionName { param = expr }} or {@code [optional] libraryId.functionName(arg1, arg2)}.
     */
    record LibraryCallStatement(
            String libraryId,
            String functionName,
            Map<String, ScriptExpression> namedArguments,
            List<ScriptExpression> positionalArguments,
            boolean optional
    ) implements ScriptStatement {

        public LibraryCallStatement(
                String libraryId,
                String functionName,
                Map<String, ScriptExpression> namedArguments,
                List<ScriptExpression> positionalArguments
        ) {
            this(libraryId, functionName, namedArguments, positionalArguments, false);
        }

        @Override
        public void execute(ScriptExecutionContext context) {
            invokeLibraryCallable(context, this.libraryId, this.functionName, this.namedArguments, this.positionalArguments, this.optional);
        }
    }
}
