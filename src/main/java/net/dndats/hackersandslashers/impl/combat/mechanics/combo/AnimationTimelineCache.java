package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import net.dndats.hackersandslashers.utils.FancyLogger;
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
    private static final Map<String, TreeMap<Integer, Float>> ROOT_MOTION_CACHE = new HashMap<>();
    private static final Gson GSON = new Gson();

    public static TreeMap<Float, String> getTimeline(String animId) {
        animId = animId.replace("hackersandslashers:", "");
        if (!TIMELINE_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        return TIMELINE_CACHE.getOrDefault(animId, new TreeMap<>());
    }

    public static float getAnimationLength(String animId) {
        animId = animId.replace("hackersandslashers:", "");
        if (!LENGTH_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        // Default fallback 1.0s if not found
        return LENGTH_CACHE.getOrDefault(animId, 1.0f);
    }
    
    public static TreeMap<Integer, Float> getRootMotion(String animId) {
        animId = animId.replace("hackersandslashers:", "");
        if (!ROOT_MOTION_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        return ROOT_MOTION_CACHE.getOrDefault(animId, new TreeMap<>());
    }

    private static void loadAnimationData(String animId) {
        TreeMap<Float, String> timeline = new TreeMap<>();
        TreeMap<Integer, Float> rootMotion = new TreeMap<>();
        float length = 1.0f;

        try {
            var resourceManager = Minecraft.getInstance().getResourceManager();
            JsonObject root = null;

            // Strategy 1: Try direct file match (animId.json)
            String[] dirsToScan = {"player_animations", "mob_animations"};
            
            for (String dir : dirsToScan) {
                ResourceLocation directLoc = ResourceLocation.fromNamespaceAndPath("hackersandslashers", dir + "/" + animId + ".json");
                var directResource = resourceManager.getResource(directLoc);
                if (directResource.isPresent()) {
                    try (var reader = new InputStreamReader(directResource.get().open())) {
                        root = GSON.fromJson(reader, JsonObject.class);
                        break;
                    }
                }
            }

            // Strategy 2: If direct file didn't contain the animation (or didn't exist),
            // scan all JSON files in the directories
            if (root == null || (root.has("animations") && !root.getAsJsonObject("animations").has(animId) && !root.has("emote"))) {
                root = null; // Reset so we search
                
                for (String dir : dirsToScan) {
                    var allResources = resourceManager.listResources(dir, path -> path.getPath().endsWith(".json") && path.getNamespace().equals("hackersandslashers"));

                    for (var entry : allResources.entrySet()) {
                        try (var reader = new InputStreamReader(entry.getValue().open())) {
                            JsonObject candidate = GSON.fromJson(reader, JsonObject.class);
                            if (candidate.has("animations") && candidate.getAsJsonObject("animations").has(animId)) {
                                root = candidate;
                                break;
                            } else if (candidate.has("emote") && candidate.has("name") && candidate.get("name").getAsString().equals(animId)) {
                                root = candidate;
                                break;
                            }
                        } catch (Exception ignored) {}
                    }
                    if (root != null) break;
                }
            }

            if (root != null) {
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
                        if (anim.has("sound_effects")) {
                            JsonObject soundsObj = anim.getAsJsonObject("sound_effects");
                            if (timelineObj == null) {
                                timelineObj = new JsonObject();
                            }
                            for (String key : soundsObj.keySet()) {
                                JsonObject soundEntry = soundsObj.getAsJsonObject(key);
                                if (soundEntry.has("effect") && soundEntry.has("locator")) {
                                    String locator = soundEntry.get("locator").getAsString();
                                    String effect = soundEntry.get("effect").getAsString();
                                    timelineObj.addProperty(key, locator + ":" + effect);
                                }
                            }
                        }
                        
                        if (anim.has("bones")) {
                            JsonObject bones = anim.getAsJsonObject("bones");
                            if (bones.has("torso")) {
                                JsonObject torso = bones.getAsJsonObject("torso");
                                if (torso.has("position")) {
                                    if (torso.get("position").isJsonObject()) {
                                        JsonObject pos = torso.getAsJsonObject("position");
                                        for (String key : pos.keySet()) {
                                            try {
                                                float time = Float.parseFloat(key);
                                                int tick = Math.round(time * 20.0f);
                                                com.google.gson.JsonArray arr = pos.getAsJsonArray(key);
                                                if (arr.size() >= 2) {
                                                    rootMotion.put(tick, arr.get(1).getAsFloat());
                                                }
                                            } catch (Exception ignored) {}
                                        }
                                    }
                                }
                            }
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
                    if (emote.has("moves")) {
                        com.google.gson.JsonArray moves = emote.getAsJsonArray("moves");
                        for (com.google.gson.JsonElement elem : moves) {
                            if (elem.isJsonObject()) {
                                JsonObject move = elem.getAsJsonObject();
                                if (move.has("tick") && move.has("torso")) {
                                    int tick = move.get("tick").getAsInt();
                                    JsonObject torso = move.getAsJsonObject("torso");
                                    if (torso.has("y")) {
                                        rootMotion.put(tick, torso.get("y").getAsFloat());
                                    }
                                }
                            }
                        }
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
        } catch (Exception e) {
            FancyLogger.log(e);
        }

        TIMELINE_CACHE.put(animId, timeline);
        LENGTH_CACHE.put(animId, length);
        
        boolean hasActualRootMotion = false;
        for (float y : rootMotion.values()) {
            if (Math.abs(y) > 0.05f) {
                hasActualRootMotion = true;
                break;
            }
        }
        if (!hasActualRootMotion) {
            rootMotion.clear();
        }
        ROOT_MOTION_CACHE.put(animId, rootMotion);
    }

    public static void clearCache() {
        TIMELINE_CACHE.clear();
        LENGTH_CACHE.clear();
        ROOT_MOTION_CACHE.clear();
    }
}
