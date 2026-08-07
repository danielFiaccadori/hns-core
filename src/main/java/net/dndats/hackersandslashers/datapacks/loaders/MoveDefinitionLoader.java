package net.dndats.hackersandslashers.datapacks.loaders;

import net.dndats.hackersandslashers.datapacks.models.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class MoveDefinitionLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final MoveDefinitionLoader INSTANCE = new MoveDefinitionLoader();

    public final Map<ResourceLocation, MoveDefinition> moves = new HashMap<>();

    public MoveDefinitionLoader() {
        // data/<namespace>/moves/
        super(GSON, "moves");
    }

    public static MoveDefinition getMove(String idString) {
        if (idString == null || idString.isEmpty()) return null;
        // If no namespace is provided, default to the mod's namespace instead of "minecraft"
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.parse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        return INSTANCE.moves.get(id);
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

        moves.clear();

        map.forEach((id, json) -> {
            try {
                MoveDefinition move = MoveDefinition.fromJson(json.getAsJsonObject());
                moves.put(id, move);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to load move definition {}: {}", id, e.getMessage());
            }
        });

        HackersAndSlashers.LOGGER.info("Loaded {} custom moves.", moves.size());
    }

}