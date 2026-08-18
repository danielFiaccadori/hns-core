package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonObject;

public class WeaponMovesetData {
    public MovesetActionData onBasicAttack = new MovesetActionData();
    public MovesetActionData onPowerAttack = new MovesetActionData();
    public MovesetActionData onGrappleAttack = new MovesetActionData();

    public static WeaponMovesetData fromJson(JsonObject obj) {
        WeaponMovesetData moveset = new WeaponMovesetData();
        
        if (obj.has("onBasicAttack") && obj.get("onBasicAttack").isJsonObject()) {
            moveset.onBasicAttack = MovesetActionData.fromJson(obj.getAsJsonObject("onBasicAttack"));
        }
        
        if (obj.has("onPowerAttack") && obj.get("onPowerAttack").isJsonObject()) {
            moveset.onPowerAttack = MovesetActionData.fromJson(obj.getAsJsonObject("onPowerAttack"));
        }
        
        if (obj.has("onGrappleAttack") && obj.get("onGrappleAttack").isJsonObject()) {
            moveset.onGrappleAttack = MovesetActionData.fromJson(obj.getAsJsonObject("onGrappleAttack"));
        }
        
        return moveset;
    }
}
