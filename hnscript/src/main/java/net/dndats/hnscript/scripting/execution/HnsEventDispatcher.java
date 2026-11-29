package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * Host-agnostic dispatcher responsible for matching and executing {@link ScriptEventBlock} entries on
 * any {@link ScriptableObject} and registered global {@link EventEmitterDefinition} definitions.
 */
public final class HnsEventDispatcher {

    /**
     * Strategy interface determining whether a matched event block should fire based on
     * {@code every = N} cadence and {@code chance = P} probability filters.
     */
    @FunctionalInterface
    public interface CadencePredicate {
        boolean test(String trackerKey, int everyCount, float chance);
    }

    private static final Map<String, AtomicInteger> STANDALONE_COUNTERS = new ConcurrentHashMap<>();

    /**
     * Default standalone cadence evaluator supporting {@code every} counts and {@code chance} rolls.
     */
    public static final CadencePredicate STANDALONE_CADENCE = (trackerKey, everyCount, chance) -> {
        if (everyCount > 1) {
            int count = STANDALONE_COUNTERS.computeIfAbsent(trackerKey, k -> new AtomicInteger(0)).incrementAndGet();
            if (count % everyCount != 0) {
                return false;
            }
        }
        return chance >= 1.0f || (chance > 0.0f && ThreadLocalRandom.current().nextDouble() < chance);
    };

    private HnsEventDispatcher() {
    }

    /**
     * Clears standalone cadence counters (useful for unit tests or server reloads).
     */
    public static void clearStandaloneCadences() {
        STANDALONE_COUNTERS.clear();
    }

    /**
     * Executes all registered {@link EventEmitterLoader} emitters matching {@code domain} and {@code phase}.
     *
     * @return Number of matching emitters evaluated before stopping.
     */
    public static int dispatchEventEmitters(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext actionContext,
            EventDomain domain,
            EventPhase phase,
            @Nullable CadencePredicate cadencePredicate,
            @Nullable BooleanSupplier stopPredicate,
            @Nullable BiConsumer<EventEmitterDefinition, String> postEmitterHook
    ) {
        if (domain == null || phase == null) {
            return 0;
        }
        List<EventEmitterDefinition> emitters = EventEmitterLoader.INSTANCE.getOrderedEmitters();
        if (emitters.isEmpty()) {
            return 0;
        }

        int processed = 0;
        for (EventEmitterDefinition emitter : emitters) {
            if (stopPredicate != null && stopPredicate.getAsBoolean()) {
                return processed;
            }
            String emitterKey = "emitter_" + (emitter.getId() != null ? emitter.getId() : "unknown");
            dispatchScriptableObject(
                    player, target, weapon, level, actionContext,
                    emitterKey, emitter, domain, phase, cadencePredicate, null
            );
            processed++;
            if (stopPredicate != null && stopPredicate.getAsBoolean()) {
                return processed;
            }
            if (postEmitterHook != null) {
                postEmitterHook.accept(emitter, emitterKey);
            }
        }
        return processed;
    }

    /**
     * Simplified standalone overload executing all registered {@code event_emitter} scripts for a domain and phase.
     */
    public static int dispatchEventEmitters(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable HnsActionContext actionContext,
            EventDomain domain,
            EventPhase phase
    ) {
        Level level = player != null ? player.level() : (target != null ? target.level() : null);
        return dispatchEventEmitters(player, target, weapon, level, actionContext, domain, phase, null, null, null);
    }

    /**
     * Dispatches matching {@link ScriptEventBlock} triggers on a standalone {@link ScriptableObject},
     * merging static variables, declared defaults, and optional instance parameter overrides.
     */
    public static void dispatchScriptableObject(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext actionContext,
            String sourceKey,
            @Nullable ScriptableObject owner,
            EventDomain domain,
            EventPhase phase,
            @Nullable CadencePredicate cadencePredicate,
            @Nullable Map<String, Object> paramOverrides
    ) {
        if (owner == null || domain == null || phase == null || !owner.getEventCapability().allowsDomain(domain)) {
            return;
        }
        if (!owner.hasEventBlocks()) {
            return;
        }

        Map<String, Object> effectiveStatics = owner.getStaticVariables();
        Map<String, Object> declaredParams = owner.getDeclaredParameters();
        boolean hasDeclaredParams = declaredParams != null && !declaredParams.isEmpty();
        boolean hasOverrides = paramOverrides != null && !paramOverrides.isEmpty();
        if (hasDeclaredParams || hasOverrides) {
            effectiveStatics = new HashMap<>(effectiveStatics != null ? effectiveStatics : Collections.emptyMap());
            if (hasDeclaredParams) {
                effectiveStatics.putAll(declaredParams);
            }
            if (hasOverrides) {
                effectiveStatics.putAll(paramOverrides);
            }
        }

        executeMatchingBlocks(
                player,
                target,
                weapon,
                level,
                actionContext,
                sourceKey,
                owner.getId() != null ? owner.getId().toString() : null,
                owner.getEventBlocks(),
                effectiveStatics,
                owner.getInitialLocalVariables(),
                owner.getPersistentVariables(),
                owner.getPublicVariables(),
                domain,
                phase,
                cadencePredicate
        );
    }

    /**
     * Matches event triggers against the active domain and phase, evaluates cadence filters,
     * initializes scoped variables, and executes matching statement blocks.
     */
    public static void executeMatchingBlocks(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext actionContext,
            String sourceKey,
            @Nullable Map<String, ScriptEventBlock> blocksMap,
            @Nullable Map<String, Object> staticVars,
            @Nullable Map<String, Object> initialVars,
            @Nullable Map<String, Object> persistentDefaults,
            EventDomain domain,
            EventPhase phase,
            @Nullable CadencePredicate cadencePredicate
    ) {
        executeMatchingBlocks(
                player,
                target,
                weapon,
                level,
                actionContext,
                sourceKey,
                null,
                blocksMap,
                staticVars,
                initialVars,
                persistentDefaults,
                Collections.emptySet(),
                domain,
                phase,
                cadencePredicate
        );
    }

    /**
     * Matches event triggers against the active domain and phase, evaluates cadence filters,
     * exposes {@code public} variable metadata, and executes matching statement blocks.
     */
    public static void executeMatchingBlocks(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable Level level,
            @Nullable HnsActionContext actionContext,
            String sourceKey,
            @Nullable String publicScope,
            @Nullable Map<String, ScriptEventBlock> blocksMap,
            @Nullable Map<String, Object> staticVars,
            @Nullable Map<String, Object> initialVars,
            @Nullable Map<String, Object> persistentDefaults,
            @Nullable Set<String> publicVarNames,
            EventDomain domain,
            EventPhase phase,
            @Nullable CadencePredicate cadencePredicate
    ) {
        if (blocksMap == null || blocksMap.isEmpty() || domain == null || phase == null) {
            return;
        }

        CadencePredicate activeCadence = cadencePredicate != null ? cadencePredicate : STANDALONE_CADENCE;
        Level resolvedLevel = level != null ? level : (player != null ? player.level() : (target != null ? target.level() : null));

        for (Map.Entry<String, ScriptEventBlock> entry : blocksMap.entrySet()) {
            String eventKey = entry.getKey();
            CombatEventTrigger trigger = CombatEventParser.parse(eventKey);
            if (trigger == null || !trigger.matches(domain, phase)) {
                continue;
            }
            String trackerKey = sourceKey + ":" + eventKey;
            if (!activeCadence.test(trackerKey, trigger.everyCount(), trigger.chance())) {
                continue;
            }

            ScriptExecutionContext scriptContext = new ScriptExecutionContext(
                    player,
                    target,
                    weapon,
                    resolvedLevel,
                    actionContext,
                    sourceKey,
                    publicScope,
                    actionContext != null ? actionContext.parameters() : Collections.emptyMap(),
                    staticVars,
                    initialVars,
                    persistentDefaults,
                    publicVarNames
            );

            entry.getValue().execute(scriptContext);
        }
    }
}
