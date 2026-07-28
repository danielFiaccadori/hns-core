package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

@OnlyIn(Dist.CLIENT)
public class AnimationTimelineCache {
    private static final Map<String, TreeMap<Float, String>> TIMELINE_CACHE = new HashMap<>();
    private static final Map<String, Float> LENGTH_CACHE = new HashMap<>();
    private static final Gson GSON = new Gson();

    public static TreeMap<Float, String> getTimeline(String animId) {
        if (!TIMELINE_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        return TIMELINE_CACHE.getOrDefault(animId, new TreeMap<>());
    }

    public static float getAnimationLength(String animId) {
        if (!LENGTH_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        // Default fallback 1.0s if not found
        return LENGTH_CACHE.getOrDefault(animId, 1.0f);
    }

    private static void loadAnimationData(String animId) {
        TreeMap<Float, String> timeline = new TreeMap<>();
        float length = 1.0f;
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "player_animations/" + animId + ".json");
        
        try {
            var resourceManager = Minecraft.getInstance().getResourceManager();
            var resource = resourceManager.getResource(loc);
            
            if (resource.isPresent()) {
                try (var reader = new InputStreamReader(resource.get().open())) {
                    JsonObject root = GSON.fromJson(reader, JsonObject.class);
                    JsonObject timelineObj = null;

                    // Bedrock format
                    if (root.has("animations")) {
                        JsonObject anims = root.getAsJsonObject("animations");
                        if (anims.has(animId)) {
                            JsonObject anim = anims.getAsJsonObject(animId);
                            if (anim.has("timeline")) {
                                timelineObj = anim.getAsJsonObject("timeline");
                            }
                            if (anim.has("animation_length")) {
                                length = anim.get("animation_length").getAsFloat();
                            }
                        }
                    }
                    
                    // EmoteCraft format
                    if (root.has("emote")) {
                        JsonObject emote = root.getAsJsonObject("emote");
                        if (emote.has("timeline")) {
                            timelineObj = emote.getAsJsonObject("timeline");
                        }
                        if (emote.has("stopTick")) {
                            length = emote.get("stopTick").getAsInt() / 20.0f;
                        } else if (emote.has("endTick")) {
                            length = emote.get("endTick").getAsInt() / 20.0f;
                        }
                    }

                    if (timelineObj != null) {
                        for (String key : timelineObj.keySet()) {
                            try {
                                float time = Float.parseFloat(key);
                                String instruction = timelineObj.get(key).getAsString();
                                timeline.put(time, instruction);
                            } catch (NumberFormatException e) {
                                // Ignore invalid keys
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            // File not found or other parsing error
        }

        TIMELINE_CACHE.put(animId, timeline);
        LENGTH_CACHE.put(animId, length);
    }

    public static void clearCache() {
        TIMELINE_CACHE.clear();
        LENGTH_CACHE.clear();
    }
}
