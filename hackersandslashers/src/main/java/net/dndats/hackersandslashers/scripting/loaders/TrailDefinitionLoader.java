package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.script_classes.TrailColor;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading unified weapon VFX definitions ({@code weapon_vfx}:
 * swing trails and blade coating envelopments) from {@code .hns} scripts or legacy {@code .json} files.
 * Scans {@code weapon_vfx/}, {@code scripts/weapon_vfx/}, {@code hackersandslashers/weapon_vfx/}, and {@code scripting/weapon_vfx/}.
 */
public class TrailDefinitionLoader extends HnsScriptReloadListener {

    public static final TrailDefinitionLoader INSTANCE = new TrailDefinitionLoader();

    public final Map<ResourceLocation, TrailDefinition> trails = new ConcurrentHashMap<>();

    public TrailDefinitionLoader() {
        super("scripts/weapon_vfx", "weapon_vfx");
    }

    /**
     * Looks up a loaded {@link TrailDefinition} by its registry identifier.
     *
     * @param id Resource identifier.
     * @return Loaded definition, or {@code null} if absent.
     */
    @Nullable
    public TrailDefinition getTrail(ResourceLocation id) {
        if (id == null) return null;
        return trails.get(id);
    }

    /**
     * Resolves a {@link TrailDefinition} by identifier string (defaulting namespace to {@code hackersandslashers}),
     * providing a built-in sharpness envelopment fallback for {@code charge_glint} / {@code sharpness*} IDs
     * when running outside full resource reloads.
     *
     * @param idString Raw ID string (e.g., {@code "hackersandslashers:charge_glint"}).
     * @return Resolved definition, built-in fallback, or {@code null}.
     */
    @Nullable
    public static TrailDefinition getWeaponVfxOrFallback(String idString) {
        ResourceLocation id = ScriptIdHelper.resolveScriptId(idString);
        if (id == null) {
            return null;
        }
        TrailDefinition def = INSTANCE.trails.get(id);
        if (def == null && (id.toString().equals("hackersandslashers:charge_glint") || id.getPath().contains("sharpness"))) {
            return createDefaultSharpnessFallback(id);
        }
        return def;
    }

    /**
     * Checks whether a {@code weapon_vfx} definition is registered under {@code id}.
     *
     * @param id Resource identifier.
     * @return {@code true} if registered.
     */
    public boolean hasTrail(ResourceLocation id) {
        return id != null && trails.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, TrailDefinition> loaded = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    HnsObjectSchema<TrailDefinition> schema = HnsObjectSchema.of(TrailDefinition.class);
                    ParsedHnsScript parsed = getParsedScript(id);
                    TrailDefinition def = parsed != null
                            ? schema.fromParsedScript(parsed, id)
                            : schema.fromJson(json.getAsJsonObject(), id);
                    def.setId(id);
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("TRAIL_PARSE", id.toString(),
                        "Trail parsing error: " + e.getMessage(), "Check weapon_vfx definition syntax.");
            }
        });

        replaceMapContents(trails, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} weapon_vfx definitions from datapacks", trails.size());
    }

    private static TrailDefinition createDefaultSharpnessFallback(ResourceLocation id) {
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

        TrailDefinition fallback = new TrailDefinition(
                List.of(), List.of(layer), List.of(), List.of(), List.of(), null, null
        );
        fallback.setId(id);
        return fallback;
    }
}
