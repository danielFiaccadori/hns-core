package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component storing custom attack sound resource identifiers for combat items or fight styles.
 */
public class CombatSoundComponent implements ScriptComponent {

    private final String attackSound;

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

