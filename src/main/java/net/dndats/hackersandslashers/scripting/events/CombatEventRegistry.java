package net.dndats.hackersandslashers.scripting.events;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Central registry catalog for all combat event domains, supported lifecycle phases,
 * execution sides, and extensible parameter schemas.
 */
public class CombatEventRegistry {

    private static final Map<String, EventDomain> REGISTRY = new HashMap<>();

    // --- Core Combat Domains ---

    public static final EventDomain ATTACK = register("Attack")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player executing the attack")
            .entityParam("attacker", "Attacking player (alias of player)")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST, EventPhase.HIT, EventPhase.CRIT)
            .alias("onAttackRelease", EventPhase.POST)
            .alias("onAttackHit", EventPhase.HIT)
            .alias("onHit", EventPhase.HIT)
            .alias("onCrit", EventPhase.CRIT)
            .phaseEntityParam(EventPhase.HIT, "target", "Entity struck by the attack")
            .phaseParam(EventPhase.HIT, "damage", Double.class, "Final attack damage dealt")
            .phaseParam(EventPhase.HIT, "isCrit", Boolean.class, "Whether the attack scored a critical hit")
            .phaseParam(EventPhase.HIT, "critType", String.class, "Primary critical hit ID (e.g. 'riposte', 'sneak_attack', 'headshot', or 'none')")
            .phaseParam(EventPhase.HIT, "critTypes", List.class, "All critical hit IDs applied to this strike")
            .phaseParam(EventPhase.HIT, "critMultiplier", Double.class, "Total critical multiplier applied to this strike")
            .phaseEntityParam(EventPhase.CRIT, "target", "Entity struck by the critical attack")
            .phaseParam(EventPhase.CRIT, "damage", Double.class, "Final critical damage dealt")
            .phaseParam(EventPhase.CRIT, "isCrit", Boolean.class, "Always true during critical hit phase")
            .phaseParam(EventPhase.CRIT, "critType", String.class, "Primary critical hit ID (e.g. 'riposte', 'sneak_attack', 'headshot')")
            .phaseParam(EventPhase.CRIT, "critTypes", List.class, "All critical hit IDs applied to this critical strike")
            .phaseParam(EventPhase.CRIT, "critMultiplier", Double.class, "Total critical multiplier applied to this critical strike");

    public static final EventDomain CHARGE = register("Charge")
            .side(ExecutionSide.BOTH)
            .defaultSubject("player")
            .entityParam("player", "Player charging the attack")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST)
            .alias("onCharging", EventPhase.DURING)
            .alias("onChargeStart", EventPhase.PRE)
            .alias("onChargeRelease", EventPhase.POST)
            .phaseParam(EventPhase.DURING, "chargeTicks", Integer.class, "Elapsed ticks spent charging");

    public static final EventDomain DEFENSE = register("Defense")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .supports(EventPhase.PRE, EventPhase.HIT, EventPhase.BREAK, EventPhase.POST)
            .alias("onDefenseStart", EventPhase.PRE)
            .alias("onDefenseHit", EventPhase.HIT)
            .alias("onDefenseBreak", EventPhase.BREAK)
            .alias("onDefenseEnd", EventPhase.POST)
            .phaseEntityParam(EventPhase.PRE, "player", "Player initiating defense")
            .phaseDefaultSubject(EventPhase.PRE, "player")
            .phaseEntityParam(EventPhase.HIT, "defender", "Player blocking or defending the incoming attack")
            .phaseEntityParam(EventPhase.HIT, "attacker", "Attacking entity or projectile owner, if present")
            .phaseParam(EventPhase.HIT, "damage", Double.class, "Raw incoming attack damage before mitigation")
            .phaseParam(EventPhase.HIT, "mitigatedDamage", Double.class, "Incoming damage after armor and resistance reduction")
            .phaseParam(EventPhase.HIT, "defenseElapsedTicks", Integer.class, "Ticks elapsed since defense began")
            .phaseParam(EventPhase.HIT, "isProjectile", Boolean.class, "Whether the blocked hit originated from a projectile")
            .phaseParam(EventPhase.HIT, "isMelee", Boolean.class, "Whether the blocked hit was a direct melee strike")
            .phaseDefaultSubject(EventPhase.HIT, "defender")
            .phaseEntityParam(EventPhase.BREAK, "player", "Player whose guard was broken")
            .phaseEntityParam(EventPhase.BREAK, "breaker", "Entity that broke the player's guard, if present")
            .phaseDefaultSubject(EventPhase.BREAK, "player")
            .phaseEntityParam(EventPhase.POST, "player", "Player ending defense")
            .phaseDefaultSubject(EventPhase.POST, "player");

    public static final EventDomain DODGE = register("Dodge")
            .side(ExecutionSide.BOTH)
            .defaultSubject("player")
            .entityParam("player", "Player performing the dodge")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain DASH = register("Dash")
            .side(ExecutionSide.BOTH)
            .defaultSubject("player")
            .entityParam("player", "Player performing the dash")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain GRAPPLE = register("Grapple")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player executing the grapple")
            .supports(EventPhase.PRE, EventPhase.HIT, EventPhase.PULL, EventPhase.POST)
            .phaseEntityParam(EventPhase.HIT, "target", "Entity hit by the grapple")
            .phaseEntityParam(EventPhase.PULL, "target", "Entity pulled by the grapple");

    public static final EventDomain POSTURE = register("Posture")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player involved in the posture event")
            .supports(EventPhase.BREAK, EventPhase.RECOVER)
            .phaseEntityParam(EventPhase.BREAK, "breaker", "Entity that caused the posture break, if present");

    public static final EventDomain KILL = register("Kill")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player who scored the kill")
            .entityParam("target", "Killed target entity")
            .supports(EventPhase.INSTANT);

    public static final EventDomain KEYBIND = register("Keybind")
            .side(ExecutionSide.CLIENT)
            .defaultSubject("player")
            .entityParam("player", "Local player pressing the keybind")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST);

    public static final EventDomain ABILITY = register("Ability")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player casting or maintaining the ability")
            .entityParam("target", "Optional target entity, if present")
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
