package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Component attaching a collection of {@link ResourceLocation} ability IDs (passive or basic)
 * to any {@link ScriptableObject} such as runes, weapons, or fighting styles.
 */
public class AbilitiesComponent implements ScriptComponent {

    private final List<ResourceLocation> abilityIds;

    public AbilitiesComponent(Collection<ResourceLocation> abilityIds) {
        Set<ResourceLocation> deduplicated = new LinkedHashSet<>();
        if (abilityIds != null) {
            for (ResourceLocation id : abilityIds) {
                if (id != null) {
                    deduplicated.add(id);
                }
            }
        }
        this.abilityIds = Collections.unmodifiableList(new ArrayList<>(deduplicated));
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
     * Serializes the attached ability identifiers into a {@link JsonArray} for network sync.
     *
     * @return JSON array containing string representations of each ability ID.
     */
    public JsonArray toJsonArray() {
        JsonArray array = new JsonArray();
        for (ResourceLocation id : this.abilityIds) {
            array.add(id.toString());
        }
        return array;
    }

    /**
     * Parses an {@link AbilitiesComponent} from a JSON array of ability IDs or a single string ID.
     *
     * @param element The JSON element representing attached abilities.
     * @return Populated {@link AbilitiesComponent}, or null if no valid IDs were present.
     */
    public static AbilitiesComponent fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }

        List<ResourceLocation> parsedIds = new ArrayList<>();
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            for (JsonElement item : arr) {
                addIfValidId(item, parsedIds);
            }
        } else if (element.isJsonPrimitive()) {
            addIfValidId(element, parsedIds);
        }

        return parsedIds.isEmpty() ? null : new AbilitiesComponent(parsedIds);
    }

    private static void addIfValidId(JsonElement item, List<ResourceLocation> accumulator) {
        if (item == null || !item.isJsonPrimitive()) {
            return;
        }
        String raw = item.getAsString();
        if (raw == null || raw.isBlank()) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(raw.trim());
        if (id != null) {
            accumulator.add(id);
        }
    }
}
