package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;

@HnsObject(value = "fightstyle", syncOrder = 60)
public class FightStyle extends CombatScriptableObject {

    @HnsProperty(value = "stances", scope = PropertyScope.SETUP_ONLY)
    public StancesData stances;

    @HnsProperty(value = "moveset", scope = PropertyScope.SETUP_ONLY)
    public MovesetData moveset;

    public FightStyle() {
        super();
    }

    @HnsPostLoad
    private void validateSetup() {
        boolean hasMoveset = this.moveset != null && !this.moveset.isEmpty();
        if (!hasMoveset && this.stances == null) {
            throw new IllegalArgumentException("Fightstyle must define stances or a non-empty moveset.");
        }
    }
}
