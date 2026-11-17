package net.dndats.hackersandslashers.scripting.sync;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.EnvelopmentDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.loaders.UltimateLoader;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Helper responsible for collecting raw datapack script sources on the server,
 * compressing them with GZIP for multiplayer transport, and recompiling script objects
 * (including event ASTs) on remote clients.
 */
public final class ScriptSyncHelper {

    public static final String CATEGORY_LIBRARIES = "libraries";
    public static final String CATEGORY_COMBAT_ITEMS = "combat_items";
    public static final String CATEGORY_FIGHT_STYLES = "fightstyles";
    public static final String CATEGORY_ULTIMATES = "ultimates";
    public static final String CATEGORY_ABILITIES = "abilities";
    public static final String CATEGORY_ENVELOPMENTS = "envelopments";
    public static final String CATEGORY_RUNES = "runes";
    public static final String CATEGORY_VFX_CHANNELS = "vfx_channels";

    private static final Gson GSON = new Gson();

    private ScriptSyncHelper() {
    }

    /**
     * Serializable container holding raw script sources for a single loader category.
     */
    public static class CategorySyncData {
        public Map<String, String> hnsSources = new HashMap<>();
        public Map<String, String> jsonSources = new HashMap<>();

        public CategorySyncData() {
        }

        public CategorySyncData(Map<String, String> hnsSources, Map<String, String> jsonSources) {
            if (hnsSources != null) {
                this.hnsSources.putAll(hnsSources);
            }
            if (jsonSources != null) {
                this.jsonSources.putAll(jsonSources);
            }
        }
    }

    /**
     * Serializable root payload grouping all script loader categories synced to clients.
     */
    public static class SyncBundle {
        public Map<String, CategorySyncData> categories = new HashMap<>();

        public SyncBundle() {
        }
    }

    /**
     * Captures raw {@code .hns} and legacy {@code .json} sources from all server script loaders.
     *
     * @return Populated {@link SyncBundle}.
     */
    public static SyncBundle captureServerBundle() {
        SyncBundle bundle = new SyncBundle();
        bundle.categories.put(CATEGORY_LIBRARIES, captureLoader(ScriptLibraryLoader.INSTANCE));
        bundle.categories.put(CATEGORY_VFX_CHANNELS, captureLoader(AnimatableChannelLoader.INSTANCE));
        bundle.categories.put(CATEGORY_COMBAT_ITEMS, captureLoader(CombatItemLoader.INSTANCE));
        bundle.categories.put(CATEGORY_FIGHT_STYLES, captureLoader(FightStyleLoader.INSTANCE));
        bundle.categories.put(CATEGORY_ULTIMATES, captureLoader(UltimateLoader.INSTANCE));
        bundle.categories.put(CATEGORY_ABILITIES, captureLoader(AbilityLoader.INSTANCE));
        bundle.categories.put(CATEGORY_ENVELOPMENTS, captureLoader(EnvelopmentDefinitionLoader.INSTANCE));
        bundle.categories.put(CATEGORY_RUNES, captureLoader(RuneDefinitionLoader.INSTANCE));
        return bundle;
    }

    private static CategorySyncData captureLoader(HnsScriptReloadListener loader) {
        Map<String, String> hnsMap = new HashMap<>();
        loader.getRawHnsSourcesSnapshot().forEach((id, src) -> hnsMap.put(id.toString(), src));

        Map<String, String> jsonMap = new HashMap<>();
        loader.getRawJsonSourcesSnapshot().forEach((id, src) -> jsonMap.put(id.toString(), src));

        return new CategorySyncData(hnsMap, jsonMap);
    }

    /**
     * Compresses a {@link SyncBundle} into a GZIP byte array for compact network transmission.
     *
     * @param bundle The bundle to serialize.
     * @return Compressed payload bytes.
     */
    public static byte[] compressBundle(SyncBundle bundle) {
        String json = GSON.toJson(bundle != null ? bundle : new SyncBundle());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(baos)) {
            gzip.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to GZIP compress synced script bundle", e);
        }
        return baos.toByteArray();
    }

    /**
     * Decompresses a GZIP byte array back into a {@link SyncBundle}.
     *
     * @param compressedBytes GZIP bytes produced by {@link #compressBundle(SyncBundle)}.
     * @return Deserialized {@link SyncBundle}.
     */
    public static SyncBundle decompressBundle(byte[] compressedBytes) {
        if (compressedBytes == null || compressedBytes.length == 0) {
            return new SyncBundle();
        }
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressedBytes))) {
            String json = new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
            SyncBundle bundle = GSON.fromJson(json, SyncBundle.class);
            return bundle != null ? bundle : new SyncBundle();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to GZIP decompress synced script bundle", e);
        }
    }

    /**
     * Recompiles and applies all synced categories onto client-side loader registries,
     * preserving event ASTs and server-only datapack definitions on remote clients.
     *
     * @param bundle Synced script bundle received from the server.
     */
    public static void applySyncedBundle(SyncBundle bundle) {
        if (bundle == null || bundle.categories == null) {
            return;
        }

        applyLibraries(bundle.categories.get(CATEGORY_LIBRARIES));
        applyVfxChannels(bundle.categories.get(CATEGORY_VFX_CHANNELS));
        applyCombatItems(bundle.categories.get(CATEGORY_COMBAT_ITEMS));
        applyFightStyles(bundle.categories.get(CATEGORY_FIGHT_STYLES));
        applyUltimates(bundle.categories.get(CATEGORY_ULTIMATES));
        applyAbilities(bundle.categories.get(CATEGORY_ABILITIES));
        applyEnvelopments(bundle.categories.get(CATEGORY_ENVELOPMENTS));
        applyRunes(bundle.categories.get(CATEGORY_RUNES));

        ItemHelper.clearScriptCache();
        CombatEventParser.clearCache();
    }

    private static void applyCombatItems(CategorySyncData data) {
        if (data == null) {
            return;
        }
        forEachEntry(data, (id, parsed) -> {
            CombatItem item = CombatItem.fromJson(parsed.rootObject());
            item.populateFromParsedScript(parsed);
            CombatItemLoader.INSTANCE.items.put(id, item);
        }, (id, json) -> {
            CombatItem item = CombatItem.fromJson(json);
            CombatItemLoader.INSTANCE.items.put(id, item);
        });
    }

    private static void applyFightStyles(CategorySyncData data) {
        if (data == null) {
            return;
        }
        FightStyleLoader.INSTANCE.fightStyles.clear();
        forEachEntry(data, (id, parsed) -> {
            FightStyle style = FightStyle.fromJson(parsed.rootObject());
            style.setId(id);
            style.populateFromParsedScript(parsed);
            FightStyleLoader.INSTANCE.fightStyles.put(id, style);
        }, (id, json) -> {
            FightStyle style = FightStyle.fromJson(json);
            style.setId(id);
            FightStyleLoader.INSTANCE.fightStyles.put(id, style);
        });
    }

    private static void applyUltimates(CategorySyncData data) {
        if (data == null) {
            return;
        }
        UltimateLoader.INSTANCE.ultimates.clear();
        forEachEntry(data, (id, parsed) -> {
            UltimateAbility ability = UltimateAbility.fromJson(parsed.rootObject());
            ability.setId(id);
            ability.populateFromParsedScript(parsed);
            UltimateLoader.INSTANCE.ultimates.put(id, ability);
        }, (id, json) -> {
            UltimateAbility ability = UltimateAbility.fromJson(json);
            ability.setId(id);
            UltimateLoader.INSTANCE.ultimates.put(id, ability);
        });
    }

    private static void applyAbilities(CategorySyncData data) {
        if (data == null) {
            return;
        }
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.loadBuiltinFallbackAbilities();
        forEachEntry(data, (id, parsed) -> {
            Ability ability = AbilityLoader.createAbility(parsed.rootObject(), parsed, id);
            AbilityLoader.INSTANCE.registerAbility(ability);
        }, (id, json) -> {
            Ability ability = AbilityLoader.createAbility(json, null, id);
            AbilityLoader.INSTANCE.registerAbility(ability);
        });
    }

    private static void applyEnvelopments(CategorySyncData data) {
        if (data == null) {
            return;
        }
        EnvelopmentDefinitionLoader.INSTANCE.envelopments.clear();
        forEachEntry(data, (id, parsed) -> {
            EnvelopmentDefinition def = EnvelopmentDefinition.fromJson(id, parsed.rootObject());
            def.setId(id);
            EnvelopmentDefinitionLoader.INSTANCE.envelopments.put(id, def);
        }, (id, json) -> {
            EnvelopmentDefinition def = EnvelopmentDefinition.fromJson(id, json);
            def.setId(id);
            EnvelopmentDefinitionLoader.INSTANCE.envelopments.put(id, def);
        });
    }

    private static void applyRunes(CategorySyncData data) {
        if (data == null) {
            return;
        }
        forEachEntry(data, (id, parsed) -> {
            RuneDefinition existing = RuneDefinitionLoader.INSTANCE.runes.get(id);
            if (existing != null) {
                existing.populateFromParsedScript(parsed);
            } else {
                RuneDefinition def = RuneDefinition.fromJson(id, parsed.rootObject());
                def.populateFromParsedScript(parsed);
                RuneDefinitionLoader.INSTANCE.runes.put(id, def);
            }
        }, (id, json) -> {
            if (!RuneDefinitionLoader.INSTANCE.runes.containsKey(id)) {
                RuneDefinition def = RuneDefinition.fromJson(id, json);
                RuneDefinitionLoader.INSTANCE.runes.put(id, def);
            }
        });
    }

    private static void applyLibraries(CategorySyncData data) {
        Map<ResourceLocation, ScriptLibrary> loaded = new HashMap<>();
        if (data != null) {
            forEachEntry(data, (id, parsed) -> {
                ScriptLibrary library = ScriptLibrary.fromParsedScript(parsed, id);
                loaded.put(library.getId(), library);
            }, (id, json) -> {
                ScriptLibrary library = ScriptLibrary.fromJson(json, id);
                loaded.put(library.getId(), library);
            });
        }
        ScriptLibraryLoader.INSTANCE.replaceAll(loaded);
    }

    private static void applyVfxChannels(CategorySyncData data) {
        Map<ResourceLocation, AnimatableChannelProfile> loaded = new HashMap<>();
        AnimatableChannelLoader.preloadBuiltins(loaded);
        if (data != null) {
            forEachEntry(data, (id, parsed) -> {
                JsonObject obj = parsed.rootObject();
                ResourceLocation profileId = AnimatableChannelLoader.resolveProfileId(id, obj);
                AnimatableChannelProfile profile = AnimatableChannelProfile.fromJson(obj);
                AnimatableChannelProfile withId = profile.getId() != null
                        ? profile
                        : new AnimatableChannelProfile(profileId.toString(), profile.getTracks());
                loaded.put(profileId, withId);
            }, (id, json) -> {
                ResourceLocation profileId = AnimatableChannelLoader.resolveProfileId(id, json);
                AnimatableChannelProfile profile = AnimatableChannelProfile.fromJson(json);
                AnimatableChannelProfile withId = profile.getId() != null
                        ? profile
                        : new AnimatableChannelProfile(profileId.toString(), profile.getTracks());
                loaded.put(profileId, withId);
            });
        }
        HnsScriptReloadListener.replaceMapContents(AnimatableChannelLoader.INSTANCE.profiles, loaded);
    }

    private static void forEachEntry(CategorySyncData data,
                                     BiConsumer<ResourceLocation, ParsedHnsScript> hnsConsumer,
                                     BiConsumer<ResourceLocation, JsonObject> jsonConsumer) {
        if (data.jsonSources != null) {
            for (Map.Entry<String, String> entry : data.jsonSources.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id == null) continue;
                try {
                    JsonObject json = HnsExtensionInterpreter.interpret(entry.getValue(), entry.getKey());
                    if (json != null) {
                        jsonConsumer.accept(id, json);
                    }
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.error("Failed to recompile synced JSON script {}: {}", entry.getKey(), e.getMessage());
                }
            }
        }

        if (data.hnsSources != null) {
            for (Map.Entry<String, String> entry : data.hnsSources.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id == null) continue;
                try {
                    ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(entry.getValue(), entry.getKey());
                    if (parsed != null) {
                        hnsConsumer.accept(id, parsed);
                    }
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.error("Failed to recompile synced .hns script {}: {}", entry.getKey(), e.getMessage());
                }
            }
        }
    }
}

