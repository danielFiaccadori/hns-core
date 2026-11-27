package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component storing custom attack sound resource identifiers for combat items or fight styles.
 */
@HnsComponent(
        value = "attackSound",
        aliases = {"attack_sound"},
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class CombatSoundComponent implements ScriptComponent {

    @HnsProperty("attackSound")
    private String attackSound;

    public CombatSoundComponent() {
    }

    public CombatSoundComponent(String attackSound) {
        this.attackSound = attackSound;
    }

    @Override
    public String getComponentId() {
        return "attackSound";
    }

    public String getAttackSound() {
        return this.attackSound;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.attackSound = this.attackSound;
        }
    }
}

