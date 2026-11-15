package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and registering custom move definitions from datapacks.
 */
public class MoveDefinitionLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final MoveDefinitionLoader INSTANCE = new MoveDefinitionLoader();

    public final Map<ResourceLocation, MoveDefinition> moves = new ConcurrentHashMap<>();

    public MoveDefinitionLoader() {
        super(GSON, "moves");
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

        map.forEach((id, json) -> {
            try {
                MoveDefinition move = MoveDefinition.fromJson(json.getAsJsonObject());
                loaded.put(id, move);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("MOVE_PARSE", id.toString(), "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        });

        HnsScriptReloadListener.replaceMapContents(moves, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} custom moves.", moves.size());
    }
}