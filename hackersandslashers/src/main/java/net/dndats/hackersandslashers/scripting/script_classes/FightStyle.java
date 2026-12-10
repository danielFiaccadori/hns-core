package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Data model representing a combat fight style loaded from datapacks.
 * Bridges animation stances, combo movesets, and bidirectional {@code withOffhand} pair overrides
 * to {@link CombatItem} definitions.
 */
@HnsObject(
        value = "fightstyle",
        directory = "scripts/fightstyles",
        capability = ScriptEventCapability.BIDIRECTIONAL,
        syncOrder = 60,
        requireSetupBlock = true,
        requireSetupId = false
)
public class FightStyle extends CombatScriptableObject {

    @HnsProperty(value = "stances", scope = PropertyScope.SETUP_ONLY, required = false)
    public StancesData stances;

    @HnsProperty(value = "moveset", scope = PropertyScope.SETUP_ONLY, required = false)
    public MovesetData moveset;

    /**
     * Bidirectional pair overrides keyed by {@code weaponStyle} (e.g. {@code dagger}), {@code empty},
     * or namespaced {@code fightstyle} ID (e.g. {@code "mod_id:pistol"}).
     */
    @HnsProperty(value = "withOffhand", scope = PropertyScope.SETUP_ONLY, required = false)
    public Map<String, FightStyleOverrideData> withOffhand = new LinkedHashMap<>();

    public FightStyle() {
        super();
    }

    @HnsPostLoad
    private void validateSetup() {
        boolean hasMoveset = this.moveset != null && !this.moveset.isEmpty();
        boolean hasWithOffhand = this.withOffhand != null && !this.withOffhand.isEmpty();
        if (!hasMoveset && this.stances == null && !hasWithOffhand) {
            throw new IllegalArgumentException("Fightstyle must define stances, a non-empty moveset, or withOffhand overrides.");
        }
    }
}
