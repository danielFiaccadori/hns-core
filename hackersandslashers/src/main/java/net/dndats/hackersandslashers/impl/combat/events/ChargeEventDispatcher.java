package net.dndats.hackersandslashers.impl.combat.events;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Specialized dispatcher for {@link CombatEventRegistry#CHARGE} hold lifecycle events
 * ({@code onChargeStart}, {@code onCharging}, {@code onChargeRelease}) and listener detection.
 */
public final class ChargeEventDispatcher {

    private ChargeEventDispatcher() {
    }

    /**
     * Checks whether any registered combat source or global emitter declares {@code Charge} event listeners.
     */
    public static boolean hasHoldListeners(@Nullable Player player, @Nullable ItemStack weapon) {
        if (player == null) {
            return false;
        }
        ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
        for (ResolvedEventSource source : CombatEventSourceRegistry.collectAllSources(player, activeWeapon)) {
            if (ownerHasChargeEvent(source.owner()) || attachedAbilitiesHaveChargeEvent(source.owner())) {
                return true;
            }
        }
        for (EventEmitterDefinition emitter : EventEmitterLoader.INSTANCE.getOrderedEmitters()) {
            if (ownerHasChargeEvent(emitter) || attachedAbilitiesHaveChargeEvent(emitter)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Dispatches {@code Charge.PRE} ({@code onChargeStart} / {@code onAttackHoldStart}).
     */
    public static boolean dispatchHoldStart(
            @Nullable Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable Map<String, Object> extraParams
    ) {
        return dispatchHoldLifecycle(player, weapon, step, EventPhase.PRE, extraParams);
    }

    /**
     * Dispatches {@code Charge.POST} ({@code onChargeRelease} / {@code onAttackHoldRelease}).
     */
    public static boolean dispatchHoldRelease(
            @Nullable Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable Map<String, Object> extraParams
    ) {
        return dispatchHoldLifecycle(player, weapon, step, EventPhase.POST, extraParams);
    }

    /**
     * Dispatches continuous {@code Charge.DURING} ({@code onCharging} / {@code onAttackHolding})
     * across legacy steps, registered event sources, and global emitters.
     */
    public static void dispatchHoldTick(
            @Nullable Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable Map<String, Integer> actionTimers,
            int holdTicks,
            boolean isInitial,
            @Nullable Map<String, Object> extraParams
    ) {
        if (player == null || actionTimers == null) {
            return;
        }
        boolean previousState = CombatEventPipeline.pushConsumptionScope();
        try {
            ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
            Map<String, Object> baseExtra = new HashMap<>();
            if (extraParams != null) {
                baseExtra.putAll(extraParams);
            }
            baseExtra.put("chargeTicks", Math.max(0, holdTicks));
            baseExtra.put("holdTicks", Math.max(0, holdTicks));

            Map<String, Object> mergedParams = CombatEventContextBuilder.buildParameters(
                    player, null, step, CombatEventRegistry.CHARGE, baseExtra
            );
            CombatContext combatContext = new CombatContext(player, null, null, activeWeapon, step, mergedParams);

            if (dispatchStepIntervalHooks(player, activeWeapon, step, combatContext, actionTimers, mergedParams, isInitial)) {
                return;
            }

            Set<ResourceLocation> dispatchedAbilityIds = new HashSet<>();
            for (ResolvedEventSource source : CombatEventSourceRegistry.collectAllSources(player, activeWeapon)) {
                ScriptableObject owner = source.owner();
                if (owner == null) {
                    continue;
                }
                if (owner.hasEventBlocks() && owner.getEventCapability().allowsDomain(CombatEventRegistry.CHARGE)) {
                    Map<String, Object> effectiveStatics = resolveOwnerStatics(owner, source.paramOverrides());
                    IntervalEventRunner.executeIntervalBlocks(
                            player, activeWeapon, combatContext, source.sourceKey(),
                            owner.getId() != null ? owner.getId().toString() : null,
                            owner.getEventBlocks(), effectiveStatics,
                            owner.getInitialLocalVariables(), owner.getPersistentVariables(), owner.getPublicVariables(),
                            CombatEventRegistry.CHARGE, EventPhase.DURING,
                            actionTimers, mergedParams, isInitial, CombatEventPipeline::isCurrentInputConsumed
                    );
                    if (CombatEventPipeline.isCurrentInputConsumed()) {
                        return;
                    }
                }
                Set<ResourceLocation> dedupeSet = source.deduplicateAttachedAbilities() ? dispatchedAbilityIds : null;
                if (dispatchAttachedIntervalAbilities(player, activeWeapon, combatContext, source.sourceKey(), owner, dedupeSet, actionTimers, mergedParams, isInitial)) {
                    return;
                }
            }

            for (EventEmitterDefinition emitter : EventEmitterLoader.INSTANCE.getOrderedEmitters()) {
                if (emitter == null) {
                    continue;
                }
                String emitterKey = "emitter_" + (emitter.getId() != null ? emitter.getId() : "unknown");
                if (emitter.hasEventBlocks()) {
                    IntervalEventRunner.executeIntervalBlocks(
                            player, activeWeapon, combatContext, emitterKey,
                            emitter.getId() != null ? emitter.getId().toString() : null,
                            emitter.getEventBlocks(), emitter.getStaticVariables(),
                            emitter.getInitialLocalVariables(), emitter.getPersistentVariables(), emitter.getPublicVariables(),
                            CombatEventRegistry.CHARGE, EventPhase.DURING,
                            actionTimers, mergedParams, isInitial, CombatEventPipeline::isCurrentInputConsumed
                    );
                    if (CombatEventPipeline.isCurrentInputConsumed()) {
                        return;
                    }
                }
                if (dispatchAttachedIntervalAbilities(player, activeWeapon, combatContext, emitterKey, emitter, null, actionTimers, mergedParams, isInitial)) {
                    return;
                }
            }
        } finally {
            CombatEventPipeline.popConsumptionScope(previousState);
        }
    }

    private static boolean dispatchHoldLifecycle(
            @Nullable Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable EventPhase phase,
            @Nullable Map<String, Object> extraParams
    ) {
        if (player == null || phase == null) {
            return false;
        }
        boolean previousState = CombatEventPipeline.pushConsumptionScope();
        try {
            ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
            CombatContext context = CombatEventContextBuilder.buildContext(
                    player, null, activeWeapon, step, CombatEventRegistry.CHARGE, extraParams
            );

            Map<String, JsonObject> actions = CombatEventPipeline.resolveLegacyActions(
                    player, step, activeWeapon, CombatEventRegistry.CHARGE, phase
            );
            for (Map.Entry<String, JsonObject> entry : actions.entrySet()) {
                ActionExecutor.executeAction(context, entry.getKey(), entry.getValue());
                if (CombatEventPipeline.isCurrentInputConsumed()) {
                    return true;
                }
            }

            CombatEventPipeline.dispatchRegisteredSources(
                    player, null, activeWeapon, step, CombatEventRegistry.CHARGE, phase, context, true
            );
            if (!CombatEventPipeline.isCurrentInputConsumed()) {
                CombatEventPipeline.dispatchEventEmitters(
                        player, null, activeWeapon, context, CombatEventRegistry.CHARGE, phase, true
                );
            }
            return CombatEventPipeline.isCurrentInputConsumed();
        } finally {
            CombatEventPipeline.popConsumptionScope(previousState);
        }
    }

    private static boolean dispatchStepIntervalHooks(
            Player player,
            @Nullable ItemStack activeWeapon,
            @Nullable WeaponComboStep step,
            CombatContext combatContext,
            Map<String, Integer> actionTimers,
            Map<String, Object> mergedParams,
            boolean isInitial
    ) {
        if (step == null) {
            return false;
        }
        Map<String, JsonObject> legacyActions = CombatEventPipeline.resolveLegacyActions(
                player, step, activeWeapon, CombatEventRegistry.CHARGE, EventPhase.DURING
        );
        for (Map.Entry<String, JsonObject> entry : legacyActions.entrySet()) {
            IntervalEventRunner.executeIntervalAction(
                    combatContext, "step_" + entry.getKey(), entry.getKey(),
                    ActionParams.fromJson(entry.getValue()), actionTimers, isInitial
            );
            if (CombatEventPipeline.isCurrentInputConsumed()) {
                return true;
            }
        }
        if (step.hasEventBlocks()) {
            Map<String, Object> fallbackStatics = CombatEventPipeline.collectWeaponBoundStatics(player, activeWeapon);
            String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
            IntervalEventRunner.executeIntervalBlocks(
                    player, activeWeapon, combatContext, stepKey, null,
                    step.getEventBlocks(), fallbackStatics,
                    Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet(),
                    CombatEventRegistry.CHARGE, EventPhase.DURING,
                    actionTimers, mergedParams, isInitial, CombatEventPipeline::isCurrentInputConsumed
            );
            return CombatEventPipeline.isCurrentInputConsumed();
        }
        return false;
    }

    private static boolean dispatchAttachedIntervalAbilities(
            Player player,
            @Nullable ItemStack activeWeapon,
            CombatContext combatContext,
            String baseSourceKey,
            ScriptableObject owner,
            @Nullable Set<ResourceLocation> dispatchedAbilityIds,
            Map<String, Integer> actionTimers,
            Map<String, Object> mergedParams,
            boolean isInitial
    ) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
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
                Map<String, Object> effectiveStatics = CombatEventPipeline.buildAbilityInstanceStatics(ability, entry);
                IntervalEventRunner.executeIntervalBlocks(
                        player, activeWeapon, combatContext, abilitySourceKey,
                        abilityId != null ? abilityId.toString() : null,
                        ability.getEventBlocks(), effectiveStatics,
                        ability.getInitialLocalVariables(), ability.getPersistentVariables(), ability.getPublicVariables(),
                        CombatEventRegistry.CHARGE, EventPhase.DURING,
                        actionTimers, mergedParams, isInitial, CombatEventPipeline::isCurrentInputConsumed
                );
                if (CombatEventPipeline.isCurrentInputConsumed()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Map<String, Object> resolveOwnerStatics(
            ScriptableObject owner,
            @Nullable Map<String, Object> paramOverrides
    ) {
        Map<String, Object> baseStatics = owner.getStaticVariables();
        Map<String, Object> declaredParams = owner.getDeclaredParameters();
        boolean hasDeclared = declaredParams != null && !declaredParams.isEmpty();
        boolean hasOverrides = paramOverrides != null && !paramOverrides.isEmpty();
        if (!hasDeclared && !hasOverrides) {
            return baseStatics;
        }
        Map<String, Object> merged = new HashMap<>(baseStatics != null ? baseStatics : Collections.emptyMap());
        if (hasDeclared) {
            AbilityHelper.deepMergeParameterMap(merged, declaredParams);
        }
        if (hasOverrides) {
            AbilityHelper.deepMergeParameterMap(merged, paramOverrides);
        }
        return merged;
    }

    private static boolean attachedAbilitiesHaveChargeEvent(@Nullable ScriptableObject owner) {
        if (owner == null) {
            return false;
        }
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            Ability ability = entry.resolveActiveAbility();
            if (ability != null && ability.isPassive() && ownerHasChargeEvent(ability)) {
                return true;
            }
        }
        return false;
    }

    private static boolean ownerHasChargeEvent(@Nullable ScriptableObject owner) {
        if (owner == null) {
            return false;
        }
        if (owner.hasEventBlocks()) {
            for (String key : owner.getEventBlocks().keySet()) {
                CombatEventTrigger trigger = CombatEventParser.parse(key);
                if (trigger != null && trigger.domain() == CombatEventRegistry.CHARGE) {
                    return true;
                }
            }
        }
        if (owner.hasEvents()) {
            for (String key : owner.getEvents().keySet()) {
                CombatEventTrigger trigger = CombatEventParser.parse(key);
                if (trigger != null && trigger.domain() == CombatEventRegistry.CHARGE) {
                    return true;
                }
            }
        }
        return false;
    }
}
