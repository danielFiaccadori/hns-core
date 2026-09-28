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
    public static class RootMotionData {
        public Float yTranslation = null;
        public Float rootYaw = null;
        public Float headYaw = null;
        public Float headPitch = null;
        
        public RootMotionData merge(RootMotionData other) {
            if (other.yTranslation != null) this.yTranslation = other.yTranslation;
            if (other.rootYaw != null) this.rootYaw = other.rootYaw;
            if (other.headYaw != null) this.headYaw = other.headYaw;
            if (other.headPitch != null) this.headPitch = other.headPitch;
            return this;
        }
    }

    private static final Map<String, TreeMap<Integer, RootMotionData>> ROOT_MOTION_CACHE = new HashMap<>();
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
    
    public static TreeMap<Integer, RootMotionData> getRootMotion(String animId) {
        animId = animId.replace("hackersandslashers:", "");
        if (!ROOT_MOTION_CACHE.containsKey(animId)) {
            loadAnimationData(animId);
        }
        return ROOT_MOTION_CACHE.getOrDefault(animId, new TreeMap<>());
    }

    private static void loadAnimationData(String animId) {
        TreeMap<Float, String> timeline = new TreeMap<>();
        TreeMap<Integer, RootMotionData> rootMotion = new TreeMap<>();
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
                            
                            // 1. Extração de Root/Torso (Y Translation e Root Yaw)
                            JsonObject targetBone = null;
                            if (bones.has("root")) {
                                targetBone = bones.getAsJsonObject("root");
                            } else if (bones.has("torso")) {
                                targetBone = bones.getAsJsonObject("torso");
                            }
                            
                            if (targetBone != null) {
                                if (targetBone.has("position") && targetBone.get("position").isJsonObject()) {
                                    JsonObject pos = targetBone.getAsJsonObject("position");
                                    for (String key : pos.keySet()) {
                                        try {
                                            int tick = Math.round(Float.parseFloat(key) * 20.0f);
                                            com.google.gson.JsonElement el = pos.get(key);
                                            com.google.gson.JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
                                            if (arr != null && arr.size() >= 2) {
                                                rootMotion.computeIfAbsent(tick, k -> new RootMotionData()).yTranslation = arr.get(1).getAsFloat() / 16.0f;
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                                if (targetBone.has("rotation") && targetBone.get("rotation").isJsonObject()) {
                                    JsonObject rot = targetBone.getAsJsonObject("rotation");
                                    for (String key : rot.keySet()) {
                                        try {
                                            int tick = Math.round(Float.parseFloat(key) * 20.0f);
                                            com.google.gson.JsonElement el = rot.get(key);
                                            com.google.gson.JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
                                            if (arr != null && arr.size() >= 3) {
                                                // Blockbench rotation is [X (Pitch), Y (Yaw), Z (Roll)]
                                                rootMotion.computeIfAbsent(tick, k -> new RootMotionData()).rootYaw = arr.get(1).getAsFloat();
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                            }
                            
                            // 2. Extração da Cabeça (Head Yaw e Head Pitch)
                            if (bones.has("head")) {
                                JsonObject headBone = bones.getAsJsonObject("head");
                                if (headBone.has("rotation") && headBone.get("rotation").isJsonObject()) {
                                    JsonObject rot = headBone.getAsJsonObject("rotation");
                                    for (String key : rot.keySet()) {
                                        try {
                                            int tick = Math.round(Float.parseFloat(key) * 20.0f);
                                            com.google.gson.JsonElement el = rot.get(key);
                                            com.google.gson.JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
                                            if (arr != null && arr.size() >= 3) {
                                                RootMotionData data = rootMotion.computeIfAbsent(tick, k -> new RootMotionData());
                                                data.headPitch = arr.get(0).getAsFloat();
                                                data.headYaw = arr.get(1).getAsFloat();
                                            }
                                        } catch (Exception ignored) {}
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
                                        rootMotion.computeIfAbsent(tick, k -> new RootMotionData()).yTranslation = torso.get("y").getAsFloat() / 16.0f;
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
        for (RootMotionData data : rootMotion.values()) {
            if ((data.yTranslation != null && Math.abs(data.yTranslation) > 0.05f) ||
                (data.rootYaw != null && Math.abs(data.rootYaw) > 1.0f) ||
                (data.headYaw != null && Math.abs(data.headYaw) > 1.0f) ||
                (data.headPitch != null && Math.abs(data.headPitch) > 1.0f)) {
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
