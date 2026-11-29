package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and caching combat item configurations from datapacks.
 * Scans data/[modid]/combat_items/ (and legacy data/[modid]/combat_scripts/) for .hns scripts (with .json fallback).
 */
public class CombatItemLoader extends HnsScriptReloadListener {

    public static final CombatItemLoader INSTANCE = new CombatItemLoader();

    public final Map<ResourceLocation, CombatItem> items = new ConcurrentHashMap<>();
    public final Map<ResourceLocation, CombatItem> scripts = items;
    public final Map<ResourceLocation, CombatItem> overrides = items;

    public CombatItemLoader() {
        super("scripts/combat_items", "combat_item");
    }

    public CombatItem getItem(ResourceLocation id) {
        return items.get(id);
    }

    public boolean hasItem(ResourceLocation id) {
        return items.containsKey(id);
    }

    public CombatItem getScript(ResourceLocation id) {
        return getItem(id);
    }

    public boolean hasScript(ResourceLocation id) {
        return hasItem(id);
    }

    public CombatItem getOverride(ResourceLocation id) {
        return getItem(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return hasItem(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, CombatItem> newItems = new HashMap<>();

        HnsObjectSchema<CombatItem> schema = HnsObjectSchema.of(CombatItem.class);
        HnsSoundHelper.withResourceManager(resourceManager, () -> map.forEach((id, json) -> {
            try {
                ParsedHnsScript parsed = getParsedScript(id);
                CombatItem item = parsed != null
                        ? schema.fromParsedScript(parsed, id)
                        : schema.fromJson(json.getAsJsonObject(), id);
                newItems.put(id, item);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("COMBAT_ITEM_PARSE", id.toString(), "Item parsing error: " + e.getMessage(), "Check combat item script syntax and field types.");
            }
        }));

        replaceMapContents(items, newItems);
        PublicScriptRegistry.replaceCategory("combat_item", items.values());
        ItemHelper.clearScriptCache();
        HackersAndSlashers.LOGGER.info("Loaded {} combat items from datapacks", items.size());
    }
}

