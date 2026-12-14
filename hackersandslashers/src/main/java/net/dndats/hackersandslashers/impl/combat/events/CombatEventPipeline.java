package net.dndats.hackersandslashers.impl.combat.events;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.execution.HnsEventDispatcher;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core polymorphic event execution pipeline. Coordinates registered {@link CombatEventSourceProvider}s,
 * combo step/move blocks, attached {@link AbilitiesComponent} passives, global {@code event_emitter} scripts,
 * and legacy JSON action fallback without coupling to specific domain or augment implementations.
 */
public final class CombatEventPipeline {

    private static final ThreadLocal<Boolean> CONSUMED_INPUT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private CombatEventPipeline() {
    }

    /**
     * Marks the active input dispatch cycle as consumed so fallback handlers do not run.
     */
    public static void consumeCurrentAttackInput() {
        CONSUMED_INPUT.set(Boolean.TRUE);
    }

    /**
     * Returns whether the current input dispatch cycle has already been consumed.
     */
    public static boolean isCurrentInputConsumed() {
        return Boolean.TRUE.equals(CONSUMED_INPUT.get());
    }

    /**
     * Pushes a fresh input consumption scope and returns the previous value for restoration.
     */
    public static boolean pushConsumptionScope() {
        boolean previous = isCurrentInputConsumed();
        CONSUMED_INPUT.set(Boolean.FALSE);
        return previous;
    }

    /**
     * Restores the previously saved input consumption scope.
     */
    public static void popConsumptionScope(boolean previousState) {
        CONSUMED_INPUT.set(previousState);
    }

    /**
     * Executes legacy actions, compiled AST blocks across all registered sources, and global event emitters.
     */
    public static void dispatch(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable EventDomain domain,
            @Nullable EventPhase phase,
            @Nullable Map<String, Object> eventParams
    ) {
        if (domain == null || phase == null) {
            return;
        }
        ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
        CombatContext context = CombatEventContextBuilder.buildContext(player, target, activeWeapon, step, domain, eventParams);

        Map<String, JsonObject> legacyActions = resolveLegacyActions(player, step, activeWeapon, domain, phase);
        for (Map.Entry<String, JsonObject> actionEntry : legacyActions.entrySet()) {
            ActionExecutor.executeAction(context, actionEntry.getKey(), actionEntry.getValue());
        }

        dispatchRegisteredSources(player, target, activeWeapon, step, domain, phase, context, false);
        dispatchEventEmitters(player, target, activeWeapon, context, domain, phase, false);
    }

    /**
     * Dispatches a combat event on a standalone {@link ScriptableObject} (such as a timed or triggered ability),
     * followed by global datapack {@code event_emitter} listeners.
     */
    public static void dispatchScriptableObject(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable ScriptableObject object,
            String sourceKey,
            @Nullable EventDomain domain,
            @Nullable EventPhase phase,
            @Nullable Map<String, Object> eventParams,
            @Nullable Map<String, Object> paramOverrides
    ) {
        if (object == null || domain == null || phase == null || !object.getEventCapability().allowsDomain(domain)) {
            return;
        }
        ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
        CombatContext context = CombatEventContextBuilder.buildContext(player, target, activeWeapon, null, domain, eventParams);

        dispatchSingleOwner(player, target, activeWeapon, context, sourceKey, object, null, domain, phase, false, paramOverrides);
        dispatchEventEmitters(player, target, activeWeapon, context, domain, phase, false);
    }

    /**
     * Executes step-level blocks, optional move-definition blocks, and all registered {@link CombatEventSourceProvider}
     * sources for the active player and weapon stack.
     */
    public static void dispatchRegisteredSources(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            EventDomain domain,
            EventPhase phase,
            CombatContext context,
            boolean stopOnConsumed
    ) {
        if (player == null) {
            return;
        }

        if (step != null && step.hasEventBlocks()) {
            dispatchComboStepBlocks(player, target, weapon, step, context, domain, phase);
            if (stopOnConsumed && isCurrentInputConsumed()) {
                return;
            }
        }

        if (step != null && step.moveId != null) {
            MoveDefinition registeredMove = MoveDefinitionLoader.getRegisteredMove(step.moveId);
            if (registeredMove != null && registeredMove.hasEventBlocks()) {
                dispatchSingleOwner(
                        player, target, weapon, context,
                        "move_" + step.moveId, registeredMove, null, domain, phase, stopOnConsumed, null
                );
                if (stopOnConsumed && isCurrentInputConsumed()) {
                    return;
                }
            }
        }

        if (step != null && step.sourceAbilityId != null && !step.sourceAbilityId.isBlank()) {
            ResourceLocation sourceAbilityLoc = ScriptIdHelper.resolveScriptId(step.sourceAbilityId);
            Ability sourceAbility = sourceAbilityLoc != null ? AbilityLoader.INSTANCE.getAbility(sourceAbilityLoc) : null;
            if (sourceAbility != null && sourceAbility.hasEventBlocks() && !AbilityManager.isAbilityActive(player, sourceAbilityLoc)) {
                dispatchSingleOwner(
                        player, target, weapon, context,
                        "ability_" + sourceAbilityLoc, sourceAbility, null, domain, phase, stopOnConsumed,
                        sourceAbility.getDeclaredParameters()
                );
                if (stopOnConsumed && isCurrentInputConsumed()) {
                    return;
                }
            }
        }

        dispatchSourceList(
                player, target, weapon, context,
                CombatEventSourceRegistry.collectAllSources(player, weapon),
                domain, phase, stopOnConsumed
        );
    }

    /**
     * Dispatches only weapon-bound registered sources (used when testing secondary/off-hand weapon triggers).
     */
    public static void dispatchWeaponSources(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            EventDomain domain,
            EventPhase phase,
            CombatContext context,
            boolean stopOnConsumed
    ) {
        dispatchSourceList(
                player, target, weapon, context,
                CombatEventSourceRegistry.collectWeaponBoundSources(player, weapon),
                domain, phase, stopOnConsumed
        );
    }

    /**
     * Dispatches a single {@link ScriptableObject} owner and any attached {@link AbilitiesComponent} passives.
     */
    public static void dispatchSingleOwner(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            CombatContext context,
            String sourceKey,
            @Nullable ScriptableObject owner,
            @Nullable Set<ResourceLocation> dispatchedAbilityIds,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed,
            @Nullable Map<String, Object> paramOverrides
    ) {
        if (owner == null || !owner.getEventCapability().allowsDomain(domain)) {
            return;
        }
        HnsEventDispatcher.dispatchScriptableObject(
                player,
                target,
                weapon,
                player != null ? player.level() : (target != null ? target.level() : null),
                context,
                sourceKey,
                owner,
                domain,
                phase,
                (trackerKey, everyCount, chance) -> CombatCadenceManager.testAndAdvance(player, trackerKey, everyCount, chance),
                paramOverrides
        );
        if (stopOnConsumed && isCurrentInputConsumed()) {
            return;
        }
        dispatchAttachedAbilities(player, target, weapon, context, sourceKey, owner, dispatchedAbilityIds, domain, phase, stopOnConsumed);
    }

    /**
     * Dispatches global datapack {@code event_emitter} definitions and any abilities attached to them.
     */
    public static void dispatchEventEmitters(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            CombatContext context,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed
    ) {
        HnsEventDispatcher.dispatchEventEmitters(
                player,
                target,
                weapon,
                player != null ? player.level() : (target != null ? target.level() : null),
                context,
                domain,
                phase,
                (trackerKey, everyCount, chance) -> CombatCadenceManager.testAndAdvance(player, trackerKey, everyCount, chance),
                stopOnConsumed ? CombatEventPipeline::isCurrentInputConsumed : null,
                (emitter, emitterKey) -> dispatchAttachedAbilities(
                        player, target, weapon, context, emitterKey, emitter, null, domain, phase, stopOnConsumed)
        );
    }

    /**
     * Collects static variables exposed by weapon-bound sources for inline {@link WeaponComboStep} blocks.
     */
    public static Map<String, Object> collectWeaponBoundStatics(@Nullable Player player, @Nullable ItemStack weapon) {
        Map<String, Object> statics = new HashMap<>();
        for (ResolvedEventSource source : CombatEventSourceRegistry.collectWeaponBoundSources(player, weapon)) {
            if (source.owner() != null && source.owner().getStaticVariables() != null) {
                statics.putAll(source.owner().getStaticVariables());
            }
        }
        return statics;
    }

    /**
     * Builds the effective static parameter scope for an attached {@link Ability} entry.
     */
    public static Map<String, Object> buildAbilityInstanceStatics(
            Ability ability,
            @Nullable AbilitiesComponent.AbilityEntry entry
    ) {
        Map<String, Object> statics = new HashMap<>(ability.getStaticVariables());
        Map<String, Object> mergedParams = AbilityHelper.mergeAbilityParameters(
                ability,
                entry != null ? entry.parameters() : null
        );
        if (mergedParams != null && !mergedParams.isEmpty()) {
            statics.putAll(mergedParams);
        }
        return statics;
    }

    /**
     * Executes procedural event blocks from all passive {@link Ability} entries attached to a parent {@link ScriptableObject}.
     */
    public static void dispatchAttachedAbilities(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            CombatContext context,
            String baseSourceKey,
            @Nullable ScriptableObject owner,
            @Nullable Set<ResourceLocation> dispatchedAbilityIds,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed
    ) {
        if (owner == null) {
            return;
        }
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            if (stopOnConsumed && isCurrentInputConsumed()) {
                return;
            }
            Ability ability = entry.resolveActiveAbility();
            if (ability == null || !ability.isPassive()) {
                continue;
            }
            ResourceLocation abilityId = ability.getId() != null ? ability.getId() : entry.abilityId();
            if (dispatchedAbilityIds != null && !dispatchedAbilityIds.add(abilityId)) {
                continue;
            }
            if (ability.hasEventBlocks()) {
                String abilitySourceKey = baseSourceKey + ":" + abilityId;
                Map<String, Object> effectiveStatics = buildAbilityInstanceStatics(ability, entry);
                executeMatchingBlocks(
                        player, target, weapon, context, abilitySourceKey,
                        abilityId != null ? abilityId.toString() : null,
                        ability.getEventBlocks(), effectiveStatics,
                        ability.getInitialLocalVariables(), ability.getPersistentVariables(), ability.getPublicVariables(),
                        domain, phase
                );
            }
        }
    }

    /**
     * Resolves and aggregates legacy JSON actions matching the target domain and phase
     * from combo steps and all registered {@link CombatEventSourceProvider} sources.
     */
    public static Map<String, JsonObject> resolveLegacyActions(
            @Nullable Player player,
            @Nullable WeaponComboStep step,
            @Nullable ItemStack weapon,
            EventDomain domain,
            EventPhase phase
    ) {
        Map<String, JsonObject> result = new HashMap<>();

        if (step != null && step.events != null && !step.hasEventBlocks()) {
            String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
            collectMatchingActions(player, stepKey, step.events, domain, phase, result);
        }

        if (player != null) {
            for (ResolvedEventSource source : CombatEventSourceRegistry.collectAllSources(player, weapon)) {
                ScriptableObject owner = source.owner();
                if (owner == null) {
                    continue;
                }
                if (owner.hasEvents() && !owner.hasEventBlocks()) {
                    collectMatchingActions(player, source.sourceKey(), owner.getEvents(), domain, phase, result);
                }
                collectAttachedAbilityActions(player, source.sourceKey(), owner, domain, phase, result);
            }
        }

        return result;
    }

    private static void dispatchSourceList(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            CombatContext context,
            List<ResolvedEventSource> sources,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed
    ) {
        Set<ResourceLocation> dispatchedAbilityIds = new HashSet<>();
        for (ResolvedEventSource source : sources) {
            if (stopOnConsumed && isCurrentInputConsumed()) {
                return;
            }
            Set<ResourceLocation> dedupeSet = source.deduplicateAttachedAbilities() ? dispatchedAbilityIds : null;
            dispatchSingleOwner(
                    player, target, weapon, context,
                    source.sourceKey(), source.owner(), dedupeSet,
                    domain, phase, stopOnConsumed, source.paramOverrides()
            );
        }
    }

    private static void dispatchComboStepBlocks(
            Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            WeaponComboStep step,
            CombatContext context,
            EventDomain domain,
            EventPhase phase
    ) {
        Map<String, Object> stepStatics = collectWeaponBoundStatics(player, weapon);
        String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
        executeMatchingBlocks(
                player, target, weapon, context, stepKey, null,
                step.getEventBlocks(), stepStatics,
                Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet(),
                domain, phase
        );
    }

    private static void executeMatchingBlocks(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            CombatContext context,
            String sourceKey,
            @Nullable String publicScope,
            Map<String, ScriptEventBlock> blocksMap,
            Map<String, Object> staticVars,
            Map<String, Object> initialVars,
            Map<String, Object> persistentDefaults,
            @Nullable Set<String> publicVarNames,
            EventDomain domain,
            EventPhase phase
    ) {
        HnsEventDispatcher.executeMatchingBlocks(
                player,
                target,
                weapon,
                player != null ? player.level() : (target != null ? target.level() : null),
                context,
                sourceKey,
                publicScope,
                blocksMap,
                staticVars,
                initialVars,
                persistentDefaults,
                publicVarNames,
                domain,
                phase,
                (trackerKey, everyCount, chance) -> CombatCadenceManager.testAndAdvance(player, trackerKey, everyCount, chance)
        );
    }

    private static void collectAttachedAbilityActions(
            Player player,
            String baseSourceKey,
            ScriptableObject owner,
            EventDomain domain,
            EventPhase phase,
            Map<String, JsonObject> accumulator
    ) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            Ability ability = entry.resolveActiveAbility();
            if (ability != null && ability.isPassive() && ability.hasEvents() && !ability.hasEventBlocks()) {
                ResourceLocation resolvedId = ability.getId() != null ? ability.getId() : entry.abilityId();
                collectMatchingActions(player, baseSourceKey + ":" + resolvedId, ability.getEvents(), domain, phase, accumulator);
            }
        }
    }

    private static void collectMatchingActions(
            @Nullable Player player,
            String sourceKey,
            Map<String, Map<String, JsonObject>> eventsMap,
            EventDomain domain,
            EventPhase phase,
            Map<String, JsonObject> accumulator
    ) {
        for (Map.Entry<String, Map<String, JsonObject>> eventEntry : eventsMap.entrySet()) {
            String eventKey = eventEntry.getKey();
            CombatEventTrigger trigger = CombatEventParser.parse(eventKey);
            if (trigger != null && trigger.matches(domain, phase)) {
                String trackerKey = sourceKey + ":" + eventKey;
                if (CombatCadenceManager.testAndAdvance(player, trackerKey, trigger.everyCount(), trigger.chance())) {
                    if (eventEntry.getValue() != null) {
                        accumulator.putAll(eventEntry.getValue());
                    }
                }
            }
        }
    }
}
