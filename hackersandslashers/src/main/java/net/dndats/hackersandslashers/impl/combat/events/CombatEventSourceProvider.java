package net.dndats.hackersandslashers.impl.combat.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Polymorphic source contributor that supplies {@link ResolvedEventSource} instances
 * (weapons, styles, active abilities, augments, or custom addon sources) to the combat event pipeline.
 */
public interface CombatEventSourceProvider {

    /**
     * Ordering priority (lower values execute earlier in the dispatch cycle).
     */
    default int priority() {
        return 100;
    }

    /**
     * Returns {@code true} if this provider's sources belong strictly to the supplied weapon stack
     * and should therefore participate in secondary/off-hand weapon-only dispatches.
     */
    default boolean isWeaponBound() {
        return false;
    }

    /**
     * Appends all resolved {@link ResolvedEventSource} entries for the active player and weapon stack.
     */
    void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out);
}
