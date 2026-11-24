package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TimeHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Registers built-in immutable HnScript Standard Libraries ({@code entity}, {@code time}, {@code combat})
 * directly in Java so core spatial and combat operations remain protected from datapack tampering.
 */
public final class HnsStandardLibraries {

    public static final double DEFAULT_DIRECTIONAL_CONE_DEGREES = 130.0;
    public static final int DEFAULT_STAGGER_TICKS = 40;
    public static final int DEFAULT_SHIELD_COOLDOWN_TICKS = 100;
    public static final double DEFAULT_WIND_BURST_RADIUS = 3.5;
    public static final double DEFAULT_WIND_BURST_LAUNCH = 0.85;

    private HnsStandardLibraries() {
    }

    /**
     * Registers all built-in core standard libraries onto the provided {@link ScriptLibraryLoader}.
     *
     * @param loader Target library loader instance.
     */
    public static void registerCoreLibraries(ScriptLibraryLoader loader) {
        if (loader == null) {
            return;
        }
        registerEntityLibrary(loader);
        registerTimeLibrary(loader);
        registerCombatLibrary(loader);
    }

    private static void registerEntityLibrary(ScriptLibraryLoader loader) {
        loader.registerCoreFunction("entity", "isBehind", List.of("target", "actor", "angle"), call -> {
            Entity target = resolveEntityArg(call, "target");
            Entity actor = resolveEntityArg(call, "actor");
            double cone = resolveDoubleArg(call, "angle", DEFAULT_DIRECTIONAL_CONE_DEGREES);
            return EntityHelper.isBehind(target, actor, cone);
        });

        loader.registerCoreFunction("entity", "isInFront", List.of("target", "actor", "angle"), call -> {
            Entity target = resolveEntityArg(call, "target");
            Entity actor = resolveEntityArg(call, "actor");
            double cone = resolveDoubleArg(call, "angle", DEFAULT_DIRECTIONAL_CONE_DEGREES);
            return EntityHelper.isInFront(target, actor, cone);
        });

        loader.registerCoreFunction("entity", "distanceTo", List.of("first", "second"), call -> {
            Entity first = resolveEntityArg(call, "first");
            Entity second = resolveEntityArg(call, "second");
            return EntityHelper.distanceBetween(first, second);
        });

        loader.registerCoreFunction("entity", "hasEffect", List.of("entity", "effect"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            ResourceLocation effectId = resolveResourceArg(call, "effect");
            return EntityHelper.hasEffect(entity, effectId);
        });

        loader.registerCoreFunction("entity", "getEffectAmplifier", List.of("entity", "effect"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            ResourceLocation effectId = resolveResourceArg(call, "effect");
            return (double) EntityHelper.getEffectAmplifier(entity, effectId);
        });

        loader.registerCoreFunction("entity", "isBlocking", List.of("entity"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            return EntityHelper.isBlocking(entity);
        });

        loader.registerCoreFunction("entity", "getEnchantmentLevel", List.of("entity", "enchantment", "hand"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            ResourceLocation enchantmentId = resolveResourceArg(call, "enchantment");
            String hand = resolveStringArg(call, "hand", "MAIN");
            return (double) EntityHelper.getEnchantmentLevel(entity, enchantmentId, hand);
        });

        loader.registerCoreFunction("entity", "isOnGround", List.of("entity"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            return EntityHelper.isOnGround(entity);
        });
    }

    private static void registerTimeLibrary(ScriptLibraryLoader loader) {
        loader.registerCoreFunction("time", "gameTime", List.of(), call ->
                TimeHelper.getGameTime(resolveLevel(call)));

        loader.registerCoreFunction("time", "hasElapsed", List.of("sinceTick", "durationTicks"), call -> {
            Object rawSince = call.get("sinceTick");
            Double sinceTick = rawSince != null ? ScriptExecutionContext.toDouble(rawSince) : null;
            double durationTicks = resolveDoubleArg(call, "durationTicks", 0.0);
            return TimeHelper.hasElapsed(resolveLevel(call), sinceTick, durationTicks);
        });

        loader.registerCoreFunction("time", "toTicks", List.of("seconds"), call ->
                TimeHelper.secondsToTicks(resolveDoubleArg(call, "seconds", 0.0)));
    }

    private static void registerCombatLibrary(ScriptLibraryLoader loader) {
        loader.registerCoreFunction(
                "combat",
                "breakGuard",
                List.of("target", "staggerTicks", "cooldownTicks"),
                call -> {
                    Entity target = resolveEntityArg(call, "target");
                    if (!(target instanceof LivingEntity livingTarget)) {
                        return false;
                    }
                    Player breaker = call.get("actor") instanceof Player player ? player : null;
                    int staggerTicks = (int) Math.max(0.0, Math.round(resolveDoubleArg(call, "staggerTicks", DEFAULT_STAGGER_TICKS)));
                    int cooldownTicks = (int) Math.max(0.0, Math.round(resolveDoubleArg(call, "cooldownTicks", DEFAULT_SHIELD_COOLDOWN_TICKS)));
                    return DefenseManager.breakGuard(livingTarget, breaker, staggerTicks, cooldownTicks);
                }
        );

        loader.registerCoreFunction("combat", "triggerCritical", List.of("extraMultiplier"), call -> {
            double extraMultiplier = resolveDoubleArg(call, "extraMultiplier", 0.0);
            return DamageModificationHelper.triggerActiveCritical(extraMultiplier);
        });

        loader.registerCoreFunction("combat", "addCriticalMultiplier", List.of("bonusMultiplier"), call -> {
            double bonusMultiplier = resolveDoubleArg(call, "bonusMultiplier", 0.0);
            DamageModificationHelper.addActiveCriticalMultiplier(bonusMultiplier);
            return null;
        });

        loader.registerCoreFunction("combat", "resetFallDistance", List.of("entity"), call -> {
            Entity entity = resolveSubjectOrEntityArg(call);
            CombatHelper.resetFallDistance(entity);
            return null;
        });

        loader.registerCoreFunction("combat", "windBurst", List.of("radius", "launchStrength", "level"), call -> {
            Entity subject = call.get("subject") instanceof Entity s ? s : null;
            Entity actor = call.get("actor") instanceof Entity a ? a : null;
            LivingEntity attacker = subject instanceof LivingEntity livingSubject
                    ? livingSubject
                    : (actor instanceof LivingEntity livingActor ? livingActor : null);
            double radius = resolveDoubleArg(call, "radius", DEFAULT_WIND_BURST_RADIUS);
            double launchStrength = resolveDoubleArg(call, "launchStrength", DEFAULT_WIND_BURST_LAUNCH);
            int level = (int) Math.max(1.0, Math.round(resolveDoubleArg(call, "level", 1.0)));
            CombatHelper.triggerWindBurst(attacker, radius, launchStrength, level);
            return null;
        });
    }

    @Nullable
    private static Level resolveLevel(Map<String, Object> call) {
        Object levelObj = call.get("level");
        if (levelObj instanceof Level level) {
            return level;
        }
        for (String key : new String[]{"actor", "subject", "target"}) {
            if (call.get(key) instanceof Entity entity && entity.level() != null) {
                return entity.level();
            }
        }
        return null;
    }

    @Nullable
    private static Entity resolveSubjectOrEntityArg(Map<String, Object> call) {
        if (call.containsKey("entity")) {
            return resolveEntityValue(call, call.get("entity"));
        }
        Object subject = call.get("subject");
        if (subject instanceof Entity entity) {
            return entity;
        }
        Object actor = call.get("actor");
        return actor instanceof Entity entity ? entity : null;
    }

    @Nullable
    private static Entity resolveEntityArg(Map<String, Object> call, String key) {
        if (!call.containsKey(key)) {
            return null;
        }
        return resolveEntityValue(call, call.get(key));
    }

    @Nullable
    private static Entity resolveEntityValue(Map<String, Object> call, @Nullable Object raw) {
        if (raw instanceof Entity entity) {
            return entity;
        }
        if (raw instanceof String name && !name.isBlank()) {
            String key = name.trim();
            if (key.startsWith("event.")) {
                key = key.substring("event.".length()).trim();
            }
            if ("self".equalsIgnoreCase(key) || "subject".equalsIgnoreCase(key)) {
                Object subject = call.get("subject");
                return subject instanceof Entity entity ? entity : null;
            }
            if ("player".equalsIgnoreCase(key) || "actor".equalsIgnoreCase(key)) {
                Object actor = call.get("actor");
                if (actor instanceof Entity entity) {
                    return entity;
                }
            }
            if ("target".equalsIgnoreCase(key)) {
                Object target = call.get("target");
                if (target instanceof Entity entity) {
                    return entity;
                }
            }
            Object eventMapObj = call.get("event");
            if (eventMapObj instanceof Map<?, ?> eventMap && eventMap.get(key) instanceof Entity entity) {
                return entity;
            }
        }
        return null;
    }

    @Nullable
    private static ResourceLocation resolveResourceArg(Map<String, Object> call, String key) {
        String raw = resolveStringArg(call, key, null);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(raw.trim());
    }

    @Nullable
    private static String resolveStringArg(Map<String, Object> call, String key, @Nullable String defaultValue) {
        Object raw = call.get(key);
        if (raw == null) {
            return defaultValue;
        }
        String str = String.valueOf(raw).trim();
        return str.isEmpty() ? defaultValue : str;
    }

    private static double resolveDoubleArg(Map<String, Object> call, String key, double defaultValue) {
        Object raw = call.get(key);
        if (raw == null) {
            return defaultValue;
        }
        return ScriptExecutionContext.toDouble(raw);
    }
}
