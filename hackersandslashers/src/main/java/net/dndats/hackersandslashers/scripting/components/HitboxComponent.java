package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponHitboxData;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component storing weapon OBB hitbox dimensions and trail anchor coordinates.
 */
@HnsComponent(
        value = "hitboxData",
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class HitboxComponent implements ScriptComponent {

    private WeaponHitboxData hitboxData;

    public HitboxComponent() {
        this.hitboxData = new WeaponHitboxData();
    }

    public HitboxComponent(WeaponHitboxData hitboxData) {
        this.hitboxData = hitboxData;
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.hitboxData = HnsComponentSchema.of(WeaponHitboxData.class).instantiateAndPopulate(json, null);
    }

    @Override
    public String getComponentId() {
        return "hitboxData";
    }

    public WeaponHitboxData getHitboxData() {
        return this.hitboxData;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.hitboxData = this.hitboxData;
        }
    }
}

