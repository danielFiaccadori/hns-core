package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.FightStyle;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Reload listener responsible for loading and caching custom fighting styles from datapacks.
 */
public class FightStyleLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final FightStyleLoader INSTANCE = new FightStyleLoader();

    public final Map<ResourceLocation, FightStyle> fightStyles = new HashMap<>();

    public FightStyleLoader() {
        super(GSON, "fightstyles");
    }

    public FightStyle getStyle(ResourceLocation id) {
        return fightStyles.get(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        ItemHelper.clearPresetCache();
        fightStyles.clear();

        map.forEach((id, json) -> {
            try {
                FightStyle style = FightStyle.fromJson(json.getAsJsonObject());
                fightStyles.put(id, style);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("FIGHT_STYLE_PARSE", id.toString(), "JSON parsing error: " + e.getMessage(), "Check fight style syntax.");
            }
        });
    }
}
