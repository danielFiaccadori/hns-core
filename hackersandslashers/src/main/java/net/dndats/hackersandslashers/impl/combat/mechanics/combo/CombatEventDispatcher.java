package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager.ActiveAbilityInstance;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.execution.HnsEventDispatcher;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Central event dispatcher responsible for routing combat lifecycle events
 * to weapon presets and socketed runes.
 * Executes both legacy JSON action configurations and compiled procedural ScriptEventBlocks.
 */
public class CombatEventDispatcher {

    private static final ThreadLocal<Boolean> CONSUMED_INPUT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /**
     * Marks the active {@code onAttackInput} dispatch cycle as consumed so subsequent input handlers
     * and the fallback basic combo do not also trigger.
     */
    public static void consumeCurrentAttackInput() {
        CONSUMED_INPUT.set(Boolean.TRUE);
    }

    public static boolean isCurrentInputConsumed() {
        return Boolean.TRUE.equals(CONSUMED_INPUT.get());
    }

    /**
     * Dispatches an {@code Attack.INPUT} ({@code onAttackInput}) event across the player's equipped
     * main-hand weapon, fighting style, attached abilities, socketed runes, and (when unconsumed) off-hand item.
     *
     * @param player        The acting player.
     * @param mainWeapon    Main-hand weapon stack.
     * @param offhandWeapon Off-hand weapon/shield stack (may be empty).
     * @param inputParams   Client-synced input parameters ({@code isJumping}, {@code isMounted}, etc.).
     * @return {@code true} if a listener handled and consumed the attack input.
     */
    public static boolean dispatchAttackInput(
            Player player,
            ItemStack mainWeapon,
            ItemStack offhandWeapon,
            Map<String, Object> inputParams
    ) {
        if (player == null) {
            return false;
        }
        boolean previousState = isCurrentInputConsumed();
        CONSUMED_INPUT.set(Boolean.FALSE);
        try {
            ItemStack activeMain = resolveActiveWeapon(player, mainWeapon);
            Map<String, Object> mergedParams = buildEventParameters(player, null, null, inputParams);
            Map<String, Object> mainParams = new HashMap<>(mergedParams);
            mainParams.put("isOffhand", false);
            CombatContext mainCtx = new CombatContext(player, null, null, activeMain, null, mainParams);

            dispatchForWeaponAndRunes(player, null, activeMain, null, CombatEventRegistry.ATTACK, EventPhase.INPUT, mainCtx, true);

            if (!isCurrentInputConsumed()
                    && offhandWeapon != null
                    && !offhandWeapon.isEmpty()
                    && !Boolean.TRUE.equals(inputParams.get("isMounted"))) {
                Map<String, Object> offParams = new HashMap<>(mergedParams);
                offParams.put("isOffhand", true);
                CombatContext offCtx = new CombatContext(player, null, null, offhandWeapon, null, offParams);
                dispatchWeaponSourcesOnly(player, null, offhandWeapon, null, CombatEventRegistry.ATTACK, EventPhase.INPUT, offCtx, true);
            }

            if (!isCurrentInputConsumed()) {
                dispatchEventEmitters(player, null, activeMain, mainCtx, CombatEventRegistry.ATTACK, EventPhase.INPUT, true);
            }

            return isCurrentInputConsumed();
        } finally {
            CONSUMED_INPUT.set(previousState);
        }
    }

    /**
     * Dispatches a combat event across the weapon step actions and attached rune actions.
     */
    public static void dispatch(Player player, Entity target, ItemStack weapon, WeaponComboStep step, EventDomain domain, EventPhase phase) {
        dispatch(player, target, weapon, step, domain, phase, Collections.emptyMap());
    }

    /**
     * Dispatches a combat event across the weapon step actions and attached rune actions,
     * supplying explicit named event parameters to the script execution context.
     *
     * @param player      The player performing the action.
     * @param target      The target entity (may be null).
     * @param weapon      The active weapon item stack.
     * @param step        The combo step definition (may be null).
     * @param domain      The combat domain of the event.
     * @param phase       The lifecycle phase of the event.
     * @param eventParams Named event parameters exposed to procedural scripts and {@code at <param>} scopes.
     */
    public static void dispatch(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
            EventDomain domain,
            EventPhase phase,
            Map<String, Object> eventParams
    ) {
        if (domain == null || phase == null) {
            return;
        }

        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);

        Map<String, Object> mergedParams = buildEventParameters(player, target, step, eventParams);
        CombatContext context = new CombatContext(player, target, null, activeWeapon, step, mergedParams);

        // 1. Resolve and execute legacy JSON actions
        Map<String, JsonObject> actions = resolveActions(player, step, activeWeapon, domain, phase);
        for (Map.Entry<String, JsonObject> actionEntry : actions.entrySet()) {
            ActionExecutor.executeAction(context, actionEntry.getKey(), actionEntry.getValue());
        }

        // 2. Dispatch compiled procedural ScriptEventBlocks
        executeScriptEventBlocks(player, target, activeWeapon, step, domain, phase, context);

        // 3. Dispatch global datapack event emitters
        dispatchEventEmitters(player, target, activeWeapon, context, domain, phase, false);
    }

    /**
     * Dispatches a unified blade/weapon impact event ({@code CombatEventRegistry.IMPACT} / {@code onImpact})
     * across the player's equipped combat items, fighting style, attached abilities, active ultimate,
     * socketed runes, and the active weapon trail resolved for the strike.
     *
     * @param player          The acting player.
     * @param target          The struck entity when {@code impactType == "entity"}, or {@code null} for terrain.
     * @param weapon          The striking weapon stack.
     * @param step            The active combo step (may be null).
     * @param trailOverrideId Optional explicit trail resource ID from the active swing/override.
     * @param impactParams    Typed {@code event.*} impact parameters ({@code impactType}, {@code hitPos}, {@code tipPos}, etc.).
     */
    public static void dispatchImpact(
            Player player,
            @Nullable Entity target,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId,
            Map<String, Object> impactParams
    ) {
        dispatchImpact(player, target, weapon, step, trailOverrideId, impactParams, null);
    }

    /**
     * Dispatches a discrete blade impact event ({@code onImpact}) to active weapon sources,
     * socketed runes, and the active weapon trail resolved for the strike with optional parameter overrides.
     *
     * @param player               The acting player.
     * @param target               The struck entity when {@code impactType == "entity"}, or {@code null} for terrain.
     * @param weapon               The striking weapon stack.
     * @param step                 The active combo step (may be null).
     * @param trailOverrideId      Optional explicit trail resource ID from the active swing/override.
     * @param impactParams         Typed {@code event.*} impact parameters ({@code impactType}, {@code hitPos}, {@code tipPos}, etc.).
     * @param packetParamOverrides Optional trail {@code param var} overrides synced from the client trigger.
     */
    public static void dispatchImpact(
            Player player,
            @Nullable Entity target,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId,
            Map<String, Object> impactParams,
            @Nullable Map<String, Object> packetParamOverrides
    ) {
        if (player == null) {
            return;
        }
        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);
        Map<String, Object> mergedParams = buildEventParameters(player, target, step, impactParams);
        CombatContext context = new CombatContext(player, target, null, activeWeapon, step, mergedParams);

        dispatch(player, target, activeWeapon, step, CombatEventRegistry.IMPACT, EventPhase.INSTANT, impactParams);

        ResourceLocation effectiveTrailId = resolveEffectiveTrailId(player, activeWeapon, step, trailOverrideId);
        if (effectiveTrailId != null) {
            TrailDefinition trail = TrailDefinitionLoader.INSTANCE.getTrail(effectiveTrailId);
            if (trail != null) {
                Map<String, Object> trailParamOverrides = resolveEffectiveTrailOverrides(
                        player, activeWeapon, step, effectiveTrailId, packetParamOverrides
                );
                dispatchSingleScriptableOwner(
                        player,
                        target,
                        activeWeapon,
                        context,
                        "trail_" + effectiveTrailId,
                        trail,
                        null,
                        CombatEventRegistry.IMPACT,
                        EventPhase.INSTANT,
                        false,
                        trailParamOverrides
                );
            }
        }
    }

    @Nullable
    private static Map<String, Object> resolveEffectiveTrailOverrides(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            ResourceLocation effectiveTrailId,
            @Nullable Map<String, Object> packetParamOverrides
    ) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (weapon != null && !weapon.isEmpty()) {
            CombatItem weaponItem = ItemHelper.resolveScriptStats(weapon, player);
            if (weaponItem != null
                    && weaponItem.handling != null
                    && weaponItem.handling.weaponVfx != null
                    && effectiveTrailId.equals(weaponItem.handling.weaponVfx.base_vfx)
                    && weaponItem.handling.weaponVfx.paramOverrides != null) {
                merged.putAll(weaponItem.handling.weaponVfx.paramOverrides);
            }
        }
        if (step != null && step.weaponVfx != null && step.weaponVfx.paramOverrides != null) {
            merged.putAll(step.weaponVfx.paramOverrides);
        }
        if (packetParamOverrides != null && !packetParamOverrides.isEmpty()) {
            merged.putAll(packetParamOverrides);
        }
        return merged.isEmpty() ? null : merged;
    }

    @Nullable
    private static ResourceLocation resolveEffectiveTrailId(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId
    ) {
        if (trailOverrideId != null) {
            return trailOverrideId;
        }
        if (step != null && step.weaponVfx != null && step.weaponVfx.base_vfx != null) {
            return step.weaponVfx.base_vfx;
        }
        if (weapon != null && !weapon.isEmpty()) {
            CombatItem weaponItem = ItemHelper.resolveScriptStats(weapon, player);
            if (weaponItem != null
                    && weaponItem.handling != null
                    && weaponItem.handling.weaponVfx != null
                    && weaponItem.handling.weaponVfx.base_vfx != null) {
                return weaponItem.handling.weaponVfx.base_vfx;
            }
        }
        return null;
    }

    /**
     * Dispatches a lifecycle combat event on a standalone ScriptableObject (such as a unified Ability).
     */
    public static void dispatchScriptableObject(
            Player player,
            Entity target,
            ItemStack weapon,
            ScriptableObject object,
            String sourceKey,
            EventDomain domain,
            EventPhase phase
    ) {
        dispatchScriptableObject(player, target, weapon, object, sourceKey, domain, phase, Collections.emptyMap());
    }

    /**
     * Dispatches a lifecycle combat event on a standalone ScriptableObject with explicit named event parameters.
     */
    public static void dispatchScriptableObject(
            Player player,
            Entity target,
            ItemStack weapon,
            ScriptableObject object,
            String sourceKey,
            EventDomain domain,
            EventPhase phase,
            Map<String, Object> eventParams
    ) {
        dispatchScriptableObject(player, target, weapon, object, sourceKey, domain, phase, eventParams, null);
    }

    /**
     * Dispatches a lifecycle combat event on a standalone ScriptableObject with optional parameter overrides.
     */
    public static void dispatchScriptableObject(
            Player player,
            Entity target,
            ItemStack weapon,
            ScriptableObject object,
            String sourceKey,
            EventDomain domain,
            EventPhase phase,
            Map<String, Object> eventParams,
            @Nullable Map<String, Object> paramOverrides
    ) {
        if (object == null || domain == null || phase == null || !object.getEventCapability().allowsDomain(domain)) {
            return;
        }

        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);

        Map<String, Object> mergedParams = buildEventParameters(player, target, null, eventParams);
        CombatContext context = new CombatContext(player, target, null, activeWeapon, null, mergedParams);

        dispatchSingleScriptableOwner(
                player,
                target,
                activeWeapon,
                context,
                sourceKey,
                object,
                null,
                domain,
                phase,
                false,
                paramOverrides
        );

        dispatchEventEmitters(player, target, activeWeapon, context, domain, phase, false);
    }

    private static void dispatchEventEmitters(
            @Nullable Player player,
            @Nullable Entity target,
            ItemStack weapon,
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
                stopOnConsumed ? CombatEventDispatcher::isCurrentInputConsumed : null,
                (emitter, emitterKey) -> dispatchAttachedAbilities(
                        player, target, weapon, context, emitterKey, emitter, null, domain, phase, stopOnConsumed)
        );
    }

    /**
     * Executes procedural ScriptEventBlocks compiled from .hns script definitions.
     */
    private static void executeScriptEventBlocks(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
            EventDomain domain,
            EventPhase phase,
            CombatContext context
    ) {
        dispatchForWeaponAndRunes(player, target, weapon, step, domain, phase, context, false);
    }

    private static void dispatchForWeaponAndRunes(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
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
                dispatchSingleScriptableOwner(
                        player,
                        target,
                        weapon,
                        context,
                        "move_" + step.moveId,
                        registeredMove,
                        null,
                        domain,
                        phase,
                        stopOnConsumed
                );
                if (stopOnConsumed && isCurrentInputConsumed()) {
                    return;
                }
            }
        }

        dispatchWeaponSourcesOnly(player, target, weapon, step, domain, phase, context, stopOnConsumed);
        if (stopOnConsumed && isCurrentInputConsumed()) {
            return;
        }

        for (ActiveAbilityInstance activeInstance : AbilityManager.getActiveAbilities(player)) {
            if (activeInstance.getAbility() == null) {
                continue;
            }
            String activeKey = (activeInstance.isUltimate() ? "ultimate_" : "ability_") + activeInstance.getId();
            dispatchSingleScriptableOwner(
                    player,
                    target,
                    weapon,
                    context,
                    activeKey,
                    activeInstance.getAbility(),
                    null,
                    domain,
                    phase,
                    stopOnConsumed,
                    activeInstance.getParamOverrides()
            );
            if (stopOnConsumed && isCurrentInputConsumed()) {
                return;
            }
        }

        PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (data != null) {
            List<ItemStack> runes = data.getAllRunes();
            for (int i = 0; i < runes.size(); i++) {
                if (stopOnConsumed && isCurrentInputConsumed()) {
                    return;
                }
                ItemStack runeStack = runes.get(i);
                if (!runeStack.isEmpty()) {
                    RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                    if (rune != null) {
                        String runeId = (rune.id() != null) ? rune.id().toString() : "unknown";
                        String baseSourceKey = "rune_slot_" + i + "_" + runeId;
                        if (rune.hasEventBlocks() && rune.getEventCapability().allowsDomain(domain)) {
                            executeMatchingBlocks(
                                    player,
                                    target,
                                    weapon,
                                    context,
                                    baseSourceKey,
                                    rune.id() != null ? rune.id().toString() : null,
                                    rune.eventBlocks(),
                                    rune.staticVariables(),
                                    rune.initialLocalVariables(),
                                    rune.persistentVariables(),
                                    rune.publicVariables(),
                                    domain,
                                    phase
                            );
                        }
                        if (stopOnConsumed && isCurrentInputConsumed()) {
                            return;
                        }
                        dispatchAttachedAbilities(player, target, weapon, context, baseSourceKey, rune, null, domain, phase, stopOnConsumed);
                    }
                }
            }
        }
    }

    private static void dispatchComboStepBlocks(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
            CombatContext context,
            EventDomain domain,
            EventPhase phase
    ) {
        Map<String, Object> stepStatics = collectEquippedWeaponStatics(player, weapon);
        String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
        executeMatchingBlocks(
                player,
                target,
                weapon,
                context,
                stepKey,
                null,
                step.getEventBlocks(),
                stepStatics,
                Collections.emptyMap(),
                Collections.emptyMap(),
                Collections.emptySet(),
                domain,
                phase
        );
    }

    private static Map<String, Object> collectEquippedWeaponStatics(Player player, ItemStack weapon) {
        Map<String, Object> statics = new HashMap<>();
        for (ResolvedWeaponSource source : resolveEquippedWeaponObjects(player, weapon)) {
            if (source.object().getStaticVariables() != null) {
                statics.putAll(source.object().getStaticVariables());
            }
        }
        return statics;
    }

    private static void dispatchWeaponSourcesOnly(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
            EventDomain domain,
            EventPhase phase,
            CombatContext context,
            boolean stopOnConsumed
    ) {
        Set<ResourceLocation> dispatchedAbilityIds = new HashSet<>();
        for (ResolvedWeaponSource weaponSource : resolveEquippedWeaponObjects(player, weapon)) {
            if (stopOnConsumed && isCurrentInputConsumed()) {
                return;
            }
            dispatchSingleScriptableOwner(
                    player,
                    target,
                    weapon,
                    context,
                    weaponSource.sourceKey(),
                    weaponSource.object(),
                    dispatchedAbilityIds,
                    domain,
                    phase,
                    stopOnConsumed
            );
        }
    }

    private static void dispatchSingleScriptableOwner(
            Player player,
            Entity target,
            ItemStack weapon,
            CombatContext context,
            String sourceKey,
            ScriptableObject owner,
            @Nullable Set<ResourceLocation> dispatchedAbilityIds,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed
    ) {
        dispatchSingleScriptableOwner(
                player, target, weapon, context, sourceKey, owner,
                dispatchedAbilityIds, domain, phase, stopOnConsumed, null
        );
    }

    private static void dispatchSingleScriptableOwner(
            Player player,
            Entity target,
            ItemStack weapon,
            CombatContext context,
            String sourceKey,
            ScriptableObject owner,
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
     * Executes procedural event blocks from all {@link Ability} instances attached to a parent {@link ScriptableObject}.
     */
    private static void dispatchAttachedAbilities(
            Player player,
            Entity target,
            ItemStack weapon,
            CombatContext context,
            String baseSourceKey,
            ScriptableObject owner,
            @Nullable Set<ResourceLocation> dispatchedAbilityIds,
            EventDomain domain,
            EventPhase phase,
            boolean stopOnConsumed
    ) {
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
                        player,
                        target,
                        weapon,
                        context,
                        abilitySourceKey,
                        abilityId != null ? abilityId.toString() : null,
                        ability.getEventBlocks(),
                        effectiveStatics,
                        ability.getInitialLocalVariables(),
                        ability.getPersistentVariables(),
                        ability.getPublicVariables(),
                        domain,
                        phase
                );
            }
        }
    }

    private static Map<String, Object> buildAbilityInstanceStatics(
            Ability ability,
            AbilitiesComponent.AbilityEntry entry
    ) {
        Map<String, Object> statics = new HashMap<>(ability.getStaticVariables());
        Map<String, Object> declaredParams = ability.getDeclaredParameters();
        if (declaredParams != null && !declaredParams.isEmpty()) {
            statics.putAll(declaredParams);
        }
        if (entry != null && entry.parameters() != null && !entry.parameters().isEmpty()) {
            statics.putAll(entry.parameters());
        }
        return statics;
    }

    /**
     * Collects legacy JSON actions from all {@link Ability} instances attached to a parent {@link ScriptableObject}.
     */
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

    /**
     * Checks whether any active weapon/style/ability/emitter source declares scripted hold
     * ({@code onAttackHoldStart}, {@code onAttackHolding}, {@code onAttackHoldRelease}) listeners.
     */
    public static boolean hasScriptedHoldListeners(@Nullable Player player, ItemStack weapon) {
        if (player == null) {
            return false;
        }
        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);
        for (ResolvedWeaponSource src : resolveEquippedWeaponObjects(player, activeWeapon)) {
            if (ownerHasChargeEvent(src.object()) || attachedAbilitiesHaveChargeEvent(src.object())) {
                return true;
            }
        }
        for (ActiveAbilityInstance instance : AbilityManager.getActiveAbilities(player)) {
            if (ownerHasChargeEvent(instance.getAbility()) || attachedAbilitiesHaveChargeEvent(instance.getAbility())) {
                return true;
            }
        }
        PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (runeData != null) {
            for (ItemStack runeStack : runeData.getAllRunes()) {
                if (!runeStack.isEmpty()) {
                    RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                    if (ownerHasChargeEvent(rune) || attachedAbilitiesHaveChargeEvent(rune)) {
                        return true;
                    }
                }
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
     * Checks whether holding the attack button should enter the generic hold loop,
     * either via a legacy step {@code onPowerAttack} block or via scripted {@code Charge} event listeners.
     */
    public static boolean hasHoldListeners(@Nullable Player player, ItemStack weapon, @Nullable WeaponComboStep legacyStep) {
        if (legacyStep != null) {
            return true;
        }
        return hasScriptedHoldListeners(player, weapon);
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

    /**
     * Dispatches {@code Charge.PRE} ({@code onAttackHoldStart} / {@code onChargeStart}) across
     * all equipped combat sources and optional legacy charging step.
     */
    public static boolean dispatchHoldStart(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Object> extraParams
    ) {
        return dispatchHoldLifecycle(player, weapon, step, EventPhase.PRE, extraParams);
    }

    /**
     * Dispatches {@code Charge.POST} ({@code onAttackHoldRelease} / {@code onChargeRelease}) across
     * all equipped combat sources and optional legacy charging step.
     */
    public static boolean dispatchHoldRelease(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Object> extraParams
    ) {
        return dispatchHoldLifecycle(player, weapon, step, EventPhase.POST, extraParams);
    }

    private static boolean dispatchHoldLifecycle(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            EventPhase phase,
            Map<String, Object> extraParams
    ) {
        if (player == null || phase == null) {
            return false;
        }
        boolean previousState = isCurrentInputConsumed();
        CONSUMED_INPUT.set(Boolean.FALSE);
        try {
            ItemStack activeWeapon = resolveActiveWeapon(player, weapon);
            Map<String, Object> mergedParams = buildEventParameters(player, null, step, extraParams);
            CombatContext context = new CombatContext(player, null, null, activeWeapon, step, mergedParams);

            Map<String, JsonObject> actions = resolveActions(player, step, activeWeapon, CombatEventRegistry.CHARGE, phase);
            for (Map.Entry<String, JsonObject> entry : actions.entrySet()) {
                ActionExecutor.executeAction(context, entry.getKey(), entry.getValue());
                if (isCurrentInputConsumed()) {
                    return true;
                }
            }

            dispatchForWeaponAndRunes(player, null, activeWeapon, step, CombatEventRegistry.CHARGE, phase, context, true);
            if (!isCurrentInputConsumed()) {
                dispatchEventEmitters(player, null, activeWeapon, context, CombatEventRegistry.CHARGE, phase, true);
            }
            return isCurrentInputConsumed();
        } finally {
            CONSUMED_INPUT.set(previousState);
        }
    }

    /**
     * Dispatches continuous {@code Charge.DURING} ({@code onAttackHolding} / {@code onCharging}) actions and AST blocks
     * for an active hold state, respecting per-action {@code intervalTicks} timers.
     */
    public static void dispatchChargingTick(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Integer> actionTimers,
            int chargeTicks,
            boolean isInitial
    ) {
        dispatchHoldTick(player, weapon, step, actionTimers, chargeTicks, isInitial, Collections.emptyMap());
    }

    /**
     * Dispatches continuous {@code Charge.DURING} ({@code onAttackHolding} / {@code onCharging}) actions and AST blocks
     * across legacy steps, equipped weapons, active/redirected FightStyles, attached abilities, active abilities,
     * runes, and global event emitters.
     */
    public static void dispatchHoldTick(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Integer> actionTimers,
            int holdTicks,
            boolean isInitial,
            Map<String, Object> extraParams
    ) {
        if (player == null || actionTimers == null) {
            return;
        }
        boolean previousState = isCurrentInputConsumed();
        CONSUMED_INPUT.set(Boolean.FALSE);
        try {
            ItemStack activeWeapon = resolveActiveWeapon(player, weapon);
            Map<String, Object> baseExtra = new HashMap<>();
            if (extraParams != null) {
                baseExtra.putAll(extraParams);
            }
            baseExtra.put("chargeTicks", Math.max(0, holdTicks));
            baseExtra.put("holdTicks", Math.max(0, holdTicks));
            Map<String, Object> mergedParams = buildEventParameters(player, null, step, baseExtra);
            CombatContext combatContext = new CombatContext(player, null, null, activeWeapon, step, mergedParams);
            Map<String, Object> fallbackStatics = collectEquippedWeaponStatics(player, activeWeapon);

            // 1. Legacy step actions & AST blocks
            if (step != null) {
                Map<String, JsonObject> legacyActions = resolveActions(player, step, activeWeapon, CombatEventRegistry.CHARGE, EventPhase.DURING);
                for (Map.Entry<String, JsonObject> entry : legacyActions.entrySet()) {
                    executeIntervalAction(
                            combatContext, null, "step_" + entry.getKey(),
                            entry.getKey(), ActionParams.fromJson(entry.getValue()),
                            actionTimers, isInitial
                    );
                    if (isCurrentInputConsumed()) {
                        return;
                    }
                }
                if (step.hasEventBlocks()) {
                    String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
                    executeIntervalEventBlocks(
                            player, activeWeapon, combatContext, stepKey,
                            null,
                            step.getEventBlocks(), fallbackStatics,
                            Collections.emptyMap(), Collections.emptyMap(),
                            Collections.emptySet(),
                            actionTimers, mergedParams, isInitial
                    );
                    if (isCurrentInputConsumed()) {
                        return;
                    }
                }
            }

            // 2. Equipped weapon + active/redirected FightStyle + attached abilities
            Set<ResourceLocation> dispatchedAbilityIds = new HashSet<>();
            for (ResolvedWeaponSource source : resolveEquippedWeaponObjects(player, activeWeapon)) {
                ScriptableObject owner = source.object();
                if (owner != null && owner.hasEventBlocks() && owner.getEventCapability().allowsDomain(CombatEventRegistry.CHARGE)) {
                    executeIntervalEventBlocks(
                            player, activeWeapon, combatContext, source.sourceKey(),
                            owner.getId() != null ? owner.getId().toString() : null,
                            owner.getEventBlocks(), owner.getStaticVariables(),
                            owner.getInitialLocalVariables(), owner.getPersistentVariables(),
                            owner.getPublicVariables(),
                            actionTimers, mergedParams, isInitial
                    );
                    if (isCurrentInputConsumed()) {
                        return;
                    }
                }
                if (owner != null) {
                    dispatchAttachedIntervalAbilities(
                            player, activeWeapon, combatContext, source.sourceKey(), owner,
                            dispatchedAbilityIds, actionTimers, mergedParams, isInitial
                    );
                    if (isCurrentInputConsumed()) {
                        return;
                    }
                }
            }

            // 3. Active timed abilities / ultimates
            for (ActiveAbilityInstance activeInstance : AbilityManager.getActiveAbilities(player)) {
                Ability activeAbility = activeInstance.getAbility();
                if (activeAbility == null || !activeAbility.hasEventBlocks()) {
                    continue;
                }
                String activeKey = (activeInstance.isUltimate() ? "ultimate_" : "ability_") + activeInstance.getId();
                Map<String, Object> effectiveStatics = new HashMap<>(activeAbility.getStaticVariables());
                effectiveStatics.putAll(activeAbility.getDeclaredParameters());
                if (activeInstance.getParamOverrides() != null) {
                    effectiveStatics.putAll(activeInstance.getParamOverrides());
                }
                executeIntervalEventBlocks(
                        player, activeWeapon, combatContext, activeKey,
                        activeAbility.getId() != null ? activeAbility.getId().toString() : null,
                        activeAbility.getEventBlocks(), effectiveStatics,
                        activeAbility.getInitialLocalVariables(), activeAbility.getPersistentVariables(),
                        activeAbility.getPublicVariables(),
                        actionTimers, mergedParams, isInitial
                );
                if (isCurrentInputConsumed()) {
                    return;
                }
            }

            // 4. Socketed runes & their attached abilities
            PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            if (runeData != null) {
                List<ItemStack> runes = runeData.getAllRunes();
                for (int i = 0; i < runes.size(); i++) {
                    ItemStack runeStack = runes.get(i);
                    if (runeStack.isEmpty()) {
                        continue;
                    }
                    RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                    if (rune != null) {
                        String runeId = rune.id() != null ? rune.id().toString() : "unknown";
                        String runeKey = "rune_slot_" + i + "_" + runeId;
                        if (rune.hasEventBlocks()) {
                            executeIntervalEventBlocks(
                                    player, activeWeapon, combatContext, runeKey,
                                    rune.id() != null ? rune.id().toString() : null,
                                    rune.eventBlocks(), rune.staticVariables(),
                                    rune.initialLocalVariables(), rune.persistentVariables(),
                                    rune.publicVariables(),
                                    actionTimers, mergedParams, isInitial
                            );
                            if (isCurrentInputConsumed()) {
                                return;
                            }
                        }
                        dispatchAttachedIntervalAbilities(
                                player, activeWeapon, combatContext, runeKey, rune,
                                dispatchedAbilityIds, actionTimers, mergedParams, isInitial
                        );
                        if (isCurrentInputConsumed()) {
                            return;
                        }
                    }
                }
            }

            // 5. Global event emitters
            for (EventEmitterDefinition emitter : EventEmitterLoader.INSTANCE.getOrderedEmitters()) {
                if (emitter == null) {
                    continue;
                }
                String emitterKey = "emitter_" + (emitter.getId() != null ? emitter.getId() : "unknown");
                if (emitter.hasEventBlocks()) {
                    executeIntervalEventBlocks(
                            player, activeWeapon, combatContext, emitterKey,
                            emitter.getId() != null ? emitter.getId().toString() : null,
                            emitter.getEventBlocks(), emitter.getStaticVariables(),
                            emitter.getInitialLocalVariables(), emitter.getPersistentVariables(),
                            emitter.getPublicVariables(),
                            actionTimers, mergedParams, isInitial
                    );
                    if (isCurrentInputConsumed()) {
                        return;
                    }
                }
                dispatchAttachedIntervalAbilities(
                        player, activeWeapon, combatContext, emitterKey, emitter,
                        null, actionTimers, mergedParams, isInitial
                );
                if (isCurrentInputConsumed()) {
                    return;
                }
            }
        } finally {
            CONSUMED_INPUT.set(previousState);
        }
    }

    private static void dispatchAttachedIntervalAbilities(
            Player player,
            ItemStack activeWeapon,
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
                Map<String, Object> effectiveStatics = buildAbilityInstanceStatics(ability, entry);
                executeIntervalEventBlocks(
                        player, activeWeapon, combatContext, abilitySourceKey,
                        abilityId != null ? abilityId.toString() : null,
                        ability.getEventBlocks(), effectiveStatics,
                        ability.getInitialLocalVariables(), ability.getPersistentVariables(),
                        ability.getPublicVariables(),
                        actionTimers, mergedParams, isInitial
                );
                if (isCurrentInputConsumed()) {
                    return;
                }
            }
        }
    }

    private static void executeIntervalEventBlocks(
            Player player,
            ItemStack activeWeapon,
            CombatContext combatContext,
            String sourceKey,
            @Nullable String publicScope,
            Map<String, ScriptEventBlock> blocksMap,
            Map<String, Object> staticVars,
            Map<String, Object> initialLocalVars,
            Map<String, Object> persistentDefaults,
            @Nullable Set<String> publicVarNames,
            Map<String, Integer> actionTimers,
            Map<String, Object> mergedParams,
            boolean isInitial
    ) {
        if (blocksMap == null || blocksMap.isEmpty()) {
            return;
        }
        for (Map.Entry<String, ScriptEventBlock> entry : blocksMap.entrySet()) {
            String eventKey = entry.getKey();
            CombatEventTrigger trigger = CombatEventParser.parse(eventKey);
            if (trigger == null || !trigger.matches(CombatEventRegistry.CHARGE, EventPhase.DURING)) {
                continue;
            }
            if (!CombatCadenceManager.testAndAdvance(player, sourceKey + ":" + eventKey, trigger.everyCount(), trigger.chance())) {
                continue;
            }

            ScriptExecutionContext scriptContext = new ScriptExecutionContext(
                    player,
                    null,
                    activeWeapon,
                    player.level(),
                    combatContext,
                    sourceKey,
                    publicScope,
                    mergedParams,
                    staticVars,
                    initialLocalVars,
                    persistentDefaults,
                    publicVarNames
            );

            try {
                executeIntervalStatementList(
                        entry.getValue().getStatements(),
                        scriptContext,
                        combatContext,
                        sourceKey + ":" + eventKey,
                        actionTimers,
                        isInitial
                );
            } finally {
                scriptContext.flushPersistentVariables();
            }
            if (isCurrentInputConsumed()) {
                return;
            }
        }
    }

    private static void executeIntervalStatementList(
            List<ScriptStatement> statements,
            ScriptExecutionContext scriptContext,
            CombatContext combatContext,
            String keyPrefix,
            Map<String, Integer> actionTimers,
            boolean isInitial
    ) {
        if (statements == null || statements.isEmpty()) {
            return;
        }
        for (int i = 0; i < statements.size(); i++) {
            if (scriptContext.isReturned() || isCurrentInputConsumed()) {
                return;
            }
            ScriptStatement stmt = statements.get(i);
            if (stmt instanceof ScriptStatement.ActionStatement action) {
                ActionParams actionParams = action.evaluateParams(scriptContext);
                String timerKey = "ast:" + keyPrefix + ":" + i + ":" + action.actionName();
                executeIntervalAction(combatContext, scriptContext, timerKey, action.actionName(), actionParams, actionTimers, isInitial);
            } else if (stmt instanceof ScriptStatement.IfStatement ifStmt) {
                if (ScriptExecutionContext.toBoolean(ifStmt.condition().evaluate(scriptContext))) {
                    executeIntervalStatementList(ifStmt.thenBranch(), scriptContext, combatContext, keyPrefix + ":if" + i, actionTimers, isInitial);
                } else {
                    boolean matched = false;
                    if (ifStmt.elseIfBranches() != null) {
                        for (int b = 0; b < ifStmt.elseIfBranches().size(); b++) {
                            var branch = ifStmt.elseIfBranches().get(b);
                            if (ScriptExecutionContext.toBoolean(branch.condition().evaluate(scriptContext))) {
                                executeIntervalStatementList(branch.statements(), scriptContext, combatContext, keyPrefix + ":ei" + i + "_" + b, actionTimers, isInitial);
                                matched = true;
                                break;
                            }
                        }
                    }
                    if (!matched && ifStmt.elseBranch() != null) {
                        executeIntervalStatementList(ifStmt.elseBranch(), scriptContext, combatContext, keyPrefix + ":el" + i, actionTimers, isInitial);
                    }
                }
            } else {
                stmt.execute(scriptContext);
            }
        }
    }

    private static void executeIntervalAction(
            CombatContext combatContext,
            @Nullable ScriptExecutionContext scriptContext,
            String timerKey,
            String actionName,
            ActionParams actionParams,
            Map<String, Integer> actionTimers,
            boolean isInitial
    ) {
        if (isInitial) {
            ActionExecutor.executeAction(combatContext, actionName, actionParams);
            actionTimers.put(timerKey, ActionExecutor.resolveActionInterval(actionParams));
        } else {
            int timer = actionTimers.getOrDefault(timerKey, 0) - 1;
            if (timer <= 0) {
                ActionExecutor.executeAction(combatContext, actionName, actionParams);
                timer = ActionExecutor.resolveActionInterval(actionParams);
            }
            actionTimers.put(timerKey, timer);
        }
    }

    /**
     * Matches event triggers against active combat domain and phase, checking cadences and executing statements.
     */
    private static void executeMatchingBlocks(
            Player player,
            Entity target,
            ItemStack weapon,
            CombatContext combatContext,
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
                combatContext,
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

    /**
     * Resolves and aggregates all legacy actions matching the target domain and phase
     * from the player's equipped runes, weapon step, and attached rune.
     *
     * @param player The acting player (may be null).
     * @param step   The combo step definition.
     * @param weapon The active weapon stack.
     * @param domain The target combat domain.
     * @param phase  The target lifecycle phase.
     * @return Aggregated map of action identifiers to parameter JsonObjects.
     */
    public static Map<String, JsonObject> resolveActions(Player player, WeaponComboStep step, ItemStack weapon, EventDomain domain, EventPhase phase) {
        Map<String, JsonObject> result = new HashMap<>();

        if (step != null && step.events != null && !step.hasEventBlocks()) {
            String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
            collectMatchingActions(player, stepKey, step.events, domain, phase, result);
        }

        if (player != null) {
            for (ResolvedWeaponSource weaponSource : resolveEquippedWeaponObjects(player, weapon)) {
                ScriptableObject owner = weaponSource.object();
                if (owner.hasEvents() && !owner.hasEventBlocks()) {
                    collectMatchingActions(player, weaponSource.sourceKey(), owner.getEvents(), domain, phase, result);
                }
                collectAttachedAbilityActions(player, weaponSource.sourceKey(), owner, domain, phase, result);
            }

            PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            if (data != null) {
                List<ItemStack> runes = data.getAllRunes();
                for (int i = 0; i < runes.size(); i++) {
                    ItemStack runeStack = runes.get(i);
                    if (!runeStack.isEmpty()) {
                        RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                        if (rune != null) {
                            String runeId = (rune.id() != null) ? rune.id().toString() : "unknown";
                            String baseSourceKey = "rune_slot_" + i + "_" + runeId;
                            if (rune.events() != null && !rune.hasEventBlocks()) {
                                collectMatchingActions(player, baseSourceKey, rune.events(), domain, phase, result);
                            }
                            collectAttachedAbilityActions(player, baseSourceKey, rune, domain, phase, result);
                        }
                    }
                }
            }
        }

        return result;
    }

    /**
     * Overload for backwards compatibility when player context is absent.
     */
    public static Map<String, JsonObject> resolveActions(WeaponComboStep step, ItemStack weapon, EventDomain domain, EventPhase phase) {
        return resolveActions(null, step, weapon, domain, phase);
    }

    /**
     * Helper overload defaulting the active weapon to the player's main hand item.
     *
     * @param player The player performing the action.
     * @param target The target entity (may be null).
     * @param step   The combo step definition.
     * @param domain The combat domain.
     * @param phase  The lifecycle phase.
     */
    public static void dispatch(Player player, Entity target, WeaponComboStep step, EventDomain domain, EventPhase phase) {
        ItemStack weapon = player != null ? player.getMainHandItem() : null;
        dispatch(player, target, weapon, step, domain, phase);
    }

    /**
     * Helper overload accepting a raw or legacy event string (e.g. "onAttackHit", "onCharging").
     *
     * @param player          The player performing the action.
     * @param target          The target entity.
     * @param step            The combo step definition.
     * @param rawOrLegacyName The raw event string.
     */
    public static void dispatch(Player player, Entity target, WeaponComboStep step, String rawOrLegacyName) {
        CombatEventTrigger trigger = CombatEventParser.parse(rawOrLegacyName);
        if (trigger != null) {
            dispatch(player, target, step, trigger.domain(), trigger.phase());
        }
    }

    /**
     * Collects actions from an event map that match the target domain and phase,
     * evaluating cadence conditions against the player.
     */
    private static void collectMatchingActions(Player player, String sourceKey, Map<String, Map<String, JsonObject>> eventsMap, EventDomain domain, EventPhase phase, Map<String, JsonObject> accumulator) {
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

    /**
     * Builds the unified event parameter map exposed to both AST event scripts and legacy action executors.
     * Caller-provided {@code extraParams} take precedence over default bindings (e.g. overriding {@code attacker}
     * on defensive events).
     */
    private static Map<String, Object> buildEventParameters(
            Player player,
            Entity target,
            WeaponComboStep step,
            Map<String, Object> extraParams
    ) {
        Map<String, Object> params = new HashMap<>();
        if (player != null) {
            params.put("player", player);
            params.put("attacker", player);
            params.put("fallDistance", (double) player.fallDistance);
            params.put("onGround", player.onGround());
            params.put("isJumping", !player.onGround());
            params.put("distanceToGround", CombatHelper.getDistanceToGround(player, 32.0));
            params.put("comboIndex", PlayerHelper.getComboIndex(player));
            params.put("isDualWielding", ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem()));
            params.put("energy", CombatResourceHelper.getCurrent(player, "hackersandslashers:energy"));
        }
        if (target != null) {
            params.put("target", target);
            if (target instanceof LivingEntity living) {
                double health = living.getHealth();
                double maxHealth = Math.max(1.0, living.getMaxHealth());
                double missingPct = Math.max(0.0, Math.min(1.0, (maxHealth - health) / maxHealth));
                params.put("targetHealth", health);
                params.put("targetMaxHealth", maxHealth);
                params.put("targetMissingHealthPct", missingPct);
            }
        }
        if (step != null) {
            params.put("step", step);
            params.put("attackTag", step.tag != null ? step.tag : "");
            params.put("isPowerAttack", Boolean.TRUE.equals(step.isPowerAttack));
        }
        if (extraParams != null && !extraParams.isEmpty()) {
            params.putAll(extraParams);
        }
        return params;
    }

    private static ItemStack resolveActiveWeapon(Player player, ItemStack weapon) {
        if (weapon != null && !weapon.isEmpty()) {
            return weapon;
        }
        return player != null ? player.getMainHandItem() : null;
    }

    private record ResolvedWeaponSource(String sourceKey, ScriptableObject object) {
    }

    private static List<ResolvedWeaponSource> resolveEquippedWeaponObjects(Player player, ItemStack weapon) {
        if (player == null || weapon == null || weapon.isEmpty()) {
            return Collections.emptyList();
        }
        CombatItem weaponItem = ItemHelper.resolveScriptStats(weapon, player);
        if (weaponItem == null) {
            return Collections.emptyList();
        }

        List<ResolvedWeaponSource> sources = new ArrayList<>(2);
        Set<ScriptableObject> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        String itemKey = BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString();

        visited.add(weaponItem);

        ResourceLocation redirectedId = FightStyleManager.getRedirectedStyle(player);
        ResourceLocation styleId = redirectedId;
        if (styleId == null && weaponItem.fightstyle != null && !weaponItem.fightstyle.isBlank()) {
            styleId = weaponItem.fightstyle.contains(":")
                    ? ResourceLocation.parse(weaponItem.fightstyle)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, weaponItem.fightstyle);
        }
        FightStyle resolvedStyle = styleId != null ? FightStyleLoader.INSTANCE.getStyle(styleId) : null;

        // When a FightStyle redirection is active, evaluate the redirected style first so its hold/input hooks can consume defaults cleanly.
        if (redirectedId != null && resolvedStyle != null && visited.add(resolvedStyle)) {
            sources.add(new ResolvedWeaponSource("fightstyle_" + styleId, resolvedStyle));
            sources.add(new ResolvedWeaponSource("weapon_" + itemKey, weaponItem));
        } else {
            sources.add(new ResolvedWeaponSource("weapon_" + itemKey, weaponItem));
            if (resolvedStyle != null && visited.add(resolvedStyle)) {
                sources.add(new ResolvedWeaponSource("fightstyle_" + styleId, resolvedStyle));
            }
        }
        return sources;
    }
}
