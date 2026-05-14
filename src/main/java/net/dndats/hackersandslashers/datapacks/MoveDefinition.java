package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonObject;

public class MoveDefinition {
    public String animation;
    public String attackSound;
    public int frameHit;

    public static MoveDefinition fromJson(JsonObject json) {
        MoveDefinition move = new MoveDefinition();
        if (json.has("animation")) move.animation = json.get("animation").getAsString();
        if (json.has("attack_sound")) move.attackSound = json.get("attack_sound").getAsString();
        if (json.has("frame_hit")) move.frameHit = json.get("frame_hit").getAsInt();
        return move;
    }
}