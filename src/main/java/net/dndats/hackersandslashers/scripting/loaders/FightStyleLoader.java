package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class FightStyleLoader extends HnsScriptReloadListener {

    public static final FightStyleLoader INSTANCE = new FightStyleLoader();

    public final Map<ResourceLocation, FightStyle> fightStyles = new HashMap<>();

    public FightStyleLoader() {
        super("fightstyles", "fightstyle");
    }

    public FightStyle getStyle(ResourceLocation id) {
        return fightStyles.get(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        ItemHelper.clearScriptCache();
        fightStyles.clear();

        map.forEach((id, json) -> {
            try {
                FightStyle style = FightStyle.fromJson(json.getAsJsonObject());
                style.setId(id);
                style.populateFromParsedScript(getParsedScript(id));
                fightStyles.put(id, style);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("FIGHT_STYLE_PARSE", id.toString(), "Script parsing error: " + e.getMessage(), "Check fight style syntax.");
            }
        });
        HackersAndSlashers.LOGGER.info("Loaded {} fight styles from datapacks", fightStyles.size());
    }
}
