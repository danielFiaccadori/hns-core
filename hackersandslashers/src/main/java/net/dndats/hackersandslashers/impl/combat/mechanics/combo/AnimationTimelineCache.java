package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    public static final String FIRST_PERSON_CAMERA_BONE = "first_person_camera";

    public record FirstPersonCameraMeta(boolean hasCameraBone, boolean hasPositionKeyframes) {
        public static final FirstPersonCameraMeta NONE = new FirstPersonCameraMeta(false, false);
    }

    private static final Map<String, TreeMap<Float, String>> TIMELINE_CACHE = new HashMap<>();
    private static final Map<String, Float> LENGTH_CACHE = new HashMap<>();
    private static final Map<String, TreeMap<Integer, RootMotionData>> ROOT_MOTION_CACHE = new HashMap<>();
    private static final Map<String, TreeMap<Float, RootMotionData>> ROOT_MOTION_TIMELINE_CACHE = new HashMap<>();
    private static final Map<String, FirstPersonCameraMeta> FIRST_PERSON_CAMERA_META_CACHE = new HashMap<>();
    private static final Gson GSON = new Gson();
    private static final String[] DIRS_TO_SCAN = {"player_animations", "mob_animations"};

    private static ResourceManager activeServerResourceManager = null;
    private static ResourceManager activeClientResourceManager = null;

    public static class RootMotionData {
        public Float xTranslation = null;
        public Float yTranslation = null;
        public Float zTranslation = null;
        public Float rootYaw = null;
        public Float headYaw = null;
        public Float headPitch = null;
        public String positionEasing = null;
        public String rotationEasing = null;
        public String headEasing = null;

        /**
         * Merges another RootMotionData instance into this one, overriding non-null fields.
         */
        public RootMotionData merge(RootMotionData other) {
            if (other.xTranslation != null) this.xTranslation = other.xTranslation;
            if (other.yTranslation != null) this.yTranslation = other.yTranslation;
            if (other.zTranslation != null) this.zTranslation = other.zTranslation;
            if (other.rootYaw != null) this.rootYaw = other.rootYaw;
            if (other.headYaw != null) this.headYaw = other.headYaw;
            if (other.headPitch != null) this.headPitch = other.headPitch;
            if (other.positionEasing != null) this.positionEasing = other.positionEasing;
            if (other.rotationEasing != null) this.rotationEasing = other.rotationEasing;
            if (other.headEasing != null) this.headEasing = other.headEasing;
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
     * Normalizes a Bedrock timeline instruction string by trimming whitespace and stripping trailing semicolons.
     */
    public static String normalizeInstruction(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = raw.trim();
        while (normalized.endsWith(";")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }
        return normalized;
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
     * Retrieves the continuous float-timestamped root motion keyframes (in seconds) for a given animation identifier.
     */
    public static TreeMap<Float, RootMotionData> getRootMotionTimeline(String animId) {
        String cleanId = sanitizeId(animId);
        if (!ROOT_MOTION_TIMELINE_CACHE.containsKey(cleanId)) {
            loadAnimationData(cleanId);
        }
        return ROOT_MOTION_TIMELINE_CACHE.getOrDefault(cleanId, new TreeMap<>());
    }

    /**
     * Checks whether the given animation defines an active root_motion bone timeline.
     */
    public static boolean hasRootMotion(String animId) {
        return !getRootMotionTimeline(animId).isEmpty();
    }

    /**
     * Returns metadata describing whether the animation defines a first_person_camera bone
     * and whether that bone has position keyframes.
     */
    public static FirstPersonCameraMeta getFirstPersonCameraMeta(String animId) {
        String cleanId = sanitizeId(animId);
        if (cleanId.isEmpty()) {
            return FirstPersonCameraMeta.NONE;
        }
        if (!FIRST_PERSON_CAMERA_META_CACHE.containsKey(cleanId)) {
            loadAnimationData(cleanId);
        }
        return FIRST_PERSON_CAMERA_META_CACHE.getOrDefault(cleanId, FirstPersonCameraMeta.NONE);
    }

    /**
     * Parses first_person_camera metadata from a loaded animation JSON document (Bedrock or EmoteCraft format).
     */
    public static FirstPersonCameraMeta parseFirstPersonCameraMeta(JsonObject root, String animId) {
        if (root == null || animId == null || animId.isEmpty()) {
            return FirstPersonCameraMeta.NONE;
        }

        if (root.has("animations") && root.get("animations").isJsonObject()) {
            JsonObject anims = root.getAsJsonObject("animations");
            if (anims.has(animId) && anims.get(animId).isJsonObject()) {
                JsonObject anim = anims.getAsJsonObject(animId);
                if (anim.has("bones") && anim.get("bones").isJsonObject()) {
                    JsonObject bones = anim.getAsJsonObject("bones");
                    if (bones.has(FIRST_PERSON_CAMERA_BONE) && bones.get(FIRST_PERSON_CAMERA_BONE).isJsonObject()) {
                        JsonObject camBone = bones.getAsJsonObject(FIRST_PERSON_CAMERA_BONE);
                        boolean hasPos = hasNonEmptyKeyframeChannel(camBone.get("position"));
                        return new FirstPersonCameraMeta(true, hasPos);
                    }
                }
            }
        }

        if (root.has("emote") && root.get("emote").isJsonObject()) {
            JsonObject emote = root.getAsJsonObject("emote");
            if (emote.has("moves") && emote.get("moves").isJsonArray()) {
                boolean hasBone = false;
                boolean hasPos = false;
                for (JsonElement elem : emote.getAsJsonArray("moves")) {
                    if (!elem.isJsonObject()) continue;
                    JsonObject move = elem.getAsJsonObject();
                    if (move.has(FIRST_PERSON_CAMERA_BONE) && move.get(FIRST_PERSON_CAMERA_BONE).isJsonObject()) {
                        hasBone = true;
                        JsonObject camMove = move.getAsJsonObject(FIRST_PERSON_CAMERA_BONE);
                        if (camMove.has("x") || camMove.has("y") || camMove.has("z")) {
                            hasPos = true;
                        }
                    }
                }
                if (hasBone) {
                    return new FirstPersonCameraMeta(true, hasPos);
                }
            }
        }

        return FirstPersonCameraMeta.NONE;
    }

    private static boolean hasNonEmptyKeyframeChannel(JsonElement channelEl) {
        if (channelEl == null || channelEl.isJsonNull()) {
            return false;
        }
        if (channelEl.isJsonObject()) {
            return !channelEl.getAsJsonObject().isEmpty();
        }
        if (channelEl.isJsonArray()) {
            return !channelEl.getAsJsonArray().isEmpty();
        }
        return true;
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
     * Extracts the 3D vector array from a keyframe JSON element, supporting direct arrays, vector objects, and post objects.
     */
    private static JsonArray extractKeyframeVector(JsonElement el) {
        if (el == null) return null;
        if (el.isJsonArray()) {
            return el.getAsJsonArray();
        }
        if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            if (obj.has("vector") && obj.get("vector").isJsonArray()) {
                return obj.getAsJsonArray("vector");
            }
            if (obj.has("post")) {
                JsonElement postEl = obj.get("post");
                if (postEl.isJsonArray()) {
                    return postEl.getAsJsonArray();
                }
                if (postEl.isJsonObject() && postEl.getAsJsonObject().has("vector")) {
                    return postEl.getAsJsonObject().getAsJsonArray("vector");
                }
            }
        }
        return null;
    }

    /**
     * Extracts the easing name from a keyframe JSON element if specified.
     */
    private static String extractKeyframeEasing(JsonElement el) {
        if (el != null && el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            if (obj.has("easing") && obj.get("easing").isJsonPrimitive()) {
                return obj.get("easing").getAsString();
            }
            if (obj.has("lerp_mode") && obj.get("lerp_mode").isJsonPrimitive()) {
                return obj.get("lerp_mode").getAsString();
            }
            if (obj.has("post") && obj.get("post").isJsonObject()) {
                JsonObject postObj = obj.getAsJsonObject("post");
                if (postObj.has("easing") && postObj.get("easing").isJsonPrimitive()) {
                    return postObj.get("easing").getAsString();
                }
            }
        }
        return null;
    }

    /**
     * Loads and parses animation timeline, length, and root motion data from available resource managers or mod files.
     */
    private static void loadAnimationData(String animId) {
        TreeMap<Float, String> timeline = new TreeMap<>();
        TreeMap<Integer, RootMotionData> rootMotion = new TreeMap<>();
        TreeMap<Float, RootMotionData> rootMotionTimeline = new TreeMap<>();
        float length = 1.0f;
        FirstPersonCameraMeta fpCameraMeta = FirstPersonCameraMeta.NONE;

        try {
            JsonObject root = findAnimationJson(animId);

            if (root != null) {
                fpCameraMeta = parseFirstPersonCameraMeta(root, animId);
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

                            if (bones.has(RootMotionHelper.ROOT_MOTION_BONE)) {
                                JsonObject targetBone = bones.getAsJsonObject(RootMotionHelper.ROOT_MOTION_BONE);

                                if (targetBone.has("position") && targetBone.get("position").isJsonObject()) {
                                    JsonObject pos = targetBone.getAsJsonObject("position");
                                    for (String key : pos.keySet()) {
                                        try {
                                            float timeSec = Float.parseFloat(key);
                                            int tick = Math.round(timeSec * 20.0f);
                                            JsonElement el = pos.get(key);
                                            JsonArray arr = extractKeyframeVector(el);
                                            String easing = extractKeyframeEasing(el);
                                            if (arr != null) {
                                                RootMotionData tickData = rootMotion.computeIfAbsent(tick, k -> new RootMotionData());
                                                RootMotionData floatData = rootMotionTimeline.computeIfAbsent(timeSec, k -> new RootMotionData());
                                                if (arr.size() >= 1) {
                                                    float xVal = -arr.get(0).getAsFloat() / 16.0f;
                                                    tickData.xTranslation = xVal;
                                                    floatData.xTranslation = xVal;
                                                }
                                                if (arr.size() >= 2) {
                                                    float yVal = arr.get(1).getAsFloat() / 16.0f;
                                                    tickData.yTranslation = yVal;
                                                    floatData.yTranslation = yVal;
                                                }
                                                if (arr.size() >= 3) {
                                                    float zVal = -arr.get(2).getAsFloat() / 16.0f;
                                                    tickData.zTranslation = zVal;
                                                    floatData.zTranslation = zVal;
                                                }
                                                if (easing != null) {
                                                    tickData.positionEasing = easing;
                                                    floatData.positionEasing = easing;
                                                }
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                                if (targetBone.has("rotation") && targetBone.get("rotation").isJsonObject()) {
                                    JsonObject rot = targetBone.getAsJsonObject("rotation");
                                    for (String key : rot.keySet()) {
                                        try {
                                            float timeSec = Float.parseFloat(key);
                                            int tick = Math.round(timeSec * 20.0f);
                                            JsonElement el = rot.get(key);
                                            JsonArray arr = extractKeyframeVector(el);
                                            String easing = extractKeyframeEasing(el);
                                            if (arr != null && arr.size() >= 3) {
                                                float yawVal = arr.get(1).getAsFloat();
                                                RootMotionData tickData = rootMotion.computeIfAbsent(tick, k -> new RootMotionData());
                                                RootMotionData floatData = rootMotionTimeline.computeIfAbsent(timeSec, k -> new RootMotionData());
                                                tickData.rootYaw = yawVal;
                                                floatData.rootYaw = yawVal;
                                                if (easing != null) {
                                                    tickData.rotationEasing = easing;
                                                    floatData.rotationEasing = easing;
                                                }
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }

                                if (bones.has("head")) {
                                    JsonObject headBone = bones.getAsJsonObject("head");
                                    if (headBone.has("rotation") && headBone.get("rotation").isJsonObject()) {
                                        JsonObject rot = headBone.getAsJsonObject("rotation");
                                        for (String key : rot.keySet()) {
                                            try {
                                                float timeSec = Float.parseFloat(key);
                                                int tick = Math.round(timeSec * 20.0f);
                                                JsonElement el = rot.get(key);
                                                JsonArray arr = extractKeyframeVector(el);
                                                String easing = extractKeyframeEasing(el);
                                                if (arr != null && arr.size() >= 3) {
                                                    float pitchVal = arr.get(0).getAsFloat();
                                                    float yawVal = arr.get(1).getAsFloat();
                                                    RootMotionData tickData = rootMotion.computeIfAbsent(tick, k -> new RootMotionData());
                                                    RootMotionData floatData = rootMotionTimeline.computeIfAbsent(timeSec, k -> new RootMotionData());
                                                    tickData.headPitch = pitchVal;
                                                    tickData.headYaw = yawVal;
                                                    floatData.headPitch = pitchVal;
                                                    floatData.headYaw = yawVal;
                                                    if (easing != null) {
                                                        tickData.headEasing = easing;
                                                        floatData.headEasing = easing;
                                                    }
                                                }
                                            } catch (Exception ignored) {}
                                        }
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
                                if (move.has("tick") && move.has(RootMotionHelper.ROOT_MOTION_BONE)) {
                                    int tick = move.get("tick").getAsInt();
                                    float timeSec = tick / 20.0f;
                                    JsonObject part = move.getAsJsonObject(RootMotionHelper.ROOT_MOTION_BONE);
                                    if (part != null) {
                                        RootMotionData tickData = rootMotion.computeIfAbsent(tick, k -> new RootMotionData());
                                        RootMotionData floatData = rootMotionTimeline.computeIfAbsent(timeSec, k -> new RootMotionData());
                                        if (part.has("x")) {
                                            float xVal = -part.get("x").getAsFloat();
                                            tickData.xTranslation = xVal;
                                            floatData.xTranslation = xVal;
                                        }
                                        if (part.has("y")) {
                                            float yVal = part.get("y").getAsFloat();
                                            tickData.yTranslation = yVal;
                                            floatData.yTranslation = yVal;
                                        }
                                        if (part.has("z")) {
                                            float zVal = -part.get("z").getAsFloat();
                                            tickData.zTranslation = zVal;
                                            floatData.zTranslation = zVal;
                                        }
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
                            JsonElement rawEl = timelineObj.get(key);
                            String rawStr = null;
                            if (rawEl.isJsonPrimitive()) {
                                rawStr = rawEl.getAsString();
                            } else if (rawEl.isJsonArray() && !rawEl.getAsJsonArray().isEmpty()) {
                                rawStr = rawEl.getAsJsonArray().get(0).getAsString();
                            }
                            String instruction = normalizeInstruction(rawStr);
                            if (!instruction.isEmpty()) {
                                timeline.put(time, instruction);
                            }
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
        for (RootMotionData data : rootMotionTimeline.values()) {
            if ((data.xTranslation != null && Math.abs(data.xTranslation) > RootMotionHelper.TRANSLATION_EPSILON) ||
                (data.yTranslation != null && Math.abs(data.yTranslation) > RootMotionHelper.TRANSLATION_EPSILON) ||
                (data.zTranslation != null && Math.abs(data.zTranslation) > RootMotionHelper.TRANSLATION_EPSILON) ||
                (data.rootYaw != null && Math.abs(data.rootYaw) > RootMotionHelper.ROTATION_EPSILON)) {
                hasActualRootMotion = true;
                break;
            }
        }
        if (!hasActualRootMotion) {
            rootMotion.clear();
            rootMotionTimeline.clear();
        }
        ROOT_MOTION_CACHE.put(animId, rootMotion);
        ROOT_MOTION_TIMELINE_CACHE.put(animId, rootMotionTimeline);
        FIRST_PERSON_CAMERA_META_CACHE.put(animId, fpCameraMeta);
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
        ROOT_MOTION_TIMELINE_CACHE.clear();
        FIRST_PERSON_CAMERA_META_CACHE.clear();
    }
}
