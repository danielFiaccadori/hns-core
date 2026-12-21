package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Component attaching a collection of {@link ResourceLocation} ability entries (with optional
 * {@code |} fallback chains and {@code param var} overrides) to any {@link ScriptableObject}
 * such as runes, weapons, or fighting styles.
 */
@HnsComponent(
        value = "abilities",
        targets = {CombatItem.class, RuneDefinition.class},
        scope = PropertyScope.ROOT_ONLY,
        allowDynamicKeys = true
)
public class AbilitiesComponent implements ScriptComponent {

    /**
     * Represents a single attached ability (with optional ordered {@code |} fallbacks)
     * and per-instance parameter overrides.
     */
    public record AbilityEntry(
            ResourceLocation abilityId,
            List<ResourceLocation> candidateIds,
            Map<String, Object> parameters
    ) {
        public AbilityEntry(ResourceLocation abilityId, Map<String, Object> parameters) {
            this(abilityId, abilityId != null ? List.of(abilityId) : List.of(), parameters);
        }

        public AbilityEntry {
            candidateIds = candidateIds != null && !candidateIds.isEmpty()
                    ? List.copyOf(candidateIds)
                    : (abilityId != null ? List.of(abilityId) : List.of());
            if (abilityId == null && !candidateIds.isEmpty()) {
                abilityId = candidateIds.get(0);
            }
            parameters = parameters != null && !parameters.isEmpty()
                    ? Collections.unmodifiableMap(new LinkedHashMap<>(parameters))
                    : Collections.emptyMap();
        }

        /**
         * Resolves the first registered {@link Ability} across primary and fallback candidate IDs.
         *
         * @return Loaded {@link Ability}, or {@code null} if none of the candidates exist.
         */
        @Nullable
        public Ability resolveActiveAbility() {
            for (ResourceLocation candidate : this.candidateIds) {
                Ability ability = AbilityLoader.INSTANCE.getAbility(candidate);
                if (ability != null) {
                    return ability;
                }
            }
            return null;
        }

        /**
         * Formats this entry's primary/fallback chain as an HnScript-compatible ID string.
         */
        public String formatCandidateIds() {
            if (this.candidateIds.size() <= 1) {
                return this.abilityId != null ? this.abilityId.toString() : "";
            }
            return this.candidateIds.stream()
                    .map(ResourceLocation::toString)
                    .collect(Collectors.joining(" | "));
        }
    }

    private List<AbilityEntry> entries;
    private List<ResourceLocation> abilityIds;

    public AbilitiesComponent() {
        this.entries = Collections.emptyList();
        this.abilityIds = Collections.emptyList();
    }

    public AbilitiesComponent(Collection<ResourceLocation> abilityIds) {
        this(buildPlainEntries(abilityIds), true);
    }

    private AbilitiesComponent(List<AbilityEntry> rawEntries, boolean deduplicate) {
        initEntries(rawEntries, deduplicate);
    }

    private void initEntries(@Nullable List<AbilityEntry> rawEntries, boolean deduplicate) {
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
        Map<String, Object> mergedParams = new LinkedHashMap<>(base.parameters());
        mergedParams.putAll(override.parameters());
        List<ResourceLocation> mergedCandidates = override.candidateIds().size() >= base.candidateIds().size()
                ? override.candidateIds()
                : base.candidateIds();
        return new AbilityEntry(override.abilityId(), mergedCandidates, mergedParams);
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
    public static JsonElement entryToJsonElement(AbilityEntry entry) {
        String serializedId = entry.formatCandidateIds();
        if (entry.parameters().isEmpty()) {
            return new JsonPrimitive(serializedId);
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("id", serializedId);
        for (Map.Entry<String, Object> param : entry.parameters().entrySet()) {
            obj.add(param.getKey(), HnsParserHelper.javaObjectToJsonElement(param.getValue()));
        }
        return obj;
    }

    public JsonArray toJsonArray() {
        JsonArray array = new JsonArray();
        for (AbilityEntry entry : this.entries) {
            array.add(entryToJsonElement(entry));
        }
        return array;
    }

    @Nullable
    public static AbilityEntry parseSingleEntry(@Nullable JsonElement item) {
        if (item == null || item.isJsonNull()) {
            return null;
        }
        if (item.isJsonPrimitive()) {
            List<ResourceLocation> candidates = parseCandidateIds(item.getAsString());
            if (!candidates.isEmpty()) {
                return new AbilityEntry(candidates.get(0), candidates, Collections.emptyMap());
            }
            return null;
        }
        if (item.isJsonObject()) {
            JsonObject obj = item.getAsJsonObject();
            if (!obj.has("id") || !obj.get("id").isJsonPrimitive()) {
                return null;
            }
            List<ResourceLocation> candidates = parseCandidateIds(obj.get("id").getAsString());
            if (candidates.isEmpty()) {
                return null;
            }
            Map<String, Object> params = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if ("id".equals(entry.getKey())) {
                    continue;
                }
                Object val = HnsParserHelper.jsonElementToJavaObject(entry.getValue());
                val = CombatSoundHelper.resolveCombatSoundParameterValue(entry.getKey(), val);
                params.put(entry.getKey(), val);
            }
            return new AbilityEntry(candidates.get(0), candidates, params);
        }
        return null;
    }

    /**
     * Populates attached abilities from a JSON array of string IDs and/or
     * parameterized entry objects ({@code "id" { param = value }}), or a single entry.
     */
    @HnsPostLoad
    public void parseFromElement(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            initEntries(Collections.emptyList(), true);
            return;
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
        initEntries(parsedEntries, true);
    }

    @Override
    public boolean isEmptyComponent() {
        return this.entries.isEmpty();
    }

    private static void addIfValidEntry(JsonElement item, List<AbilityEntry> accumulator) {
        AbilityEntry parsed = parseSingleEntry(item);
        if (parsed != null) {
            accumulator.add(parsed);
        }
    }

    private static List<ResourceLocation> parseCandidateIds(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        Set<ResourceLocation> resolved = new LinkedHashSet<>();
        for (String segment : raw.split("\\|")) {
            ResourceLocation candidate = parseAbilityId(segment);
            if (candidate != null) {
                resolved.add(candidate);
            }
        }
        return resolved.isEmpty() ? List.of() : List.copyOf(resolved);
    }

    @Nullable
    private static ResourceLocation parseAbilityId(@Nullable String raw) {
        return ScriptIdHelper.resolveScriptId(raw);
    }

    /**
     * Returns all attached ability entries for an arbitrary {@link net.dndats.hnscript.scripting.script_classes.ScriptableObject}.
     */
    public static List<AbilityEntry> getAttachedEntries(
            @Nullable net.dndats.hnscript.scripting.script_classes.ScriptableObject owner
    ) {
        if (owner == null) {
            return Collections.emptyList();
        }
        AbilitiesComponent comp = owner.getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getEntries() : Collections.emptyList();
    }
}
