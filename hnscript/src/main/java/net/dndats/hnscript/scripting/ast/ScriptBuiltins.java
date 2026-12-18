package net.dndats.hnscript.scripting.ast;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hnscript.scripting.script_classes.ScriptLibrary;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Registry and evaluator for built-in mathematical and runtime introspection functions
 * available inside HnScript expressions. Host mods may extend this registry during bootstrap.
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
     * @param name          Function identifier in scripts.
     * @param minArgs       Minimum accepted argument count.
     * @param maxArgs       Maximum accepted argument count.
     * @param exactCounts   Optional allowed arities when valid counts are non-contiguous.
     * @param deterministic {@code true} when equal constant inputs always yield equal constant outputs.
     * @param impl          Runtime function implementation.
     */
    public record BuiltinSpec(
            String name,
            int minArgs,
            int maxArgs,
            @Nullable int[] exactCounts,
            boolean deterministic,
            BuiltinImpl impl,
            List<String> paramNames
    ) {
        public BuiltinSpec(
                String name,
                int minArgs,
                int maxArgs,
                @Nullable int[] exactCounts,
                boolean deterministic,
                BuiltinImpl impl
        ) {
            this(name, minArgs, maxArgs, exactCounts, deterministic, impl, List.of());
        }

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

    private static final Map<String, BuiltinSpec> REGISTRY = new ConcurrentHashMap<>();

    static {
        registerCoreBuiltins();
    }

    private ScriptBuiltins() {
    }

    private static void registerCoreBuiltins() {
        registerBuiltin(fixed("min", 2, List.of("a", "b"), args -> Math.min(num(args, 0), num(args, 1))));
        registerBuiltin(fixed("max", 2, List.of("a", "b"), args -> Math.max(num(args, 0), num(args, 1))));
        registerBuiltin(fixed("clamp", 3, List.of("value", "min", "max"), args -> {
            double val = num(args, 0);
            double lo = num(args, 1);
            double hi = num(args, 2);
            if (lo > hi) {
                double tmp = lo;
                lo = hi;
                hi = tmp;
            }
            return Math.max(lo, Math.min(hi, val));
        }));
        registerBuiltin(fixed("abs", 1, List.of("value"), args -> Math.abs(num(args, 0))));
        registerBuiltin(fixed("floor", 1, List.of("value"), args -> Math.floor(num(args, 0))));
        registerBuiltin(fixed("ceil", 1, List.of("value"), args -> Math.ceil(num(args, 0))));
        registerBuiltin(fixed("round", 1, List.of("value"), args -> (double) Math.round(num(args, 0))));
        registerBuiltin(fixed("sqrt", 1, List.of("value"), args -> {
            double v = num(args, 0);
            return v <= 0.0 ? 0.0 : Math.sqrt(v);
        }));
        registerBuiltin(fixed("sin", 1, List.of("angleRad"), args -> Math.sin(num(args, 0))));
        registerBuiltin(fixed("cos", 1, List.of("angleRad"), args -> Math.cos(num(args, 0))));
        registerBuiltin(fixed("lerp", 3, List.of("a", "b", "t"), args -> {
            double a = num(args, 0);
            double b = num(args, 1);
            double t = num(args, 2);
            return a + (b - a) * t;
        }));
        registerBuiltin(new BuiltinSpec("random", 0, 2, new int[]{0, 2}, false, (ctx, args) -> {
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
        }, List.of("min", "max")));
        registerBuiltin(new BuiltinSpec("randomInt", 2, 2, null, false, (ctx, args) -> {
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
        }, List.of("min", "max")));
        registerBuiltin(new BuiltinSpec("chance", 1, 1, null, false, (ctx, args) -> {
            double prob = num(args, 0);
            if (prob <= 0.0) {
                return false;
            }
            if (prob >= 1.0) {
                return true;
            }
            return ThreadLocalRandom.current().nextDouble() < prob;
        }, List.of("probability")));
        registerBuiltin(new BuiltinSpec("modLoaded", 1, 1, null, false, (ctx, args) -> {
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
        }, List.of("modId")));
        registerBuiltin(new BuiltinSpec("hasLibrary", 1, 1, null, false, (ctx, args) -> {
            String libId = str(args, 0);
            return libId != null && ScriptLibraryLoader.INSTANCE.getLibrary(libId) != null;
        }, List.of("libraryId")));
        registerBuiltin(new BuiltinSpec("hasFunction", 1, 1, null, false, (ctx, args) -> {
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
        }, List.of("qualifiedName")));
    }

    /**
     * Registers or replaces a built-in HnScript expression function.
     */
    public static void registerBuiltin(BuiltinSpec spec) {
        if (spec != null && spec.name() != null && !spec.name().isBlank()) {
            REGISTRY.put(spec.name(), spec);
        }
    }

    private static BuiltinSpec fixed(String name, int arity, List<String> paramNames, Function<List<Object>, Object> impl) {
        return new BuiltinSpec(name, arity, arity, null, true, (ctx, args) -> impl.apply(args), paramNames);
    }

    private static BuiltinSpec fixed(String name, int arity, Function<List<Object>, Object> impl) {
        return fixed(name, arity, List.of(), impl);
    }

    /**
     * Resolves the active living entity from an execution context for host built-ins.
     */
    @Nullable
    public static LivingEntity resolveLiving(@Nullable ScriptExecutionContext context) {
        if (context == null) {
            return null;
        }
        HnsActionContext actionContext = context.toActionContext();
        Entity entity = actionContext != null ? actionContext.activeEntity() : null;
        return entity instanceof LivingEntity living ? living : null;
    }

    public static double num(List<Object> args, int idx) {
        return idx < args.size() ? ScriptExecutionContext.toDouble(args.get(idx)) : 0.0;
    }

    @Nullable
    public static String str(List<Object> args, int idx) {
        if (idx >= args.size() || args.get(idx) == null) {
            return null;
        }
        return String.valueOf(args.get(idx));
    }

    @Nullable
    public static BuiltinSpec getSpec(@Nullable String name) {
        HnsBootstrapManager.ensureBootstrapped();
        return name != null ? REGISTRY.get(name) : null;
    }

    public static Map<String, BuiltinSpec> getAllSpecs() {
        HnsBootstrapManager.ensureBootstrapped();
        return Map.copyOf(REGISTRY);
    }

    public static boolean isBuiltin(@Nullable String name) {
        return getSpec(name) != null;
    }

    public static Object evaluate(String name, List<Object> args) {
        return evaluate(name, null, args);
    }

    public static Object evaluate(String name, @Nullable ScriptExecutionContext context, List<Object> args) {
        HnsBootstrapManager.ensureBootstrapped();
        BuiltinSpec spec = REGISTRY.get(name);
        if (spec == null) {
            return 0.0;
        }
        return spec.impl().invoke(context, args);
    }
}
