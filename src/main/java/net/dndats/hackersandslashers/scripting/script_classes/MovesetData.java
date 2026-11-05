package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

public class MovesetData {
    public Map<String, MovesetActionData> actions = new HashMap<>();

    public MovesetData mergeWith(MovesetData fallback) {
        if (fallback == null) return this;
        MovesetData merged = new MovesetData();
        if (fallback.actions != null) {
            merged.actions.putAll(fallback.actions);
        }
        if (this.actions != null) {
            merged.actions.putAll(this.actions);
        }
        return merged;
    }

    public static MovesetData fromJson(JsonObject obj) {
        MovesetData moveset = new MovesetData();
        
        for (String key : obj.keySet()) {
            if (obj.get(key).isJsonObject()) {
                moveset.actions.put(key, MovesetActionData.fromJson(obj.getAsJsonObject(key)));
            }
        }
        
        return moveset;
    }
}
