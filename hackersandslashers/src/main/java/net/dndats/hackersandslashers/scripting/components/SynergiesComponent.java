package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.SynergyData;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@HnsComponent(
        value = "synergies",
        targets = {CombatItem.class},
        scope = PropertyScope.ROOT_ONLY,
        allowDynamicKeys = true
)
public class SynergiesComponent implements ScriptComponent {

    private final Map<String, SynergyData> synergies = new LinkedHashMap<>();

    public SynergiesComponent() {
    }

    public SynergiesComponent(Map<String, SynergyData> synergies) {
        if (synergies != null) {
            this.synergies.putAll(synergies);
        }
    }

    @HnsPostLoad
    private void parseFromElement(@Nullable JsonElement element, @Nullable ScriptableObject owner) {
        this.synergies.clear();
        if (element == null || !element.isJsonObject()) {
            return;
        }
        String defaultNs = (owner != null && owner.getId() != null && !owner.getId().getNamespace().isBlank())
                ? owner.getId().getNamespace()
                : HnScriptMod.defaultNamespace();
        HnsComponentSchema<SynergyData> schema = HnsComponentSchema.of(SynergyData.class);
        JsonObject root = element.getAsJsonObject();

        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String rawKey = entry.getKey();
            if (rawKey == null || rawKey.isBlank() || entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject normalized = flattenOptionalSetup(entry.getValue().getAsJsonObject());
            SynergyData data = schema.instantiateAndPopulate(normalized, owner, defaultNs);
            if (data != null) {
                this.synergies.put(rawKey.trim().toLowerCase(Locale.ROOT), data);
            }
        }
    }

    private static JsonObject flattenOptionalSetup(JsonObject source) {
        if (!source.has("setup") || !source.get("setup").isJsonObject()) {
            return source;
        }
        JsonObject flattened = new JsonObject();
        JsonObject setup = source.getAsJsonObject("setup");
        for (Map.Entry<String, JsonElement> entry : setup.entrySet()) {
            String key = entry.getKey();
            if (!"id".equals(key) && !"applyTo".equals(key)) {
                flattened.add(key, entry.getValue());
            }
        }
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            if (!"setup".equals(entry.getKey())) {
                flattened.add(entry.getKey(), entry.getValue());
            }
        }
        return flattened;
    }

    @Override
    public String getComponentId() {
        return "synergies";
    }

    public Map<String, SynergyData> getSynergies() {
        return Collections.unmodifiableMap(this.synergies);
    }

    @Override
    public boolean isEmptyComponent() {
        return this.synergies.isEmpty();
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.synergies.putAll(this.synergies);
        }
    }
}
