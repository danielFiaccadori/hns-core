package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;

/**
 * Data model representing a combat fight style loaded from datapacks.
 * Bridges animation stances and combo movesets to {@link CombatItem} definitions.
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

    @HnsProperty(value = "moveset", scope = PropertyScope.SETUP_ONLY, required = true)
    public MovesetData moveset;

    public FightStyle() {
        super();
    }

    @HnsPostLoad
    private void validateSetup() {
        if ((this.moveset == null || this.moveset.isEmpty()) && this.stances == null) {
            throw new IllegalArgumentException("Fightstyle must define stances or a non-empty moveset.");
        }
    }
}
