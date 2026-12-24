package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.PlayerVfxDefinition;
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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerVfxLoader extends HnsScriptReloadListener {

    public static final PlayerVfxLoader INSTANCE = new PlayerVfxLoader();

    public final Map<ResourceLocation, PlayerVfxDefinition> playerVfx = new ConcurrentHashMap<>();

    public PlayerVfxLoader() {
        super("scripts/player_vfx", "player_vfx");
    }

    @Nullable
    public PlayerVfxDefinition getPlayerVfx(ResourceLocation id) {
        if (id == null) return null;
        return playerVfx.get(id);
    }

    @Nullable
    public static PlayerVfxDefinition resolve(String idString) {
        ResourceLocation id = ScriptIdHelper.resolveScriptId(idString);
        return id != null ? INSTANCE.playerVfx.get(id) : null;
    }

    public boolean hasPlayerVfx(ResourceLocation id) {
        return id != null && playerVfx.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, PlayerVfxDefinition> loaded = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    HnsObjectSchema<PlayerVfxDefinition> schema = HnsObjectSchema.of(PlayerVfxDefinition.class);
                    ParsedHnsScript parsed = getParsedScript(id);
                    PlayerVfxDefinition def = parsed != null
                            ? schema.fromParsedScript(parsed, id)
                            : schema.fromJson(json.getAsJsonObject(), id);
                    def.setId(id);
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("PLAYER_VFX_PARSE", id.toString(),
                        "Player VFX parsing error: " + e.getMessage(), "Check player_vfx syntax and field types.");
            }
        });

        replaceMapContents(playerVfx, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} player_vfx definitions from datapacks", playerVfx.size());
    }
}

