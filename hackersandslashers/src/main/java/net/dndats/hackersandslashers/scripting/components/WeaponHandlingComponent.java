package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component defining weapon camera and inertia handling behavior.
 */
@HnsComponent(
        value = "handling",
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class WeaponHandlingComponent implements ScriptComponent {

    private CombatItem.WeaponHandlingData handlingData;

    public WeaponHandlingComponent() {
        this.handlingData = new CombatItem.WeaponHandlingData();
    }

    public WeaponHandlingComponent(CombatItem.WeaponHandlingData handlingData) {
        this.handlingData = handlingData != null ? handlingData : new CombatItem.WeaponHandlingData();
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.handlingData = HnsComponentSchema.of(CombatItem.WeaponHandlingData.class).instantiateAndPopulate(json, null);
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
}

