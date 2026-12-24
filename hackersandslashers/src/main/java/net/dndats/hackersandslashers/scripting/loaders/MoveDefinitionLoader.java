package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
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

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MoveDefinitionLoader extends HnsScriptReloadListener {

    public static final MoveDefinitionLoader INSTANCE = new MoveDefinitionLoader();

    public final Map<ResourceLocation, MoveDefinition> moves = new ConcurrentHashMap<>();

    public MoveDefinitionLoader() {
        super("scripts/moves", "move");
    }

    @Override
    protected ResourceLocation resolveScriptId(ResourceLocation fileLocation, String baseDirectory) {
        return resolveRelativeScriptId(fileLocation, "scripts/moves", "moves");
    }

    public static MoveDefinition getMove(String idString) {
        if (idString == null || idString.isEmpty()) return null;
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.parse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        MoveDefinition found = INSTANCE.moves.get(id);
        if (found == null) {
            found = new MoveDefinition();
            found.animation = idString;
            found.hitType = HitType.inferFromMoveId(idString);
        }
        return found;
    }

    public static MoveDefinition getRegisteredMove(String idString) {
        if (idString == null || idString.isEmpty()) {
            return null;
        }
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.tryParse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        return id != null ? INSTANCE.moves.get(id) : null;
    }

    public MoveDefinition getMove(ResourceLocation id) {
        return moves.get(id);
    }

    public boolean hasMove(ResourceLocation id) {
        return moves.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {

        Map<ResourceLocation, MoveDefinition> loaded = new HashMap<>();
        HnsObjectSchema<MoveDefinition> schema = HnsObjectSchema.of(MoveDefinition.class);

        HnsSoundHelper.withResourceManager(resourceManager, () -> map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    ParsedHnsScript parsed = getParsedScript(id);
                    MoveDefinition move = parsed != null
                            ? schema.fromParsedScript(parsed, id)
                            : schema.fromJson(json.getAsJsonObject(), id);
                    move.setId(id);
                    loaded.put(id, move);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("MOVE_PARSE", id.toString(), "Script/JSON parsing error: " + e.getMessage(), "Check move syntax and field types.");
            }
        }));

        replaceMapContents(moves, loaded);
        PublicScriptRegistry.replaceCategory("move", moves.values());
        HackersAndSlashers.LOGGER.info("Loaded {} custom moves.", moves.size());
    }
}
