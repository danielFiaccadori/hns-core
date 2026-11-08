package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import org.jetbrains.annotations.NotNull;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

public class AnimationTimelineCache implements ResourceManagerReloadListener {

    public static final AnimationTimelineCache INSTANCE = new AnimationTimelineCache();

    private static final Map<String, TreeMap<Float, String>> TIMELINE_CACHE = new HashMap<>();
    private static final Map<String, Float> LENGTH_CACHE = new HashMap<>();
    private static final Map<String, TreeMap<Integer, RootMotionData>> ROOT_MOTION_CACHE = new HashMap<>();
    private static final Gson GSON = new Gson();
    private static final String[] DIRS_TO_SCAN = {"player_animations", "mob_animations"};

    private static ResourceManager activeServerResourceManager = null;
    private static ResourceManager activeClientResourceManager = null;

    public static class RootMotionData {
        public Float yTranslation = null;
        public Float rootYaw = null;
        public Float headYaw = null;
        public Float headPitch = null;

        /**
         * Merges another RootMotionData instance into this one, overriding non-null fields.
         */
        public RootMotionData merge(RootMotionData other) {
            if (other.yTranslation != null) this.yTranslation = other.yTranslation;
            if (other.rootYaw != null) this.rootYaw = other.rootYaw;
            if (other.headYaw != null) this.headYaw = other.headYaw;
            if (other.headPitch != null) this.headPitch = other.headPitch;
            return this;
        }
    }

    /**
     * Reloads and clears the animation timeline cache when server datapacks are reloaded.
     */
    @Override
    public void onResourceManagerReload(@NotNull ResourceManager resourceManager) {
        activeServerResourceManager = resourceManager;
        clearCache();
    }

    /**
     * Sets the client ResourceManager reference and clears cached timelines on client resource reload.
     */
    public static void onClientResourceReload(ResourceManager resourceManager) {
        activeClientResourceManager = resourceManager;
        clearCache();
    }

    /**
     * Retrieves the instruction timeline map for a given animation identifier.
     */
    public static TreeMap<Float, String> getTimeline(String animId) {
        String cleanId = sanitizeId(animId);
        if (!TIMELINE_CACHE.containsKey(cleanId)) {
            loadAnimationData(cleanId);
        }
        return TIMELINE_CACHE.getOrDefault(cleanId, new TreeMap<>());
    }

    /**
     * Searches for a timeline instruction by tag or prefix and returns its timestamp in seconds.
     *
     * @param animId The animation identifier (with or without namespace).
     * @param instructionTag The instruction string or prefix to find.
     * @return The timestamp in seconds if found, or null if the tag is not present.
     */
    public static Float getInstructionTime(String animId, String instructionTag) {
        if (animId == null || instructionTag == null) return null;
        TreeMap<Float, String> timeline = getTimeline(animId);
        if (timeline.isEmpty()) return null;

        for (Map.Entry<Float, String> entry : timeline.entrySet()) {
            String val = entry.getValue();
            if (val.equals(instructionTag) || val.startsWith(instructionTag + ":")) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Retrieves the unsheathe start timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getUnsheatheStartTime(String animId) {
        return getInstructionTime(animId, "unsheathe_start");
    }

    /**
     * Retrieves the unsheathe end timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getUnsheatheEndTime(String animId) {
        return getInstructionTime(animId, "unsheathe_end");
    }

    /**
     * Retrieves the sheathe start timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getSheatheStartTime(String animId) {
        return getInstructionTime(animId, "sheathe_start");
    }

    /**
     * Retrieves the sheathe end timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getSheatheEndTime(String animId) {
        return getInstructionTime(animId, "sheathe_end");
    }

    /**
     * Retrieves the jump start timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getJumpStartTime(String animId) {
        return getInstructionTime(animId, "jump_start");
    }

    /**
     * Retrieves the jump vertex (apex) timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getJumpVertexTime(String animId) {
        return getInstructionTime(animId, "jump_vertex");
    }

    /**
     * Retrieves the jump landing/recovery timestamp in seconds for a given animation.
     *
     * @param animId The animation identifier.
     * @return The timestamp in seconds if defined, or null.
     */
    public static Float getJumpEndTime(String animId) {
        return getInstructionTime(animId, "jump_end");
    }

    /**
     * Retrieves the duration in seconds for a given animation identifier.
     */
    public static float getAnimationLength(String animId) {
        String cleanId = sanitizeId(animId);
        if (!LENGTH_CACHE.containsKey(cleanId)) {
            loadAnimationData(cleanId);
        }
        return LENGTH_CACHE.getOrDefault(cleanId, 1.0f);
    }

    /**
     * Retrieves the tick-indexed root motion keyframes for a given animation identifier.
     */
    public static TreeMap<Integer, RootMotionData> getRootMotion(String animId) {
        String cleanId = sanitizeId(animId);
        if (!ROOT_MOTION_CACHE.containsKey(cleanId)) {
            loadAnimationData(cleanId);
        }
        return ROOT_MOTION_CACHE.getOrDefault(cleanId, new TreeMap<>());
    }

    /**
     * Strips namespace prefixes from the animation identifier so it matches the JSON animation key.
     */
    private static String sanitizeId(String animId) {
        if (animId == null) return "";
        int colonIdx = animId.indexOf(':');
        return colonIdx >= 0 ? animId.substring(colonIdx + 1) : animId;
    }

    /**
     * Loads and parses animation timeline, length, and root motion data from available resource managers or mod files.
     */
    private static void loadAnimationData(String animId) {
        TreeMap<Float, String> timeline = new TreeMap<>();
        TreeMap<Integer, RootMotionData> rootMotion = new TreeMap<>();
        float length = 1.0f;

        try {
            JsonObject root = findAnimationJson(animId);

            if (root != null) {
                JsonObject timelineObj = null;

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
                                            JsonElement el = pos.get(key);
                                            JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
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
                                            JsonElement el = rot.get(key);
                                            JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
                                            if (arr != null && arr.size() >= 3) {
                                                rootMotion.computeIfAbsent(tick, k -> new RootMotionData()).rootYaw = arr.get(1).getAsFloat();
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                            }

                            if (bones.has("head")) {
                                JsonObject headBone = bones.getAsJsonObject("head");
                                if (headBone.has("rotation") && headBone.get("rotation").isJsonObject()) {
                                    JsonObject rot = headBone.getAsJsonObject("rotation");
                                    for (String key : rot.keySet()) {
                                        try {
                                            int tick = Math.round(Float.parseFloat(key) * 20.0f);
                                            JsonElement el = rot.get(key);
                                            JsonArray arr = el.isJsonArray() ? el.getAsJsonArray() : (el.isJsonObject() && el.getAsJsonObject().has("vector") ? el.getAsJsonObject().getAsJsonArray("vector") : null);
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
                        JsonArray moves = emote.getAsJsonArray("moves");
                        for (JsonElement elem : moves) {
                            if (elem.isJsonObject()) {
                                JsonObject move = elem.getAsJsonObject();
                                if (move.has("tick") && move.has("torso")) {
                                    int tick = move.get("tick").getAsInt();
                                    JsonObject torso = move.getAsJsonObject("torso");
                                    if (torso.has("y")) {
                                        rootMotion.computeIfAbsent(tick, k -> new RootMotionData()).yTranslation = torso.get("y").getAsFloat();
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
                        } catch (NumberFormatException ignored) {}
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

    /**
     * Searches for the animation JSON across client resources, server datapacks, and loaded mod containers.
     */
    private static JsonObject findAnimationJson(String animId) {
        if (activeClientResourceManager != null) {
            JsonObject found = searchInResourceManager(activeClientResourceManager, animId);
            if (found != null) return found;
        }

        if (activeServerResourceManager != null) {
            JsonObject found = searchInResourceManager(activeServerResourceManager, animId);
            if (found != null) return found;
        }

        return searchInModFiles(animId);
    }

    /**
     * Searches a Minecraft ResourceManager for the animation JSON in player_animations and mob_animations folders.
     */
    private static JsonObject searchInResourceManager(ResourceManager manager, String animId) {
        for (String dir : DIRS_TO_SCAN) {
            ResourceLocation directLoc = ResourceLocation.fromNamespaceAndPath("hackersandslashers", dir + "/" + animId + ".json");
            var directResource = manager.getResource(directLoc);
            if (directResource.isPresent()) {
                try (var reader = new InputStreamReader(directResource.get().open(), StandardCharsets.UTF_8)) {
                    JsonObject candidate = GSON.fromJson(reader, JsonObject.class);
                    if (matchesAnimation(candidate, animId)) {
                        return candidate;
                    }
                } catch (Exception ignored) {}
            }
        }

        for (String dir : DIRS_TO_SCAN) {
            Map<ResourceLocation, Resource> allResources = manager.listResources(dir, path -> path.getPath().endsWith(".json"));
            for (Resource res : allResources.values()) {
                try (var reader = new InputStreamReader(res.open(), StandardCharsets.UTF_8)) {
                    JsonObject candidate = GSON.fromJson(reader, JsonObject.class);
                    if (matchesAnimation(candidate, animId)) {
                        return candidate;
                    }
                } catch (Exception ignored) {}
            }
        }

        return null;
    }

    /**
     * Searches all loaded mod containers directly for animation JSON files in assets or data directories.
     */
    private static JsonObject searchInModFiles(String animId) {
        if (ModList.get() == null) return null;

        String[] rootTypes = {"assets", "data"};

        for (IModFileInfo modFileInfo : ModList.get().getModFiles()) {
            var modFile = modFileInfo.getFile();
            for (var modInfo : modFileInfo.getMods()) {
                String namespace = modInfo.getModId();
                for (String rootType : rootTypes) {
                    for (String dir : DIRS_TO_SCAN) {
                        Path directPath = modFile.findResource(rootType, namespace, dir, animId + ".json");
                        if (Files.exists(directPath)) {
                            try (var reader = Files.newBufferedReader(directPath, StandardCharsets.UTF_8)) {
                                JsonObject candidate = GSON.fromJson(reader, JsonObject.class);
                                if (matchesAnimation(candidate, animId)) {
                                    return candidate;
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
        }

        for (IModFileInfo modFileInfo : ModList.get().getModFiles()) {
            var modFile = modFileInfo.getFile();
            for (var modInfo : modFileInfo.getMods()) {
                String namespace = modInfo.getModId();
                for (String rootType : rootTypes) {
                    for (String dir : DIRS_TO_SCAN) {
                        Path dirPath = modFile.findResource(rootType, namespace, dir);
                        if (Files.exists(dirPath) && Files.isDirectory(dirPath)) {
                            try (Stream<Path> paths = Files.walk(dirPath)) {
                                for (Path filePath : (Iterable<Path>) paths::iterator) {
                                    if (Files.isRegularFile(filePath) && filePath.toString().endsWith(".json")) {
                                        try (var reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
                                            JsonObject candidate = GSON.fromJson(reader, JsonObject.class);
                                            if (matchesAnimation(candidate, animId)) {
                                                return candidate;
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
        }

        return null;
    }

    /**
     * Checks if a parsed JSON object contains the requested animation definition in Bedrock or EmoteCraft format.
     */
    private static boolean matchesAnimation(JsonObject candidate, String animId) {
        if (candidate == null) return false;
        if (candidate.has("animations") && candidate.getAsJsonObject("animations").has(animId)) {
            return true;
        }
        return candidate.has("emote") && candidate.has("name") && candidate.get("name").getAsString().equals(animId);
    }

    /**
     * Clears all cached timelines, lengths, and root motion entries.
     */
    public static void clearCache() {
        TIMELINE_CACHE.clear();
        LENGTH_CACHE.clear();
        ROOT_MOTION_CACHE.clear();
    }
}
