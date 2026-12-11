package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.events.AttackEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.events.ChargeEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventPipeline;
import net.dndats.hackersandslashers.impl.combat.events.ImpactEventDispatcher;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;

/**
 * Facade delegating combat event dispatch calls to the modular event pipeline and domain dispatchers
 * ({@link AttackEventDispatcher}, {@link ChargeEventDispatcher}, {@link ImpactEventDispatcher}, and {@link CombatEventPipeline}).
 */
public class CombatEventDispatcher {

    public static void consumeCurrentAttackInput() {
        CombatEventPipeline.consumeCurrentAttackInput();
    }

    public static boolean isCurrentInputConsumed() {
        return CombatEventPipeline.isCurrentInputConsumed();
    }

    public static boolean dispatchAttackInput(
            Player player,
            ItemStack mainWeapon,
            ItemStack offhandWeapon,
            Map<String, Object> inputParams
    ) {
        return AttackEventDispatcher.dispatchAttackInput(player, mainWeapon, offhandWeapon, inputParams);
    }

    public static void dispatch(Player player, Entity target, ItemStack weapon, WeaponComboStep step, EventDomain domain, EventPhase phase) {
        dispatch(player, target, weapon, step, domain, phase, Collections.emptyMap());
    }

    public static void dispatch(
            Player player,
            Entity target,
            ItemStack weapon,
            WeaponComboStep step,
            EventDomain domain,
            EventPhase phase,
            Map<String, Object> eventParams
    ) {
        CombatEventPipeline.dispatch(player, target, weapon, step, domain, phase, eventParams);
    }

    public static void dispatch(Player player, Entity target, WeaponComboStep step, EventDomain domain, EventPhase phase) {
        ItemStack weapon = player != null ? player.getMainHandItem() : null;
        dispatch(player, target, weapon, step, domain, phase);
    }

    public static void dispatch(Player player, Entity target, WeaponComboStep step, String rawOrLegacyName) {
        CombatEventTrigger trigger = CombatEventParser.parse(rawOrLegacyName);
        if (trigger != null) {
            dispatch(player, target, step, trigger.domain(), trigger.phase());
        }
    }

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

    public static void dispatchImpact(
            Player player,
            @Nullable Entity target,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId,
            Map<String, Object> impactParams,
            @Nullable Map<String, Object> packetParamOverrides
    ) {
        ImpactEventDispatcher.dispatchImpact(player, target, weapon, step, trailOverrideId, impactParams, packetParamOverrides);
    }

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
        CombatEventPipeline.dispatchScriptableObject(player, target, weapon, object, sourceKey, domain, phase, eventParams, paramOverrides);
    }

    public static boolean hasScriptedHoldListeners(@Nullable Player player, ItemStack weapon) {
        return ChargeEventDispatcher.hasHoldListeners(player, weapon);
    }

    public static boolean hasHoldListeners(@Nullable Player player, ItemStack weapon, @Nullable WeaponComboStep legacyStep) {
        return ChargeEventDispatcher.hasHoldListeners(player, weapon);
    }

    public static boolean dispatchHoldStart(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Object> extraParams
    ) {
        return ChargeEventDispatcher.dispatchHoldStart(player, weapon, step, extraParams);
    }

    public static boolean dispatchHoldRelease(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Object> extraParams
    ) {
        return ChargeEventDispatcher.dispatchHoldRelease(player, weapon, step, extraParams);
    }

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

    public static void dispatchHoldTick(
            Player player,
            ItemStack weapon,
            @Nullable WeaponComboStep step,
            Map<String, Integer> actionTimers,
            int holdTicks,
            boolean isInitial,
            Map<String, Object> extraParams
    ) {
        ChargeEventDispatcher.dispatchHoldTick(player, weapon, step, actionTimers, holdTicks, isInitial, extraParams);
    }

    public static Map<String, JsonObject> resolveActions(Player player, WeaponComboStep step, ItemStack weapon, EventDomain domain, EventPhase phase) {
        return CombatEventPipeline.resolveLegacyActions(player, step, weapon, domain, phase);
    }

    public static Map<String, JsonObject> resolveActions(WeaponComboStep step, ItemStack weapon, EventDomain domain, EventPhase phase) {
        return CombatEventPipeline.resolveLegacyActions(null, step, weapon, domain, phase);
    }
}
