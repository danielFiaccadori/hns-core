package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;

/**
 * @deprecated Legacy alias for {@link CombatItem}. Use {@link CombatItem} instead.
 */
@Deprecated
public class CombatScript extends CombatItem {

    public CombatScript() {
        super();
    }

    public CombatScript(ResourceLocation id) {
        super(id);
    }

    public static CombatScript copyFromJson(JsonObject json) {
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(json);
        CombatScript script = new CombatScript();
        script.handling = item.handling;
        script.attributes = item.attributes;
        script.weaponAttributes = item.weaponAttributes;
        script.scale_override = item.scale_override;
        script.offset_x = item.offset_x;
        script.offset_y = item.offset_y;
        script.offset_z = item.offset_z;
        script.weaponStyle = item.weaponStyle;
        script.target = item.target;
        script.weaponCategory = item.weaponCategory;
        script.itemCategory = item.itemCategory;
        script.weaponDisplayIcon = item.weaponDisplayIcon;
        script.handedness = item.handedness;
        script.moveset = item.moveset;
        script.stances = item.stances;
        script.hitboxData = item.hitboxData;
        script.tooltipData = item.tooltipData;
        script.progressionScaling = item.progressionScaling;
        script.attackSound = item.attackSound;
        script.getEvents().putAll(item.getEvents());
        script.copyComponentsFrom(item);
        return script;
    }
}
