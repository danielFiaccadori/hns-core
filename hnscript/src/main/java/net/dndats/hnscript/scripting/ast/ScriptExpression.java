package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.utils.helper.HnsStringHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@FunctionalInterface
public interface ScriptExpression {

    Object evaluate(ScriptExecutionContext context);

    record LiteralExpression(Object value) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return this.value;
        }
    }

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

    record VariableExpression(String variableName) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return context.getVariable(this.variableName);
        }
    }

    record QualifiedVariableExpression(String targetScriptId, String variableName) implements ScriptExpression {
        @Override
        @Nullable
        public Object evaluate(ScriptExecutionContext context) {
            return context.getQualifiedVariable(this.targetScriptId, this.variableName);
        }
    }

    record EventParameterExpression(String parameterName) implements ScriptExpression {
        @Override
        public Object evaluate(ScriptExecutionContext context) {
            return context.getEventParameter(this.parameterName);
        }
    }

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

    enum UnaryOp {
        NOT,
        NEGATE
    }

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
