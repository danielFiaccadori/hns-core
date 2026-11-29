package net.dndats.hackersandslashers.scripting.events;

import net.dndats.hnscript.scripting.events.EventDomain;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ExecutionSide;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;

import java.util.Collection;
import java.util.List;

/**
 * Registers all Hackers 'n Slashers combat event domains into HnScript's {@link ScriptEventRegistry}.
 */
public class CombatEventRegistry {

    /**
     * Ensures static combat event domain declarations are registered in {@link ScriptEventRegistry}.
     */
    public static void ensureRegistered() {
        // Static fields perform idempotent registration on class initialization.
    }

    // --- Core Combat Domains ---

    public static final EventDomain ATTACK = register("Attack")
            .side(ExecutionSide.SERVER)
            .defaultSubject("player")
            .entityParam("player", "Player executing the attack")
            .entityParam("attacker", "Attacking player (alias of player)")
            .supports(EventPhase.INPUT, EventPhase.PRE, EventPhase.DURING, EventPhase.POST, EventPhase.HIT, EventPhase.CRIT)
            .phaseSide(EventPhase.INPUT, ExecutionSide.CLIENT)
            .alias("onAttackInput", EventPhase.INPUT)
            .alias("onAttackRelease", EventPhase.POST)
            .alias("onAttackHit", EventPhase.HIT)
            .alias("onHit", EventPhase.HIT)
            .alias("onCrit", EventPhase.CRIT)
            .phaseParam(EventPhase.INPUT, "isJumping", Boolean.class, "Whether the player jumped from the ground and is currently airborne")
            .phaseParam(EventPhase.INPUT, "onGround", Boolean.class, "Whether the player is standing on solid ground")
            .phaseParam(EventPhase.INPUT, "isMounted", Boolean.class, "Whether the player is riding a mount")
            .phaseParam(EventPhase.INPUT, "isGuarding", Boolean.class, "Whether the player is actively holding guard/defense")
            .phaseParam(EventPhase.INPUT, "isSprinting", Boolean.class, "Whether the player is sprinting")
            .phaseParam(EventPhase.INPUT, "isCrouching", Boolean.class, "Whether the player is sneaking/crouching")
            .phaseParam(EventPhase.INPUT, "isInWater", Boolean.class, "Whether the player is submerged in water")
            .phaseParam(EventPhase.INPUT, "isGrappling", Boolean.class, "Whether the player is currently grappling a target")
            .phaseParam(EventPhase.INPUT, "isDualWielding", Boolean.class, "Whether both hands hold compatible combat items")
            .phaseParam(EventPhase.INPUT, "weaponStyle", String.class, "Active weapon style name (e.g. 'SWORD', 'MACE')")
            .phaseParam(EventPhase.INPUT, "handedness", String.class, "Active weapon handedness ('ONE_HANDED', 'TWO_HANDED', etc.)")
            .phaseParam(EventPhase.INPUT, "energy", Double.class, "Current combat energy resource value")
            .phaseParam(EventPhase.INPUT, "comboIndex", Integer.class, "Current 0-based combo step index")
            .phaseParam(EventPhase.INPUT, "fallDistance", Double.class, "Player's current fall distance in blocks")
            .phaseParam(EventPhase.INPUT, "distanceToGround", Double.class, "Vertical distance below the player's feet in blocks")
            .phaseParam(EventPhase.POST, "attackTag", String.class, "Optional tag set by the triggering attack step (e.g. 'power_attack')")
            .phaseParam(EventPhase.POST, "isPowerAttack", Boolean.class, "Whether this release came from a power attack")
            .phaseParam(EventPhase.POST, "isDualWielding", Boolean.class, "Whether both hands hold compatible combat items")
            .phaseEntityParam(EventPhase.HIT, "target", "Entity struck by the attack")
            .phaseParam(EventPhase.HIT, "damage", Double.class, "Attack damage before script modifyDamage adjustments")
            .phaseParam(EventPhase.HIT, "isCrit", Boolean.class, "Whether the attack scored a critical hit")
            .phaseParam(EventPhase.HIT, "critType", String.class, "Primary critical hit ID (e.g. 'riposte', 'sneak_attack', 'headshot', or 'none')")
            .phaseParam(EventPhase.HIT, "critTypes", List.class, "All critical hit IDs applied to this strike")
            .phaseParam(EventPhase.HIT, "critMultiplier", Double.class, "Total critical multiplier applied to this strike")
            .phaseParam(EventPhase.HIT, "attackTag", String.class, "Optional tag set by the triggering attack step (e.g. 'jump_attack')")
            .phaseParam(EventPhase.HIT, "hitType", String.class, "Active weapon hit shape (e.g. 'SLASH', 'SLAM', 'THRUST', 'ON_HIT')")
            .phaseParam(EventPhase.HIT, "isPowerAttack", Boolean.class, "Whether this hit came from a charged power attack")
            .phaseParam(EventPhase.HIT, "isJumpAttack", Boolean.class, "Whether this hit originated from a jump attack or airborne fall")
            .phaseParam(EventPhase.HIT, "comboIndex", Integer.class, "Current 0-based combo step index")
            .phaseParam(EventPhase.HIT, "fallDistance", Double.class, "Attacker's fall distance in blocks at strike time")
            .phaseParam(EventPhase.HIT, "distanceToGround", Double.class, "Vertical distance below the attacker's feet in blocks")
            .phaseParam(EventPhase.HIT, "targetHealth", Double.class, "Current health of the struck target")
            .phaseParam(EventPhase.HIT, "targetMaxHealth", Double.class, "Maximum health of the struck target")
            .phaseParam(EventPhase.HIT, "targetMissingHealthPct", Double.class, "Missing health fraction of the target in [0.0, 1.0]")
            .phaseEntityParam(EventPhase.CRIT, "target", "Entity struck by the critical attack")
            .phaseParam(EventPhase.CRIT, "damage", Double.class, "Critical attack damage before final application")
            .phaseParam(EventPhase.CRIT, "isCrit", Boolean.class, "Always true during critical hit phase")
            .phaseParam(EventPhase.CRIT, "critType", String.class, "Primary critical hit ID (e.g. 'riposte', 'sneak_attack', 'headshot')")
            .phaseParam(EventPhase.CRIT, "critTypes", List.class, "All critical hit IDs applied to this critical strike")
            .phaseParam(EventPhase.CRIT, "critMultiplier", Double.class, "Total critical multiplier applied to this critical strike")
            .phaseParam(EventPhase.CRIT, "attackTag", String.class, "Optional tag set by the triggering attack step (e.g. 'jump_attack')")
            .phaseParam(EventPhase.CRIT, "hitType", String.class, "Active weapon hit shape (e.g. 'SLASH', 'SLAM', 'THRUST', 'ON_HIT')")
            .phaseParam(EventPhase.CRIT, "isPowerAttack", Boolean.class, "Whether this critical hit came from a charged power attack")
            .phaseParam(EventPhase.CRIT, "isJumpAttack", Boolean.class, "Whether this critical hit originated from a jump attack or airborne fall")
            .phaseParam(EventPhase.CRIT, "comboIndex", Integer.class, "Current 0-based combo step index")
            .phaseParam(EventPhase.CRIT, "fallDistance", Double.class, "Attacker's fall distance in blocks at strike time")
            .phaseParam(EventPhase.CRIT, "distanceToGround", Double.class, "Vertical distance below the attacker's feet in blocks")
            .phaseParam(EventPhase.CRIT, "targetHealth", Double.class, "Current health of the struck target")
            .phaseParam(EventPhase.CRIT, "targetMaxHealth", Double.class, "Maximum health of the struck target")
            .phaseParam(EventPhase.CRIT, "targetMissingHealthPct", Double.class, "Missing health fraction of the target in [0.0, 1.0]");

    public static final EventDomain CHARGE = register("Charge")
            .side(ExecutionSide.BOTH)
            .defaultSubject("player")
            .entityParam("player", "Player holding the attack input")
            .entityParam("attacker", "Attacking player (alias of player)")
            .param("comboIndex", Integer.class, "Current 0-based combo step index")
            .param("isUltimateActive", Boolean.class, "Whether an ultimate ability is currently active")
            .param("isFirstPerson", Boolean.class, "Whether the local client camera is in first-person perspective")
            .param("isDualWielding", Boolean.class, "Whether both hands hold compatible combat items")
            .param("energy", Double.class, "Current combat energy resource value")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST)
            .alias("onCharging", EventPhase.DURING)
            .alias("onChargeStart", EventPhase.PRE)
            .alias("onChargeRelease", EventPhase.POST)
            .alias("onAttackHoldStart", EventPhase.PRE)
            .alias("onAttackHolding", EventPhase.DURING)
            .alias("onAttackHoldRelease", EventPhase.POST)
            .phaseParam(EventPhase.DURING, "chargeTicks", Integer.class, "Elapsed ticks spent holding attack input")
            .phaseParam(EventPhase.DURING, "holdTicks", Integer.class, "Elapsed ticks spent holding attack input")
            .phaseParam(EventPhase.POST, "holdTicks", Integer.class, "Total ticks spent holding attack input before release");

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
            .param("fallDistance", Double.class, "Player's current fall distance in blocks")
            .param("distanceToGround", Double.class, "Vertical distance below the player's feet in blocks")
            .param("onGround", Boolean.class, "Whether the player is standing on solid ground")
            .param("isJumping", Boolean.class, "Whether the player is currently airborne")
            .supports(EventPhase.PRE, EventPhase.DURING, EventPhase.POST)
            .alias("onAbilityCast", EventPhase.PRE)
            .alias("onAbilityTick", EventPhase.DURING)
            .alias("onAbilityEnd", EventPhase.POST)
            .alias("onUltimateCast", EventPhase.PRE)
            .alias("onUltimateTick", EventPhase.DURING)
            .alias("onUltimateEnd", EventPhase.POST);

    public static final EventDomain IMPACT = register("Impact")
            .side(ExecutionSide.SERVER)
            .visualEvent()
            .defaultSubject("player")
            .entityParam("player", "Player executing the attack")
            .entityParam("attacker", "Attacking player (alias of player)")
            .entityParam("target", "Struck entity when impactType is 'entity', or null for terrain")
            .supports(EventPhase.INSTANT)
            .alias("onImpact", EventPhase.INSTANT)
            .alias("onTrailImpact", EventPhase.INSTANT)
            .param("impactType", String.class, "Impact kind: 'entity' or 'terrain'")
            .param("hitPos", List.class, "Exact [x, y, z] world coordinates of the impact")
            .param("tipPos", List.class, "Exact [x, y, z] world coordinates of the weapon tip")
            .param("basePos", List.class, "Exact [x, y, z] world coordinates of the weapon base")
            .param("moveDir", List.class, "Normalized [dx, dy, dz] swing direction vector")
            .param("hitNormal", List.class, "Normalized [nx, ny, nz] surface normal of the impact")
            .param("hitType", String.class, "Active weapon hit shape (e.g. 'SLASH', 'SLAM', 'THRUST', 'ON_HIT')")
            .param("isJumpAttack", Boolean.class, "Whether the strike originated from a jump attack")
            .param("dropHeight", Double.class, "Vertical drop distance before impact in blocks")
            .param("attackTag", String.class, "Optional tag set by the triggering attack step")
            .param("isLeftHand", Boolean.class, "Whether the impacting blade is the offhand weapon");

    /**
     * Registers a new combat event domain into the catalog.
     *
     * @param name The domain name.
     * @return The created EventDomain instance for fluent configuration.
     */
    public static EventDomain register(String name) {
        return ScriptEventRegistry.register(name);
    }

    public static EventDomain getDomain(String name) {
        return ScriptEventRegistry.getDomain(name);
    }

    public static Collection<EventDomain> getAllDomains() {
        return ScriptEventRegistry.getAllDomains();
    }
}
