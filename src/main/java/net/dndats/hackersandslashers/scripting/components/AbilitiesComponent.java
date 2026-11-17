package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Component attaching a collection of {@link ResourceLocation} ability entries (with optional
 * {@code param var} overrides) to any {@link ScriptableObject} such as runes, weapons, or fighting styles.
 */
public class AbilitiesComponent implements ScriptComponent {

    /**
     * Represents a single attached ability along with per-instance parameter overrides.
     */
    public record AbilityEntry(ResourceLocation abilityId, Map<String, Object> parameters) {
        public AbilityEntry {
            parameters = parameters != null && !parameters.isEmpty()
                    ? Collections.unmodifiableMap(new LinkedHashMap<>(parameters))
                    : Collections.emptyMap();
        }
    }

    private final List<AbilityEntry> entries;
    private final List<ResourceLocation> abilityIds;

    public AbilitiesComponent(Collection<ResourceLocation> abilityIds) {
        this(buildPlainEntries(abilityIds), true);
    }

    private AbilitiesComponent(List<AbilityEntry> rawEntries, boolean deduplicate) {
        Map<ResourceLocation, AbilityEntry> ordered = new LinkedHashMap<>();
        if (rawEntries != null) {
            for (AbilityEntry entry : rawEntries) {
                if (entry == null || entry.abilityId() == null) {
                    continue;
                }
                if (!deduplicate) {
                    ordered.put(entry.abilityId(), entry);
                } else {
                    ordered.merge(entry.abilityId(), entry, AbilitiesComponent::mergeEntries);
                }
            }
        }
        this.entries = Collections.unmodifiableList(new ArrayList<>(ordered.values()));
        List<ResourceLocation> ids = new ArrayList<>(this.entries.size());
        for (AbilityEntry entry : this.entries) {
            ids.add(entry.abilityId());
        }
        this.abilityIds = Collections.unmodifiableList(ids);
    }

    public static AbilitiesComponent ofEntries(Collection<AbilityEntry> entries) {
        return new AbilitiesComponent(entries != null ? new ArrayList<>(entries) : List.of(), true);
    }

    private static List<AbilityEntry> buildPlainEntries(@Nullable Collection<ResourceLocation> abilityIds) {
        if (abilityIds == null || abilityIds.isEmpty()) {
            return List.of();
        }
        List<AbilityEntry> list = new ArrayList<>(abilityIds.size());
        for (ResourceLocation id : abilityIds) {
            if (id != null) {
                list.add(new AbilityEntry(id, Collections.emptyMap()));
            }
        }
        return list;
    }

    private static AbilityEntry mergeEntries(AbilityEntry base, AbilityEntry override) {
        if (override.parameters().isEmpty() && base.parameters().isEmpty()) {
            return override;
        }
        Map<String, Object> mergedParams = new LinkedHashMap<>(base.parameters());
        mergedParams.putAll(override.parameters());
        return new AbilityEntry(override.abilityId(), mergedParams);
    }

    @Override
    public String getComponentId() {
        return "abilities";
    }

    /**
     * Returns the immutable ordered collection of attached ability identifiers.
     *
     * @return Collection of ability {@link ResourceLocation} IDs.
     */
    public Collection<ResourceLocation> getAbilityIds() {
        return this.abilityIds;
    }

    /**
     * Returns the immutable ordered list of attached ability entries including any parameter overrides.
     *
     * @return List of {@link AbilityEntry} items.
     */
    public List<AbilityEntry> getEntries() {
        return this.entries;
    }

    /**
     * Merges abilities from a fallback parent (e.g. a {@code FightStyle}) underneath this component's
     * entries, overriding parameters whenever the same ability ID appears in both.
     *
     * @param fallback Fallback parent abilities component.
     * @return Combined {@link AbilitiesComponent}.
     */
    public AbilitiesComponent mergeWith(@Nullable AbilitiesComponent fallback) {
        if (fallback == null || fallback.entries.isEmpty()) {
            return this;
        }
        List<AbilityEntry> combined = new ArrayList<>(fallback.entries.size() + this.entries.size());
        combined.addAll(fallback.entries);
        combined.addAll(this.entries);
        return new AbilitiesComponent(combined, true);
    }

    /**
     * Serializes the attached ability entries into a {@link JsonArray} for network sync.
     * Plain abilities serialize as strings; parameterized abilities serialize as JSON objects with {@code id}.
     *
     * @return JSON array containing string IDs or configured parameter objects.
     */
    public JsonArray toJsonArray() {
        JsonArray array = new JsonArray();
        for (AbilityEntry entry : this.entries) {
            if (entry.parameters().isEmpty()) {
                array.add(entry.abilityId().toString());
            } else {
                JsonObject obj = new JsonObject();
                obj.addProperty("id", entry.abilityId().toString());
                for (Map.Entry<String, Object> param : entry.parameters().entrySet()) {
                    obj.add(param.getKey(), HnsParserHelper.javaObjectToJsonElement(param.getValue()));
                }
                array.add(obj);
            }
        }
        return array;
    }

    /**
     * Parses an {@link AbilitiesComponent} from a JSON array of string IDs and/or
     * parameterized entry objects ({@code "id" { param = value }}), or a single entry.
     *
     * @param element The JSON element representing attached abilities.
     * @return Populated {@link AbilitiesComponent}, or null if no valid entries were present.
     */
    public static AbilitiesComponent fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }

        List<AbilityEntry> parsedEntries = new ArrayList<>();
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            for (JsonElement item : arr) {
                addIfValidEntry(item, parsedEntries);
            }
        } else {
            addIfValidEntry(element, parsedEntries);
        }

        return parsedEntries.isEmpty() ? null : new AbilitiesComponent(parsedEntries, true);
    }

    private static void addIfValidEntry(JsonElement item, List<AbilityEntry> accumulator) {
        if (item == null || item.isJsonNull()) {
            return;
        }
        if (item.isJsonPrimitive()) {
            String raw = item.getAsString();
            ResourceLocation id = parseAbilityId(raw);
            if (id != null) {
                accumulator.add(new AbilityEntry(id, Collections.emptyMap()));
            }
            return;
        }
        if (item.isJsonObject()) {
            JsonObject obj = item.getAsJsonObject();
            if (!obj.has("id") || !obj.get("id").isJsonPrimitive()) {
                return;
            }
            ResourceLocation id = parseAbilityId(obj.get("id").getAsString());
            if (id == null) {
                return;
            }
            Map<String, Object> params = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if ("id".equals(entry.getKey())) {
                    continue;
                }
                params.put(entry.getKey(), HnsParserHelper.jsonElementToJavaObject(entry.getValue()));
            }
            accumulator.add(new AbilityEntry(id, params));
        }
    }

    @Nullable
    private static ResourceLocation parseAbilityId(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(raw.trim());
    }
}
