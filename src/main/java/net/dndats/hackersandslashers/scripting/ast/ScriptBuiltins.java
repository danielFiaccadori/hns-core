package net.dndats.hackersandslashers.scripting.ast;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Registry and evaluator for built-in mathematical and stochastic helper functions
 * available inside HnScript expressions.
 */
public final class ScriptBuiltins {

    /**
     * Callback evaluating a built-in HnScript function from positional arguments.
     */
    @FunctionalInterface
    public interface BuiltinImpl {
        Object invoke(List<Object> args);
    }

    /**
     * Metadata descriptor enforcing parse-time function recognition and argument-count validation.
     *
     * @param name        Function identifier in scripts.
     * @param minArgs     Minimum accepted argument count.
     * @param maxArgs     Maximum accepted argument count.
     * @param exactCounts Optional allowed arities when valid counts are non-contiguous (e.g., {@code 0} or {@code 2} for {@code random}).
     * @param deterministic {@code true} when equal constant inputs always yield equal constant outputs.
     * @param impl        Runtime function implementation.
     */
    public record BuiltinSpec(
            String name,
            int minArgs,
            int maxArgs,
            @Nullable int[] exactCounts,
            boolean deterministic,
            BuiltinImpl impl
    ) {
        /**
         * Validates whether {@code argCount} satisfies this function's signature.
         */
        public boolean acceptsArgCount(int argCount) {
            if (argCount < this.minArgs || argCount > this.maxArgs) {
                return false;
            }
            if (this.exactCounts == null) {
                return true;
            }
            for (int allowed : this.exactCounts) {
                if (allowed == argCount) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final Map<String, BuiltinSpec> REGISTRY = Map.ofEntries(
            fixed("min", 2, args -> Math.min(num(args, 0), num(args, 1))),
            fixed("max", 2, args -> Math.max(num(args, 0), num(args, 1))),
            fixed("clamp", 3, args -> {
                double val = num(args, 0);
                double lo = num(args, 1);
                double hi = num(args, 2);
                if (lo > hi) {
                    double tmp = lo;
                    lo = hi;
                    hi = tmp;
                }
                return Math.max(lo, Math.min(hi, val));
            }),
            fixed("abs", 1, args -> Math.abs(num(args, 0))),
            fixed("floor", 1, args -> Math.floor(num(args, 0))),
            fixed("ceil", 1, args -> Math.ceil(num(args, 0))),
            fixed("round", 1, args -> (double) Math.round(num(args, 0))),
            fixed("sqrt", 1, args -> {
                double v = num(args, 0);
                return v <= 0.0 ? 0.0 : Math.sqrt(v);
            }),
            fixed("sin", 1, args -> Math.sin(num(args, 0))),
            fixed("cos", 1, args -> Math.cos(num(args, 0))),
            fixed("lerp", 3, args -> {
                double a = num(args, 0);
                double b = num(args, 1);
                double t = num(args, 2);
                return a + (b - a) * t;
            }),
            Map.entry("random", new BuiltinSpec("random", 0, 2, new int[]{0, 2}, false, args -> {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                if (args.isEmpty()) {
                    return rng.nextDouble();
                }
                double lo = num(args, 0);
                double hi = num(args, 1);
                if (lo == hi) {
                    return lo;
                }
                if (lo > hi) {
                    double tmp = lo;
                    lo = hi;
                    hi = tmp;
                }
                return lo + rng.nextDouble() * (hi - lo);
            })),
            Map.entry("randomInt", new BuiltinSpec("randomInt", 2, 2, null, false, args -> {
                int lo = (int) Math.floor(num(args, 0));
                int hi = (int) Math.floor(num(args, 1));
                if (lo == hi) {
                    return (double) lo;
                }
                if (lo > hi) {
                    int tmp = lo;
                    lo = hi;
                    hi = tmp;
                }
                return (double) ThreadLocalRandom.current().nextInt(lo, hi + 1);
            })),
            Map.entry("chance", new BuiltinSpec("chance", 1, 1, null, false, args -> {
                double prob = num(args, 0);
                if (prob <= 0.0) {
                    return false;
                }
                if (prob >= 1.0) {
                    return true;
                }
                return ThreadLocalRandom.current().nextDouble() < prob;
            }))
    );

    private ScriptBuiltins() {
    }

    private static Map.Entry<String, BuiltinSpec> fixed(String name, int arity, BuiltinImpl impl) {
        return Map.entry(name, new BuiltinSpec(name, arity, arity, null, true, impl));
    }

    private static double num(List<Object> args, int idx) {
        return idx < args.size() ? ScriptExecutionContext.toDouble(args.get(idx)) : 0.0;
    }

    /**
     * Resolves a registered built-in function specification by exact identifier.
     *
     * @param name Function identifier.
     * @return Registered {@link BuiltinSpec}, or {@code null} if unknown.
     */
    @Nullable
    public static BuiltinSpec getSpec(@Nullable String name) {
        return name != null ? REGISTRY.get(name) : null;
    }

    /**
     * Checks whether a built-in function identifier exists.
     */
    public static boolean isBuiltin(@Nullable String name) {
        return getSpec(name) != null;
    }

    /**
     * Evaluates a built-in function against already evaluated argument values.
     *
     * @param name Registered built-in name.
     * @param args Evaluated positional arguments.
     * @return Result value ({@code Double} or {@code Boolean}).
     */
    public static Object evaluate(String name, List<Object> args) {
        BuiltinSpec spec = REGISTRY.get(name);
        if (spec == null) {
            return 0.0;
        }
        return spec.impl().invoke(args);
    }
}

