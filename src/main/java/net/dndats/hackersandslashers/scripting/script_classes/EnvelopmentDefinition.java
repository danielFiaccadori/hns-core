package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a weapon envelopment (overlay / coating) definition loaded from datapacks.
 * Extends {@link WeaponVisualEffect} to share visual layer structures with weapon trails.
 */
public class EnvelopmentDefinition extends WeaponVisualEffect {

    public EnvelopmentDefinition(ResourceLocation id, List<TrailLayer> layers) {
        super(id, layers);
    }

    /**
     * Parses an {@link EnvelopmentDefinition} from JSON or HnScript AST.
     *
     * @param id The resource location identifier.
     * @param obj The JSON object representation.
     * @return The parsed definition instance.
     */
    public static EnvelopmentDefinition fromJson(ResourceLocation id, JsonObject obj) {
        List<TrailLayer> layers = new ArrayList<>();
        if (obj.has("layers")) {
            JsonArray arr = obj.getAsJsonArray("layers");
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    layers.add(TrailLayer.fromJson(el.getAsJsonObject()));
                }
            }
        }
        return new EnvelopmentDefinition(id, layers);
    }

    /**
     * Serializes this envelopment definition to JSON.
     *
     * @return The serialized {@link JsonObject}.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        JsonArray arr = new JsonArray();
        for (TrailLayer layer : layers) {
            arr.add(layer.toJson());
        }
        obj.add("layers", arr);
        return obj;
    }
}
