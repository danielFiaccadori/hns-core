package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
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

public class FightStyleLoader extends HnsScriptReloadListener {

    public static final FightStyleLoader INSTANCE = new FightStyleLoader();

    public final Map<ResourceLocation, FightStyle> fightStyles = new ConcurrentHashMap<>();

    public FightStyleLoader() {
        super("scripts/fightstyles", "fightstyle", "scripts/ultimates");
    }

    public FightStyle getStyle(ResourceLocation id) {
        return fightStyles.get(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, FightStyle> loaded = new HashMap<>();
        HnsObjectSchema<FightStyle> schema = HnsObjectSchema.of(FightStyle.class);

        HnsSoundHelper.withResourceManager(resourceManager, () -> map.forEach((id, json) -> {
            try {
                ParsedHnsScript parsed = getParsedScript(id);
                FightStyle style = parsed != null
                        ? schema.fromParsedScript(parsed, id)
                        : schema.fromJson(json.getAsJsonObject(), id);
                style.setId(id);
                loaded.put(id, style);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("FIGHT_STYLE_PARSE", id.toString(), "Script parsing error: " + e.getMessage(), "Check fight style syntax.");
            }
        }));

        replaceMapContents(fightStyles, loaded);
        PublicScriptRegistry.replaceCategory("fightstyle", fightStyles.values());
        ItemHelper.clearScriptCache();
        HackersAndSlashers.LOGGER.info("Loaded {} fight styles from datapacks", fightStyles.size());
    }
}
