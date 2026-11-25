package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponHitboxData;

/**
 * Component storing weapon OBB hitbox dimensions and trail anchor coordinates.
 */
public class HitboxComponent implements ScriptComponent {

    private final WeaponHitboxData hitboxData;

    public HitboxComponent(WeaponHitboxData hitboxData) {
        this.hitboxData = hitboxData;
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

    public static HitboxComponent fromJson(JsonObject json) {
        return new HitboxComponent(WeaponHitboxData.fromJson(json));
    }
}

