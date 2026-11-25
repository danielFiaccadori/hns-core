package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component defining weapon camera and inertia handling behavior.
 */
public class WeaponHandlingComponent implements ScriptComponent {

    private final CombatItem.WeaponHandlingData handlingData;

    public WeaponHandlingComponent(CombatItem.WeaponHandlingData handlingData) {
        this.handlingData = handlingData != null ? handlingData : new CombatItem.WeaponHandlingData();
    }

    @Override
    public String getComponentId() {
        return "handling";
    }

    public CombatItem.WeaponHandlingData getHandlingData() {
        return this.handlingData;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.handling = this.handlingData;
        }
    }

    public static WeaponHandlingComponent fromJson(JsonObject json) {
        return new WeaponHandlingComponent(CombatItem.WeaponHandlingData.fromJson(json));
    }
}

