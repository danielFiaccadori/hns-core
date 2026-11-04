package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a weapon envelopment (overlay / coating) definition loaded from datapacks.
 */
public class EnvelopmentDefinition {

    private final ResourceLocation id;
    private final List<TrailLayer> layers;

    public EnvelopmentDefinition(ResourceLocation id, List<TrailLayer> layers) {
        this.id = id;
        this.layers = layers != null ? layers : Collections.emptyList();
    }

    public ResourceLocation getId() {
        return id;
    }

    public List<TrailLayer> getLayers() {
        return layers;
    }

    /**
     * Parses an {@link EnvelopmentDefinition} from JSON.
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
}
