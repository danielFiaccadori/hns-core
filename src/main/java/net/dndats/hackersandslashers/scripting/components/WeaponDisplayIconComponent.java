package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component storing the custom display icon texture or item reference for a weapon/combat item.
 */
public class WeaponDisplayIconComponent implements ScriptComponent {

    private final String icon;

    public WeaponDisplayIconComponent(String icon) {
        this.icon = icon;
    }

    @Override
    public String getComponentId() {
        return "weaponDisplayIcon";
    }

    public String getIcon() {
        return this.icon;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.weaponDisplayIcon = this.icon;
        }
    }
}

