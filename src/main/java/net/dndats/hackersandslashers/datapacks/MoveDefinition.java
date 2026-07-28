package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonObject;

public class MoveDefinition {
    public String animation;
    public String attackSound;
    public Float attackWindowStart;
    public Float attackWindowEnd;

    public static MoveDefinition fromJson(JsonObject json) {
        MoveDefinition move = new MoveDefinition();
        if (json.has("animation")) move.animation = json.get("animation").getAsString();
        if (json.has("attack_sound")) move.attackSound = json.get("attack_sound").getAsString();
        if (json.has("attack_window_start")) move.attackWindowStart = json.get("attack_window_start").getAsFloat();
        if (json.has("attack_window_end")) move.attackWindowEnd = json.get("attack_window_end").getAsFloat();
        return move;
    }
}