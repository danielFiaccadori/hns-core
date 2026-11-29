package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.utils.helper.HnsStringHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Common interface representing an evaluatable expression within HnS scripts.
 * Produces a typed Object value (typically Double, Boolean, String, or List) against an execution context.
 */
@FunctionalInterface
public interface ScriptExpression {

    /**
     * Evaluates this expression using the provided script execution context.
     *
     * @param context The active script execution context.
     * @return The evaluated result Object (Double, Boolean, String, or List).
     */
    Object evaluate(ScriptExecutionContext context);

    /**
     * Literal constant expression representing a fixed numeric, boolean, string, or null value.
     */
    record LiteralExpression(Object value) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return this.value;
        }
    }

    /**
     * String interpolation expression concatenating literal fragments and dynamic sub-expressions
     * defined via {@code ${...}} inside string literals.
     */
    record InterpolatedStringExpression(List<ScriptExpression> parts) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            if (this.parts == null || this.parts.isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (ScriptExpression part : this.parts) {
                sb.append(HnsStringHelper.formatInterpolatedValue(part.evaluate(context)));
            }
            return sb.toString();
        }
    }

    /**
     * Array literal expression representing a list of sub-expressions [e1, e2, ...].
     */
    record ArrayExpression(List<ScriptExpression> elements) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            List<Object> list = new ArrayList<>(this.elements.size());
            for (ScriptExpression elem : this.elements) {
                list.add(elem.evaluate(context));
            }
            return list;
        }
    }

    /**
     * Key-value block / object expression representing nested structured parameters {@code { key = expr; sub { ... } }}.
     */
    record ObjectExpression(Map<String, ScriptExpression> entries) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            Map<String, Object> result = new LinkedHashMap<>(this.entries.size());
            for (Map.Entry<String, ScriptExpression> entry : this.entries.entrySet()) {
                result.put(entry.getKey(), entry.getValue().evaluate(context));
            }
            return result;
        }
    }

    /**
     * Variable reference expression resolving a named variable from the execution context.
     */
    record VariableExpression(String variableName) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return context.getVariable(this.variableName);
        }
    }

    /**
     * Cross-script {@code public} variable reference expression ({@code scriptId.varName}).
     */
    record QualifiedVariableExpression(String targetScriptId, String variableName) implements ScriptExpression {
        @Override
        @Nullable
        public Object evaluate(ScriptExecutionContext context) {
            return context.getQualifiedVariable(this.targetScriptId, this.variableName);
        }
    }

    /**
     * Event parameter reference expression resolving a read-only parameter emitted by the
     * active combat event (written as {@code event.<param>} in HnScript).
     */
    record EventParameterExpression(String parameterName) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return context.getEventParameter(this.parameterName);
        }
    }

    /**
     * Built-in math or random helper invocation expression: {@code clamp(val, min, max)}.
     */
    record BuiltinCallExpression(String functionName, List<ScriptExpression> arguments) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            List<Object> evaluated = new ArrayList<>(this.arguments.size());
            for (ScriptExpression arg : this.arguments) {
                evaluated.add(arg.evaluate(context));
            }
            return ScriptBuiltins.evaluate(this.functionName, context, evaluated);
        }
    }

    /**
     * Value-returning invocation of a {@code library} callable inside an expression:
     * {@code [optional] lib.fn(arg1, arg2)} or {@code [optional] lib.fn { param = expr }}.
     */
    record LibraryCallExpression(
            String libraryId,
            String functionName,
            Map<String, ScriptExpression> namedArguments,
            List<ScriptExpression> positionalArguments,
            boolean optional
    ) implements ScriptExpression {
        public LibraryCallExpression(
                String libraryId,
                String functionName,
                Map<String, ScriptExpression> namedArguments,
                List<ScriptExpression> positionalArguments
        ) {
            this(libraryId, functionName, namedArguments, positionalArguments, false);
        }

        @Override
        @Nullable
        public Object evaluate(ScriptExecutionContext context) {
            return ScriptStatement.invokeLibraryCallable(
                    context, this.libraryId, this.functionName, this.namedArguments, this.positionalArguments, this.optional
            );
        }
    }

    /**
     * Unary operator types.
     */
    enum UnaryOp {
        NOT,
        NEGATE
    }

    /**
     * Unary operation expression applying logical NOT or numeric negation.
     */
    record UnaryExpression(UnaryOp op, ScriptExpression target) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            Object val = this.target.evaluate(context);
            if (this.op == UnaryOp.NOT) {
                return !ScriptExecutionContext.toBoolean(val);
            } else if (this.op == UnaryOp.NEGATE) {
                return -ScriptExecutionContext.toDouble(val);
            }
            return val;
        }
    }

    /**
     * Binary operator types.
     */
    enum BinaryOp {
        ADD,
        SUBTRACT,
        MULTIPLY,
        DIVIDE,
        MODULO,
        POWER,
        EQUAL,
        NOT_EQUAL,
        LESS,
        LESS_EQUAL,
        GREATER,
        GREATER_EQUAL,
        AND,
        OR,
        COALESCE,
        PIPE
    }

    /**
     * Binary operation expression combining two operand expressions.
     */
    record BinaryExpression(ScriptExpression left, BinaryOp op, ScriptExpression right) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            // Short-circuit logical & null-coalescing operations
            if (this.op == BinaryOp.COALESCE) {
                Object leftVal = this.left.evaluate(context);
                return leftVal != null ? leftVal : this.right.evaluate(context);
            }
            if (this.op == BinaryOp.AND) {
                boolean leftVal = ScriptExecutionContext.toBoolean(this.left.evaluate(context));
                if (!leftVal) return false;
                return ScriptExecutionContext.toBoolean(this.right.evaluate(context));
            }
            if (this.op == BinaryOp.OR) {
                boolean leftVal = ScriptExecutionContext.toBoolean(this.left.evaluate(context));
                if (leftVal) return true;
                return ScriptExecutionContext.toBoolean(this.right.evaluate(context));
            }

            Object leftVal = this.left.evaluate(context);
            Object rightVal = this.right.evaluate(context);
            return apply(this.op, leftVal, rightVal);
        }

        /**
         * Applies a non-short-circuit binary operator to two evaluated operands.
         * Shared by {@link BinaryExpression} and compound assignment statements.
         */
        public static Object apply(BinaryOp op, @Nullable Object leftVal, @Nullable Object rightVal) {
            return switch (op) {
                case ADD -> {
                    if (leftVal instanceof String || rightVal instanceof String) {
                        yield String.valueOf(leftVal) + String.valueOf(rightVal);
                    }
                    yield ScriptExecutionContext.toDouble(leftVal) + ScriptExecutionContext.toDouble(rightVal);
                }
                case SUBTRACT -> ScriptExecutionContext.toDouble(leftVal) - ScriptExecutionContext.toDouble(rightVal);
                case MULTIPLY -> ScriptExecutionContext.toDouble(leftVal) * ScriptExecutionContext.toDouble(rightVal);
                case DIVIDE -> {
                    double denom = ScriptExecutionContext.toDouble(rightVal);
                    yield denom != 0.0 ? ScriptExecutionContext.toDouble(leftVal) / denom : 0.0;
                }
                case MODULO -> {
                    double denom = ScriptExecutionContext.toDouble(rightVal);
                    yield denom != 0.0 ? ScriptExecutionContext.toDouble(leftVal) % denom : 0.0;
                }
                case POWER -> Math.pow(ScriptExecutionContext.toDouble(leftVal), ScriptExecutionContext.toDouble(rightVal));
                case EQUAL -> areEqual(leftVal, rightVal);
                case NOT_EQUAL -> !areEqual(leftVal, rightVal);
                case LESS -> ScriptExecutionContext.toDouble(leftVal) < ScriptExecutionContext.toDouble(rightVal);
                case LESS_EQUAL -> ScriptExecutionContext.toDouble(leftVal) <= ScriptExecutionContext.toDouble(rightVal);
                case GREATER -> ScriptExecutionContext.toDouble(leftVal) > ScriptExecutionContext.toDouble(rightVal);
                case GREATER_EQUAL -> ScriptExecutionContext.toDouble(leftVal) >= ScriptExecutionContext.toDouble(rightVal);
                case PIPE -> {
                    String leftStr = leftVal != null ? String.valueOf(leftVal).trim() : "";
                    String rightStr = rightVal != null ? String.valueOf(rightVal).trim() : "";
                    if (leftStr.isEmpty()) yield rightStr;
                    if (rightStr.isEmpty()) yield leftStr;
                    yield leftStr + " | " + rightStr;
                }
                default -> false;
            };
        }

        /**
         * Compares two script values using HnScript loose numeric, boolean, null, and string equality semantics.
         */
        public static boolean areEqual(@Nullable Object a, @Nullable Object b) {
            if (a == null && b == null) return true;
            if (a == null || b == null) return false;
            if (a instanceof Number na && b instanceof Number nb) {
                return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
            }
            if (a instanceof Boolean ba && b instanceof Boolean bb) {
                return ba.equals(bb);
            }
            return Objects.equals(String.valueOf(a), String.valueOf(b));
        }
    }
}
