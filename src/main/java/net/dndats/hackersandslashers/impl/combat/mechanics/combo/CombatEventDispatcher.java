package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.datapacks.enums.EventPhase;
import net.dndats.hackersandslashers.datapacks.models.CombatEventTrigger;
import net.dndats.hackersandslashers.datapacks.models.EventDomain;
import net.dndats.hackersandslashers.datapacks.models.RuneDefinition;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.manager.CombatCadenceManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central event dispatcher responsible for routing combat lifecycle events
 * to weapon presets and socketed runes.
 */
public class CombatEventDispatcher {

    /**
     * Dispatches a combat event across the weapon step actions and attached rune actions.
     *
     * @param player The player performing the action.
     * @param target The target entity (may be null).
     * @param weapon The active weapon item stack.
     * @param step   The combo step definition (may be null).
     * @param domain The combat domain of the event.
     * @param phase  The lifecycle phase of the event.
     */
    public static void dispatch(Player player, Entity target, ItemStack weapon, WeaponComboStep step, EventDomain domain, EventPhase phase) {
        if (domain == null || phase == null) {
            return;
        }

        ItemStack activeWeapon = (weapon != null && !weapon.isEmpty())
                ? weapon
                : (player != null ? player.getMainHandItem() : ItemStack.EMPTY);

        CombatContext context = new CombatContext(player, target, activeWeapon, step);
        Map<String, JsonObject> actions = resolveActions(player, step, activeWeapon, domain, phase);

        for (Map.Entry<String, JsonObject> actionEntry : actions.entrySet()) {
            ActionExecutor.executeAction(context, actionEntry.getKey(), actionEntry.getValue());
        }
    }

    /**
     * Resolves and aggregates all actions matching the target domain and phase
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

        if (step != null && step.attackEvents != null) {
            String stepKey = "step_" + (step.moveId != null ? step.moveId : "default");
            collectMatchingActions(player, stepKey, step.attackEvents, domain, phase, result);
        }

        if (player != null) {
            PlayerRuneData data = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            if (data != null) {
                List<ItemStack> runes = data.getAllRunes();
                for (int i = 0; i < runes.size(); i++) {
                    ItemStack runeStack = runes.get(i);
                    if (!runeStack.isEmpty()) {
                        RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                        if (rune != null && rune.attackEvents() != null) {
                            String runeId = (rune.id() != null) ? rune.id().toString() : "unknown";
                            collectMatchingActions(player, "rune_slot_" + i + "_" + runeId, rune.attackEvents(), domain, phase, result);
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
        ItemStack weapon = player != null ? player.getMainHandItem() : ItemStack.EMPTY;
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
}
