package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Specialized dispatcher for {@link CombatEventRegistry#ATTACK} events, including client-side
 * {@code onAttackInput} consumption and off-hand weapon fallback.
 */
public final class AttackEventDispatcher {

    private AttackEventDispatcher() {
    }

    /**
     * Dispatches an {@code Attack.INPUT} ({@code onAttackInput}) event across all registered
     * main-hand sources, off-hand weapon-bound sources when unconsumed, and global emitters.
     *
     * @return {@code true} if any listener consumed the attack input.
     */
    public static boolean dispatchAttackInput(
            @Nullable Player player,
            @Nullable ItemStack mainWeapon,
            @Nullable ItemStack offhandWeapon,
            @Nullable Map<String, Object> inputParams
    ) {
        if (player == null) {
            return false;
        }
        boolean previousState = CombatEventPipeline.pushConsumptionScope();
        try {
            ItemStack activeMain = CombatEventContextBuilder.resolveActiveWeapon(player, mainWeapon);
            Map<String, Object> mergedParams = CombatEventContextBuilder.buildParameters(
                    player, null, null, CombatEventRegistry.ATTACK, inputParams
            );

            Map<String, Object> mainParams = new HashMap<>(mergedParams);
            mainParams.put("isOffhand", false);
            CombatContext mainCtx = new CombatContext(player, null, null, activeMain, null, mainParams);

            CombatEventPipeline.dispatchRegisteredSources(
                    player, null, activeMain, null, CombatEventRegistry.ATTACK, EventPhase.INPUT, mainCtx, true
            );

            boolean isMounted = inputParams != null && Boolean.TRUE.equals(inputParams.get("isMounted"));
            if (!CombatEventPipeline.isCurrentInputConsumed()
                    && offhandWeapon != null
                    && !offhandWeapon.isEmpty()
                    && !isMounted) {
                Map<String, Object> offParams = new HashMap<>(mergedParams);
                offParams.put("isOffhand", true);
                CombatContext offCtx = new CombatContext(player, null, null, offhandWeapon, null, offParams);
                CombatEventPipeline.dispatchWeaponSources(
                        player, null, offhandWeapon, CombatEventRegistry.ATTACK, EventPhase.INPUT, offCtx, true
                );
            }

            if (!CombatEventPipeline.isCurrentInputConsumed()) {
                CombatEventPipeline.dispatchEventEmitters(
                        player, null, activeMain, mainCtx, CombatEventRegistry.ATTACK, EventPhase.INPUT, true
                );
            }

            return CombatEventPipeline.isCurrentInputConsumed();
        } finally {
            CombatEventPipeline.popConsumptionScope(previousState);
        }
    }

    /**
     * Dispatches a non-input {@link CombatEventRegistry#ATTACK} phase ({@code PRE}, {@code POST}, {@code HIT}, {@code CRIT}).
     */
    public static void dispatch(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            EventPhase phase,
            @Nullable Map<String, Object> eventParams
    ) {
        CombatEventPipeline.dispatch(
                player,
                target,
                weapon,
                step,
                CombatEventRegistry.ATTACK,
                phase,
                eventParams != null ? eventParams : Collections.emptyMap()
        );
    }
}
