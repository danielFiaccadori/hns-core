package net.dndats.hackersandslashers.impl.combat.events.providers;

import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceRegistry;

/**
 * Registers the standard built-in HnS {@link net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceProvider}s.
 */
public final class DefaultCombatEventSources {

    private DefaultCombatEventSources() {
    }

    public static void registerAll() {
        CombatEventSourceRegistry.register(new WeaponStyleSourceProvider());
        CombatEventSourceRegistry.register(new ActiveAbilitySourceProvider());
        CombatEventSourceRegistry.register(new AugmentSourceProvider());
    }
}
