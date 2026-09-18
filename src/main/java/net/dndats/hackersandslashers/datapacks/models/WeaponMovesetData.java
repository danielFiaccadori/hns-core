package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

public class WeaponMovesetData {
    public Map<String, MovesetActionData> actions = new HashMap<>();

    public static WeaponMovesetData fromJson(JsonObject obj) {
        WeaponMovesetData moveset = new WeaponMovesetData();
        
        for (String key : obj.keySet()) {
            if (obj.get(key).isJsonObject()) {
                moveset.actions.put(key, MovesetActionData.fromJson(obj.getAsJsonObject(key)));
            }
        }
        
        return moveset;
    }
}
