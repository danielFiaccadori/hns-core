package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.events.CombatEventTrigger;
import net.dndats.hackersandslashers.scripting.events.EventDomain;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Central event dispatcher responsible for routing combat lifecycle events
 * to weapon presets and socketed runes.
 * Executes both legacy JSON action configurations and compiled procedural ScriptEventBlocks.
 */
public class CombatEventDispatcher {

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
    }

    /**
     * Dispatches a lifecycle combat event on a standalone ScriptableObject (such as an Ability or UltimateAbility).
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
        if (object == null || domain == null || phase == null) {
            return;
        }

        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);

        Map<String, Object> mergedParams = buildEventParameters(player, target, null, eventParams);
        CombatContext context = new CombatContext(player, target, null, activeWeapon, null, mergedParams);

        // 1. Resolve and execute legacy JSON actions if present
        if (object.hasEvents() && !object.getEvents().isEmpty() && !object.hasEventBlocks()) {
            Map<String, JsonObject> actions = new HashMap<>();
            collectMatchingActions(player, sourceKey, object.getEvents(), domain, phase, actions);
            for (Map.Entry<String, JsonObject> actionEntry : actions.entrySet()) {
                ActionExecutor.executeAction(context, actionEntry.getKey(), actionEntry.getValue());
            }
        }

        // 2. Dispatch compiled procedural ScriptEventBlocks
        if (object.hasEventBlocks()) {
            executeMatchingBlocks(
                    player,
                    target,
                    activeWeapon,
                    context,
                    sourceKey,
                    object.getEventBlocks(),
                    object.getStaticVariables(),
                    object.getInitialLocalVariables(),
                    object.getPersistentVariables().keySet(),
                    domain,
                    phase
            );
        }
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
        if (player != null) {
            for (ResolvedWeaponSource weaponSource : resolveEquippedWeaponObjects(player, weapon)) {
                ScriptableObject owner = weaponSource.object();
                if (owner.hasEventBlocks()) {
                    executeMatchingBlocks(
                            player,
                            target,
                            weapon,
                            context,
                            weaponSource.sourceKey(),
                            owner.getEventBlocks(),
                            owner.getStaticVariables(),
                            owner.getInitialLocalVariables(),
                            owner.getPersistentVariables().keySet(),
                            domain,
                            phase
                    );
                }
                dispatchAttachedAbilities(player, target, weapon, context, weaponSource.sourceKey(), owner, domain, phase);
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
                            if (rune.hasEventBlocks()) {
                                executeMatchingBlocks(
                                        player,
                                        target,
                                        weapon,
                                        context,
                                        baseSourceKey,
                                        rune.eventBlocks(),
                                        rune.staticVariables(),
                                        rune.initialLocalVariables(),
                                        rune.persistentVariables().keySet(),
                                        domain,
                                        phase
                                );
                            }
                            dispatchAttachedAbilities(player, target, weapon, context, baseSourceKey, rune, domain, phase);
                        }
                    }
                }
            }
        }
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
            EventDomain domain,
            EventPhase phase
    ) {
        for (ResourceLocation abilityId : owner.getAttachedAbilityIds()) {
            Ability ability = AbilityLoader.INSTANCE.getAbility(abilityId);
            if (ability != null && ability.hasEventBlocks()) {
                String abilitySourceKey = baseSourceKey + ":" + abilityId;
                executeMatchingBlocks(
                        player,
                        target,
                        weapon,
                        context,
                        abilitySourceKey,
                        ability.getEventBlocks(),
                        ability.getStaticVariables(),
                        ability.getInitialLocalVariables(),
                        ability.getPersistentVariables().keySet(),
                        domain,
                        phase
                );
            }
        }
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
        for (ResourceLocation abilityId : owner.getAttachedAbilityIds()) {
            Ability ability = AbilityLoader.INSTANCE.getAbility(abilityId);
            if (ability != null && ability.hasEvents() && !ability.hasEventBlocks()) {
                collectMatchingActions(player, baseSourceKey + ":" + abilityId, ability.getEvents(), domain, phase, accumulator);
            }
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
            Map<String, ScriptEventBlock> blocksMap,
            Map<String, Object> staticVars,
            Map<String, Object> initialVars,
            Set<String> persistentVarNames,
            EventDomain domain,
            EventPhase phase
    ) {
        if (blocksMap == null || blocksMap.isEmpty()) {
            return;
        }

        for (Map.Entry<String, ScriptEventBlock> entry : blocksMap.entrySet()) {
            String eventKey = entry.getKey();
            CombatEventTrigger trigger = CombatEventParser.parse(eventKey);
            if (trigger != null && trigger.matches(domain, phase)) {
                String trackerKey = sourceKey + ":" + eventKey;
                if (CombatCadenceManager.testAndAdvance(player, trackerKey, trigger.everyCount(), trigger.chance())) {
                    ScriptExecutionContext scriptContext = new ScriptExecutionContext(
                            player,
                            target,
                            weapon,
                            player != null ? player.level() : (target != null ? target.level() : null),
                            combatContext,
                            sourceKey,
                            combatContext != null ? combatContext.parameters() : Collections.emptyMap(),
                            staticVars,
                            persistentVarNames
                    );

                    if (initialVars != null) {
                        for (Map.Entry<String, Object> initEntry : initialVars.entrySet()) {
                            if (scriptContext.getVariable(initEntry.getKey()) == null) {
                                scriptContext.setVariable(initEntry.getKey(), initEntry.getValue());
                            }
                        }
                    }

                    entry.getValue().execute(scriptContext);
                }
            }
        }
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

        if (step != null && step.events != null) {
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
                            if (rune.events() != null) {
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
        }
        if (target != null) {
            params.put("target", target);
        }
        if (step != null) {
            params.put("step", step);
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
        sources.add(new ResolvedWeaponSource("weapon_" + itemKey, weaponItem));

        ResourceLocation styleId = FightStyleManager.getRedirectedStyle(player);
        if (styleId == null && weaponItem.fightstyle != null && !weaponItem.fightstyle.isBlank()) {
            styleId = weaponItem.fightstyle.contains(":")
                    ? ResourceLocation.parse(weaponItem.fightstyle)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, weaponItem.fightstyle);
        }
        if (styleId != null) {
            FightStyle style = FightStyleLoader.INSTANCE.getStyle(styleId);
            if (style != null && visited.add(style)) {
                sources.add(new ResolvedWeaponSource("fightstyle_" + styleId, style));
            }
        }
        return sources;
    }
}
