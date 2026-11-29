package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe host-agnostic registry tracking loaded {@link ScriptableObject} instances
 * by canonical {@link ResourceLocation} and unique short path for cross-script {@code public} member resolution.
 */
public final class PublicScriptRegistry {

    private static final Map<String, Map<ResourceLocation, ScriptableObject>> CATEGORY_STORES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ScriptableObject> BY_ID = new ConcurrentHashMap<>();
    private static final Map<String, ScriptableObject> BY_SHORT_NAME = new ConcurrentHashMap<>();

    private PublicScriptRegistry() {
    }

    /**
     * Atomically replaces all objects registered under a loader category and refreshes lookup indices.
     *
     * @param category Unique loader category identifier (e.g. {@code "ability"}, {@code "combat_item"}).
     * @param objects  Loaded {@link ScriptableObject} instances belonging to the category.
     */
    public static synchronized void replaceCategory(
            String category,
            @Nullable Collection<? extends ScriptableObject> objects
    ) {
        if (category == null || category.isBlank()) {
            return;
        }
        Map<ResourceLocation, ScriptableObject> bucket = new ConcurrentHashMap<>();
        if (objects != null) {
            for (ScriptableObject obj : objects) {
                if (obj != null && obj.getId() != null) {
                    bucket.put(obj.getId(), obj);
                }
            }
        }
        CATEGORY_STORES.put(category, bucket);
        rebuildIndices();
    }

    /**
     * Registers or updates a single {@link ScriptableObject} (primarily for dynamic registration and tests).
     *
     * @param object Scriptable object with a non-null canonical {@link ResourceLocation} ID.
     */
    public static synchronized void register(@Nullable ScriptableObject object) {
        if (object == null || object.getId() == null) {
            return;
        }
        CATEGORY_STORES.computeIfAbsent("manual", k -> new ConcurrentHashMap<>())
                .put(object.getId(), object);
        rebuildIndices();
    }

    /**
     * Clears all registered categories and lookup indices (primarily for test isolation).
     */
    public static synchronized void clear() {
        CATEGORY_STORES.clear();
        BY_ID.clear();
        BY_SHORT_NAME.clear();
    }

    /**
     * Resolves a {@link ScriptableObject} by canonical {@code namespace:path} ID or short path name.
     *
     * @param scriptIdOrShortName Script reference written in HnScript (e.g. {@code brutal_strike} or {@code hackersandslashers:brutal_strike}).
     * @return Matching {@link ScriptableObject}, or {@code null} if unknown.
     */
    @Nullable
    public static ScriptableObject resolve(@Nullable String scriptIdOrShortName) {
        if (scriptIdOrShortName == null || scriptIdOrShortName.isBlank()) {
            return null;
        }
        String trimmed = scriptIdOrShortName.trim();
        if (trimmed.contains(":")) {
            ResourceLocation parsed = ResourceLocation.tryParse(trimmed.toLowerCase(Locale.ROOT));
            if (parsed != null) {
                ScriptableObject exact = BY_ID.get(parsed);
                if (exact != null) {
                    return exact;
                }
            }
        }
        return BY_SHORT_NAME.get(trimmed.toLowerCase(Locale.ROOT));
    }

    /**
     * Checks whether a reference string matches a target canonical ID by exact ID or simple path name.
     *
     * @param scriptRef   Script reference written in HnScript.
     * @param canonicalId Canonical {@code namespace:path} ID string.
     * @return {@code true} if the reference refers to {@code canonicalId}.
     */
    public static boolean matchesReference(@Nullable String scriptRef, @Nullable String canonicalId) {
        if (scriptRef == null || canonicalId == null) {
            return false;
        }
        String normRef = scriptRef.trim().toLowerCase(Locale.ROOT);
        String normCanonical = canonicalId.trim().toLowerCase(Locale.ROOT);
        if (normRef.equals(normCanonical)) {
            return true;
        }
        int colonIdx = normCanonical.indexOf(':');
        if (colonIdx >= 0 && colonIdx + 1 < normCanonical.length()) {
            return normRef.equals(normCanonical.substring(colonIdx + 1));
        }
        return false;
    }

    private static void rebuildIndices() {
        BY_ID.clear();
        BY_SHORT_NAME.clear();
        for (Map<ResourceLocation, ScriptableObject> bucket : CATEGORY_STORES.values()) {
            for (Map.Entry<ResourceLocation, ScriptableObject> entry : bucket.entrySet()) {
                ResourceLocation id = entry.getKey();
                ScriptableObject obj = entry.getValue();
                BY_ID.put(id, obj);

                String path = id.getPath().toLowerCase(Locale.ROOT);
                ScriptableObject existing = BY_SHORT_NAME.get(path);
                if (existing == null || ("hackersandslashers".equals(id.getNamespace())
                        && existing.getId() != null
                        && !"hackersandslashers".equals(existing.getId().getNamespace()))) {
                    BY_SHORT_NAME.put(path, obj);
                }
            }
        }
    }
}
