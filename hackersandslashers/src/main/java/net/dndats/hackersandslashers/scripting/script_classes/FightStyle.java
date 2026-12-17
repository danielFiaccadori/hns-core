package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;

import java.util.LinkedHashMap;
import java.util.Map;

@HnsObject(value = "fightstyle", syncOrder = 60)
public class FightStyle extends CombatScriptableObject {

    @HnsProperty(value = "stances", scope = PropertyScope.SETUP_ONLY)
    public StancesData stances;

    @HnsProperty(value = "moveset", scope = PropertyScope.SETUP_ONLY)
    public MovesetData moveset;

    @HnsProperty(value = "withOffhand", scope = PropertyScope.SETUP_ONLY)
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
