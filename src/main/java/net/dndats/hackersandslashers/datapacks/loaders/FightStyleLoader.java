package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.FightStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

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
        net.dndats.hackersandslashers.utils.helper.ItemHelper.clearPresetCache();
        fightStyles.clear();

        map.forEach((id, json) -> {
            try {
                FightStyle style = FightStyle.fromJson(json.getAsJsonObject());
                fightStyles.put(id, style);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to load fight style {}: {}", id, e.getMessage());
            }
        });
    }
}
