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

/**
 * Reload listener responsible for loading reusable player-attached VFX definitions ({@code player_vfx})
 * from {@code .hns} scripts or {@code .json} files.
 * Scans {@code player_vfx/}, {@code scripts/player_vfx/}, {@code vfx/player/}, and {@code scripting/player_vfx/}.
 */
public class PlayerVfxLoader extends HnsScriptReloadListener {

    public static final PlayerVfxLoader INSTANCE = new PlayerVfxLoader();

    public final Map<ResourceLocation, PlayerVfxDefinition> playerVfx = new ConcurrentHashMap<>();

    public PlayerVfxLoader() {
        super("scripts/player_vfx", "player_vfx");
    }

    /**
     * Looks up a loaded {@link PlayerVfxDefinition} by resource identifier.
     *
     * @param id Resource identifier.
     * @return Definition instance, or {@code null} if not loaded.
     */
    @Nullable
    public PlayerVfxDefinition getPlayerVfx(ResourceLocation id) {
        if (id == null) return null;
        return playerVfx.get(id);
    }

    /**
     * Looks up a loaded {@link PlayerVfxDefinition} by string identifier, defaulting namespace to {@code hackersandslashers}.
     *
     * @param idString Raw identifier string.
     * @return Definition instance, or {@code null} if invalid or absent.
     */
    @Nullable
    public static PlayerVfxDefinition resolve(String idString) {
        ResourceLocation id = ScriptIdHelper.resolveScriptId(idString);
        return id != null ? INSTANCE.playerVfx.get(id) : null;
    }

    /**
     * Checks whether a {@code player_vfx} definition is registered under {@code id}.
     *
     * @param id Resource identifier.
     * @return {@code true} if present.
     */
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

