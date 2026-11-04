package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailColor;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reload listener responsible for loading and registering weapon envelopment definitions from datapacks.
 */
public class EnvelopmentDefinitionLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final EnvelopmentDefinitionLoader INSTANCE = new EnvelopmentDefinitionLoader();

    public final Map<ResourceLocation, EnvelopmentDefinition> envelopments = new HashMap<>();

    public EnvelopmentDefinitionLoader() {
        super(GSON, "envelopments");
    }

    /**
     * Resolves an envelopment definition by its string identifier.
     *
     * @param idString The identifier string (with or without namespace).
     * @return The resolved definition, or a built-in fallback if available.
     */
    public static EnvelopmentDefinition getEnvelopment(String idString) {
        if (idString == null || idString.isEmpty()) {
            return null;
        }

        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.parse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);

        EnvelopmentDefinition def = INSTANCE.envelopments.get(id);
        if (def != null) {
            return def;
        }

        // Built-in fallback for sharpness envelopment if not yet loaded from disk
        if (id.getPath().contains("sharpness")) {
            return createDefaultSharpnessFallback(id);
        }

        return null;
    }

    public EnvelopmentDefinition getEnvelopment(ResourceLocation id) {
        if (id == null) return null;
        return envelopments.get(id);
    }

    public boolean hasEnvelopment(ResourceLocation id) {
        return envelopments.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {

        envelopments.clear();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    EnvelopmentDefinition def = EnvelopmentDefinition.fromJson(id, json.getAsJsonObject());
                    envelopments.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ENVELOPMENT_PARSE", id.toString(),
                        "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        });

        HackersAndSlashers.LOGGER.info("Loaded {} weapon envelopment definitions", envelopments.size());
    }

    private static EnvelopmentDefinition createDefaultSharpnessFallback(ResourceLocation id) {
        TrailLayer.TrailAnimationConfig anim = new TrailLayer.TrailAnimationConfig(3, 3, 7, false);
        TrailColor color = new TrailColor(List.of(-1), 0.0f, null, null, null);
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/sharpness_envelopment.png");

        TrailLayer layer = new TrailLayer(
                "sharpness_overlay",
                List.of(tex),
                "additive",
                color,
                "fade",
                1.0f,
                "minecraft:sharpness",
                1.0f,
                1.0f,
                1.0f,
                Collections.emptyList(),
                anim,
                0.0f
        );

        return new EnvelopmentDefinition(id, List.of(layer));
    }
}
