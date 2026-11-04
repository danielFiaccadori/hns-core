package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class MovesetActionData {
    public List<WeaponComboStep> oneHanded = new ArrayList<>();
    public List<WeaponComboStep> dualHanded = new ArrayList<>();

    public boolean hasAnySteps() {
        return (oneHanded != null && !oneHanded.isEmpty()) || (dualHanded != null && !dualHanded.isEmpty());
    }

    public static MovesetActionData fromJson(JsonObject obj) {
        MovesetActionData actionData = new MovesetActionData();
        
        if (obj.has("oneHanded") && obj.get("oneHanded").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("oneHanded");
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    actionData.oneHanded.add(WeaponComboStep.fromJson(el.getAsJsonObject()));
                }
            }
        }
        
        if (obj.has("dualHanded") && obj.get("dualHanded").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("dualHanded");
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    actionData.dualHanded.add(WeaponComboStep.fromJson(el.getAsJsonObject()));
                }
            }
        }
        
        return actionData;
    }
}
