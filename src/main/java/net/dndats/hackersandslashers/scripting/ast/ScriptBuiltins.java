package net.dndats.hackersandslashers.scripting.ast;

import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Registry and evaluator for built-in mathematical, introspection, and resource helper functions
 * available inside HnScript expressions.
 */
public final class ScriptBuiltins {

    /**
     * Callback evaluating a built-in HnScript function from execution context and positional arguments.
     */
    @FunctionalInterface
    public interface BuiltinImpl {
        Object invoke(@Nullable ScriptExecutionContext context, List<Object> args);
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
            Map.entry("random", new BuiltinSpec("random", 0, 2, new int[]{0, 2}, false, (ctx, args) -> {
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
            Map.entry("randomInt", new BuiltinSpec("randomInt", 2, 2, null, false, (ctx, args) -> {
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
            Map.entry("chance", new BuiltinSpec("chance", 1, 1, null, false, (ctx, args) -> {
                double prob = num(args, 0);
                if (prob <= 0.0) {
                    return false;
                }
                if (prob >= 1.0) {
                    return true;
                }
                return ThreadLocalRandom.current().nextDouble() < prob;
            })),
            Map.entry("modLoaded", new BuiltinSpec("modLoaded", 1, 1, null, false, (ctx, args) -> {
                String modId = str(args, 0);
                if (modId == null || modId.isBlank()) {
                    return false;
                }
                try {
                    ModList list = ModList.get();
                    return list != null && list.isLoaded(modId.trim());
                } catch (Throwable ignored) {
                    return false;
                }
            })),
            Map.entry("hasLibrary", new BuiltinSpec("hasLibrary", 1, 1, null, false, (ctx, args) -> {
                String libId = str(args, 0);
                return libId != null && ScriptLibraryLoader.INSTANCE.getLibrary(libId) != null;
            })),
            Map.entry("hasFunction", new BuiltinSpec("hasFunction", 1, 1, null, false, (ctx, args) -> {
                String qualified = str(args, 0);
                if (qualified == null || qualified.isBlank()) {
                    return false;
                }
                int dotIdx = qualified.lastIndexOf('.');
                if (dotIdx <= 0 || dotIdx >= qualified.length() - 1) {
                    return false;
                }
                String libId = qualified.substring(0, dotIdx).trim();
                String fnName = qualified.substring(dotIdx + 1).trim();
                ScriptLibrary lib = ScriptLibraryLoader.INSTANCE.getLibrary(libId);
                return lib != null && lib.getCallable(fnName) != null;
            })),
            Map.entry("hasAbility", new BuiltinSpec("hasAbility", 1, 1, null, false, (ctx, args) -> {
                String abilityId = str(args, 0);
                return abilityId != null && AbilityLoader.INSTANCE.getAbility(abilityId) != null;
            })),
            Map.entry("hasResource", new BuiltinSpec("hasResource", 1, 1, null, false, (ctx, args) ->
                    CombatResourceRegistry.hasAvailableResource(str(args, 0)))),
            Map.entry("resource", new BuiltinSpec("resource", 1, 1, null, false, (ctx, args) ->
                    CombatResourceHelper.getCurrent(resolveLiving(ctx), str(args, 0)))),
            Map.entry("resourceMax", new BuiltinSpec("resourceMax", 1, 1, null, false, (ctx, args) ->
                    CombatResourceHelper.getMax(resolveLiving(ctx), str(args, 0)))),
            Map.entry("resourcePct", new BuiltinSpec("resourcePct", 1, 1, null, false, (ctx, args) ->
                    CombatResourceHelper.getPercent(resolveLiving(ctx), str(args, 0))))
    );

    private ScriptBuiltins() {
    }

    private static Map.Entry<String, BuiltinSpec> fixed(String name, int arity, Function<List<Object>, Object> impl) {
        return Map.entry(name, new BuiltinSpec(name, arity, arity, null, true, (ctx, args) -> impl.apply(args)));
    }

    @Nullable
    private static LivingEntity resolveLiving(@Nullable ScriptExecutionContext context) {
        if (context == null) {
            return null;
        }
        Entity entity = context.toCombatContext().activeEntity();
        return entity instanceof LivingEntity living ? living : null;
    }

    private static double num(List<Object> args, int idx) {
        return idx < args.size() ? ScriptExecutionContext.toDouble(args.get(idx)) : 0.0;
    }

    @Nullable
    private static String str(List<Object> args, int idx) {
        if (idx >= args.size() || args.get(idx) == null) {
            return null;
        }
        return String.valueOf(args.get(idx));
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
        return evaluate(name, null, args);
    }

    /**
     * Evaluates a built-in function against an active {@link ScriptExecutionContext} and argument values.
     *
     * @param name    Registered built-in name.
     * @param context Execution context for actor/entity-aware built-ins (may be {@code null}).
     * @param args    Evaluated positional arguments.
     * @return Result value.
     */
    public static Object evaluate(String name, @Nullable ScriptExecutionContext context, List<Object> args) {
        BuiltinSpec spec = REGISTRY.get(name);
        if (spec == null) {
            return 0.0;
        }
        return spec.impl().invoke(context, args);
    }
}

