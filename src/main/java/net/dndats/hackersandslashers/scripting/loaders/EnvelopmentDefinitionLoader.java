package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailColor;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading weapon envelopment definitions from .hns scripts or legacy .json files.
 * Scans 'envelopments/', 'scripting/envelopments/', and 'scripts/'.
 */
public class EnvelopmentDefinitionLoader extends HnsScriptReloadListener {

    public static final EnvelopmentDefinitionLoader INSTANCE = new EnvelopmentDefinitionLoader();

    public final Map<ResourceLocation, EnvelopmentDefinition> envelopments = new ConcurrentHashMap<>();

    public EnvelopmentDefinitionLoader() {
        super("envelopments", "envelopment", "scripts/envelopments", "scripting/envelopments");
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

        Map<ResourceLocation, EnvelopmentDefinition> loaded = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    EnvelopmentDefinition def = EnvelopmentDefinition.fromJson(id, json.getAsJsonObject());
                    def.setId(id);
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ENVELOPMENT_PARSE", id.toString(),
                        "JSON/HNS parsing error: " + e.getMessage(), "Check envelopment syntax and field types.");
            }
        });

        replaceMapContents(envelopments, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} weapon envelopment definitions", envelopments.size());
    }

    private static EnvelopmentDefinition createDefaultSharpnessFallback(ResourceLocation id) {
        TrailLayer.TrailAnimationConfig anim = new TrailLayer.TrailAnimationConfig(3, 3, 7, false);
        TrailColor color = new TrailColor(List.of(-1), 0.0f, null, null, null);
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/sharpness_envelopment.png");

        VfxRenderParameters renderParams = new VfxRenderParameters(
                "hackersandslashers:additive_fade_out", null, VfxTransparencyModifier.NONE, 0.8f, false,
                0.0f, -1.0f, 1.0f, 1.0f, color
        );
        TrailLayer layer = new TrailLayer(
                "sharpness_fallback",
                List.of(tex),
                renderParams,
                1.0f,
                null,
                1.0f,
                1.0f,
                null,
                anim,
                0.0f
        );

        return new EnvelopmentDefinition(id, List.of(layer));
    }
}
