package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.utils.helper.ArtifactHelper;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ArtifactLoader extends HnsScriptReloadListener {

    public static final ArtifactLoader INSTANCE = new ArtifactLoader();

    public final Map<ResourceLocation, ArtifactDefinition> artifacts = new ConcurrentHashMap<>();

    public ArtifactLoader() {
        super("scripts/artifacts", "artifact");
    }

    @Nullable
    public ArtifactDefinition getArtifact(@Nullable ResourceLocation id) {
        return id != null ? this.artifacts.get(id) : null;
    }

    public Map<ResourceLocation, ArtifactDefinition> getAllArtifacts() {
        return Collections.unmodifiableMap(this.artifacts);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, ArtifactDefinition> loaded = new HashMap<>();
        HnsObjectSchema<ArtifactDefinition> schema = HnsObjectSchema.of(ArtifactDefinition.class);

        HnsSoundHelper.withResourceManager(resourceManager, () -> map.forEach((id, json) -> {
            try {
                ParsedHnsScript parsed = getParsedScript(id);
                ArtifactDefinition def = parsed != null
                        ? schema.fromParsedScript(parsed, id)
                        : schema.fromJson(json.getAsJsonObject(), id);
                if (def != null) {
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ARTIFACT_PARSE", id.toString(),
                        "Artifact parsing error: " + e.getMessage(),
                        "Check artifact script syntax, 'applyTo', and singular 'ability'.");
            }
        }));

        replaceMapContents(this.artifacts, loaded);
        PublicScriptRegistry.replaceCategory("artifact", this.artifacts.values());
        ArtifactHelper.clearCache();
        HackersAndSlashers.LOGGER.info("Loaded {} artifact definitions from datapacks", this.artifacts.size());
    }
}
