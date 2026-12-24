package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PublicScriptRegistry {

    private static final Map<String, Map<ResourceLocation, ScriptableObject>> CATEGORY_STORES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ScriptableObject> BY_ID = new ConcurrentHashMap<>();
    private static final Map<String, ScriptableObject> BY_SHORT_NAME = new ConcurrentHashMap<>();

    private PublicScriptRegistry() {
    }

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

    public static synchronized void register(@Nullable ScriptableObject object) {
        if (object == null || object.getId() == null) {
            return;
        }
        CATEGORY_STORES.computeIfAbsent("manual", k -> new ConcurrentHashMap<>())
                .put(object.getId(), object);
        rebuildIndices();
    }

    public static synchronized void clear() {
        CATEGORY_STORES.clear();
        BY_ID.clear();
        BY_SHORT_NAME.clear();
    }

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
        String defaultNs = HnScriptMod.defaultNamespace();
        for (Map<ResourceLocation, ScriptableObject> bucket : CATEGORY_STORES.values()) {
            for (Map.Entry<ResourceLocation, ScriptableObject> entry : bucket.entrySet()) {
                ResourceLocation id = entry.getKey();
                ScriptableObject obj = entry.getValue();
                BY_ID.put(id, obj);

                String path = id.getPath().toLowerCase(Locale.ROOT);
                ScriptableObject existing = BY_SHORT_NAME.get(path);
                if (existing == null || (defaultNs.equals(id.getNamespace())
                        && existing.getId() != null
                        && !defaultNs.equals(existing.getId().getNamespace()))) {
                    BY_SHORT_NAME.put(path, obj);
                }
            }
        }
    }
}
