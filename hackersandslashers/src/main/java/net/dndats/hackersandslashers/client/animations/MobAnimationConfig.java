package net.dndats.hackersandslashers.client.animations;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class MobAnimationConfig {
    public Map<String, AnimationData> animations = new HashMap<>();

    public static class AnimationData {
        public ResourceLocation file;
        public int fadeInMs = 0;
        public int fadeOutMs = 0;

        public static AnimationData fromJson(JsonObject json) {
            AnimationData data = new AnimationData();
            if (json.has("file")) {
                data.file = ResourceLocation.parse(json.get("file").getAsString());
            }
            if (json.has("fade_in_ms")) {
                data.fadeInMs = json.get("fade_in_ms").getAsInt();
            }
            if (json.has("fade_out_ms")) {
                data.fadeOutMs = json.get("fade_out_ms").getAsInt();
            }
            return data;
        }
    }

    public static MobAnimationConfig fromJson(JsonObject json) {
        MobAnimationConfig config = new MobAnimationConfig();
        if (json.has("animations")) {
            JsonObject animsObj = json.getAsJsonObject("animations");
            for (String key : animsObj.keySet()) {
                config.animations.put(key, AnimationData.fromJson(animsObj.getAsJsonObject(key)));
            }
        }
        return config;
    }
}
