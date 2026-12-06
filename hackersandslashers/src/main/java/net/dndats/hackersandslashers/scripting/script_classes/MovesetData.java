package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;

import java.util.HashMap;
import java.util.Map;

public class MovesetData {
    public Map<String, MovesetActionData> actions = new HashMap<>();

    public MovesetData mergeWith(MovesetData fallback) {
        if (fallback == null) return this;
        MovesetData merged = new MovesetData();
        if (fallback.actions != null) {
            merged.actions.putAll(fallback.actions);
        }
        if (this.actions != null) {
            merged.actions.putAll(this.actions);
        }
        return merged;
    }

    public boolean isEmpty() {
        return actions.isEmpty();
    }

    @HnsPostLoad
    private void bindActions(JsonObject obj) {
        if (obj == null) {
            return;
        }
        HnsComponentSchema<MovesetActionData> actionSchema = HnsComponentSchema.of(MovesetActionData.class);
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException(
                        "Invalid moveset entry '" + entry.getKey() + "': expected an event action block '{ ... }'."
                );
            }
            this.actions.put(entry.getKey(),
                    actionSchema.instantiateAndPopulate(entry.getValue().getAsJsonObject(), null));
        }
    }
}
