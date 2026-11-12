package net.dndats.hackersandslashers.scripting.events;

import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.events.EventDomain;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Central registry catalog for all combat event domains and supported lifecycle phases.
 */
public class CombatEventRegistry {

    private static final Map<String, EventDomain> REGISTRY = new HashMap<>();

    // --- Core Combat Domains ---

    public static final EventDomain ATTACK = register("Attack")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST, EventPhase.HIT, EventPhase.CRIT)
            .alias("onAttackRelease", EventPhase.POST)
            .alias("onAttackHit", EventPhase.HIT)
            .alias("onHit", EventPhase.HIT);

    public static final EventDomain CHARGE = register("Charge")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST)
            .alias("onCharging", EventPhase.DURING)
            .alias("onChargeStart", EventPhase.PRE)
            .alias("onChargeRelease", EventPhase.POST);

    public static final EventDomain PARRY = register("Parry")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.SUCCESS, EventPhase.FAIL);

    public static final EventDomain BLOCK = register("Block")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST, EventPhase.HIT);

    public static final EventDomain DODGE = register("Dodge")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain DASH = register("Dash")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain GRAPPLE = register("Grapple")
            .supports(EventPhase.PRE, EventPhase.HIT, EventPhase.PULL, EventPhase.POST);

    public static final EventDomain RIPOSTE = register("Riposte")
            .supports(EventPhase.PRE, EventPhase.HIT, EventPhase.POST);

    public static final EventDomain POSTURE = register("Posture")
            .supports(EventPhase.BREAK, EventPhase.RECOVER);

    public static final EventDomain KILL = register("Kill")
            .supports(EventPhase.INSTANT);

    public static final EventDomain KEYBIND = register("Keybind")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain ABILITY = register("Ability")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST)
            .alias("onAbilityCast", EventPhase.PRE)
            .alias("onAbilityTick", EventPhase.DURING)
            .alias("onAbilityEnd", EventPhase.POST)
            .alias("onUltimateCast", EventPhase.PRE)
            .alias("onUltimateTick", EventPhase.DURING)
            .alias("onUltimateEnd", EventPhase.POST);

    /**
     * Registers a new combat event domain into the catalog.
     *
     * @param name The domain name.
     * @return The created EventDomain instance for fluent configuration.
     */
    public static EventDomain register(String name) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Domain name cannot be null or empty");
        }
        EventDomain domain = new EventDomain(name);
        REGISTRY.put(name.toLowerCase(Locale.ROOT), domain);
        return domain;
    }

    /**
     * Resolves a registered domain by its case-insensitive name.
     *
     * @param name The domain identifier string.
     * @return The matched EventDomain, or null if unregistered.
     */
    public static EventDomain getDomain(String name) {
        if (name == null) return null;
        return REGISTRY.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Retrieves an unmodifiable collection of all registered domains.
     *
     * @return Collection of registered EventDomains.
     */
    public static Collection<EventDomain> getAllDomains() {
        return Collections.unmodifiableCollection(REGISTRY.values());
    }
}
