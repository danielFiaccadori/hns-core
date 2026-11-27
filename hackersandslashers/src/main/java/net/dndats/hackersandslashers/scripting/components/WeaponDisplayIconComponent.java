package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component storing the custom display icon texture or item reference for a weapon/combat item.
 */
@HnsComponent(
        value = "weaponDisplayIcon",
        aliases = {"displayIcon"},
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class WeaponDisplayIconComponent implements ScriptComponent {

    @HnsProperty("icon")
    private String icon;

    public WeaponDisplayIconComponent() {
    }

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

