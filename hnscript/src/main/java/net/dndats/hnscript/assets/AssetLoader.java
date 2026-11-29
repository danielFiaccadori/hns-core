package net.dndats.hnscript.assets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.network.S2C_PacketSyncAssets;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side reload listener that scans datapack directories for raw audio (.ogg), textures (.png),
 * and Bedrock geometry/animation assets (.geo.json / .animation.json), as well as Base64 declarations under {@code assets/}.
 * Maintains the server asset registry and coordinates client synchronization via {@link S2C_PacketSyncAssets}.
 */
public class AssetLoader extends SimplePreparableReloadListener<AssetLoader.PreparedAssets> {

    public static final int MAX_SYNC_BATCH_BYTES = 512 * 1024;
    public static final AssetLoader INSTANCE = new AssetLoader();

    private final Map<ResourceLocation, byte[]> soundAssets = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> textureAssets = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> modelAssets = new ConcurrentHashMap<>();
    private volatile boolean dirtySinceSync = false;

    public static class PreparedAssets {
        final Map<ResourceLocation, byte[]> sounds = new HashMap<>();
        final Map<ResourceLocation, byte[]> textures = new HashMap<>();
        final Map<ResourceLocation, byte[]> models = new HashMap<>();
    }

    public AssetLoader() {
    }

    public byte[] getSound(ResourceLocation id) {
        return ResourceHelper.lookupAssetBytes(this.soundAssets, id, "sounds/", ".ogg");
    }

    public byte[] getTexture(ResourceLocation id) {
        return ResourceHelper.lookupAssetBytes(this.textureAssets, id, "textures/", ".png");
    }

    /**
     * Resolves synchronized Bedrock geometry or animation JSON bytes from the server asset registry.
     *
     * @param id Target resource identifier.
     * @return Raw JSON bytes or {@code null} if absent.
     */
    public byte[] getModel(ResourceLocation id) {
        return ResourceHelper.lookupAssetBytes(this.modelAssets, id, "", "");
    }

    public Map<ResourceLocation, byte[]> getSoundAssets() {
        return Collections.unmodifiableMap(this.soundAssets);
    }

    public Map<ResourceLocation, byte[]> getTextureAssets() {
        return Collections.unmodifiableMap(this.textureAssets);
    }

    public Map<ResourceLocation, byte[]> getModelAssets() {
        return Collections.unmodifiableMap(this.modelAssets);
    }

    public void registerSound(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            byte[] existing = this.soundAssets.put(id, bytes);
            if (existing == null || !Arrays.equals(existing, bytes)) {
                this.dirtySinceSync = true;
            }
        }
    }

    public void registerTexture(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            byte[] existing = this.textureAssets.put(id, bytes);
            if (existing == null || !Arrays.equals(existing, bytes)) {
                this.dirtySinceSync = true;
            }
        }
    }

    @Override
    protected @NotNull PreparedAssets prepare(@NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
        PreparedAssets prepared = new PreparedAssets();

        Map<ResourceLocation, Resource> rawResources = ResourceHelper.listResourcesAcrossAllFolders(resourceManager, path -> {
            String p = path.getPath();
            if (p.endsWith(".ogg") || p.endsWith(".png") || HnsParserHelper.isBedrockAssetFile(p)) {
                return true;
            }
            return p.startsWith("assets/") && (p.endsWith(".json") || HnsParserHelper.isHnsFile(p));
        });

        for (Map.Entry<ResourceLocation, Resource> entry : rawResources.entrySet()) {
            ResourceLocation fileLoc = entry.getKey();
            String path = fileLoc.getPath();

            try (InputStream stream = entry.getValue().open()) {
                if (path.endsWith(".ogg")) {
                    byte[] bytes = stream.readAllBytes();
                    registerRawAssetEntry(fileLoc, bytes, prepared.sounds, ".ogg", "assets/sounds/", "assets/", "sounds/");
                } else if (path.endsWith(".png")) {
                    byte[] bytes = stream.readAllBytes();
                    registerRawAssetEntry(fileLoc, bytes, prepared.textures, ".png", "assets/textures/", "assets/", "textures/");
                } else if (HnsParserHelper.isBedrockAssetFile(path)) {
                    byte[] bytes = stream.readAllBytes();
                    registerRawAssetEntry(fileLoc, bytes, prepared.models, "", "assets/");
                } else if (path.startsWith("assets/") && (path.endsWith(".json") || HnsParserHelper.isHnsFile(path))) {
                    parseAssetDefinition(fileLoc, stream, prepared);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ASSET_READ_ERROR", fileLoc.toString(),
                        "Failed to read asset file: " + e.getMessage(), "Verify file permissions and encoding.");
            }
        }

        return prepared;
    }

    @Override
    protected void apply(@NotNull PreparedAssets prepared,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        this.soundAssets.clear();
        this.textureAssets.clear();
        this.modelAssets.clear();

        this.soundAssets.putAll(prepared.sounds);
        this.textureAssets.putAll(prepared.textures);
        this.modelAssets.putAll(prepared.models);

        HnScriptMod.LOGGER.info("Loaded {} sound assets, {} texture assets, and {} model/animation assets from datapacks",
                this.soundAssets.size(), this.textureAssets.size(), this.modelAssets.size());

        this.dirtySinceSync = false;
        syncToAll();
    }

    /**
     * Synchronizes current assets to all connected players (or a specific player) if any script
     * loader registered additional assets (e.g. script-relative {@code .ogg} or inline Base64 sounds)
     * after {@link #apply} already completed.
     */
    public void syncIfDirty(@Nullable ServerPlayer targetPlayer) {
        if (!this.dirtySinceSync) {
            return;
        }
        this.dirtySinceSync = false;
        if (targetPlayer != null) {
            syncToPlayer(targetPlayer);
        } else {
            syncToAll();
        }
    }

    /**
     * Synchronizes current assets to all connected players on the dedicated or integrated server.
     */
    public void syncToAll() {
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            for (S2C_PacketSyncAssets packet : createSyncPackets()) {
                PacketDistributor.sendToAllPlayers(packet);
            }
        }
    }

    /**
     * Synchronizes current assets to a specific connecting player.
     *
     * @param player Target ServerPlayer.
     */
    public void syncToPlayer(ServerPlayer player) {
        if (player != null) {
            for (S2C_PacketSyncAssets packet : createSyncPackets()) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    /**
     * Splits the current server asset maps into sequential {@link S2C_PacketSyncAssets} batches
     * within {@link #MAX_SYNC_BATCH_BYTES} to avoid network packet size limits on dedicated servers.
     *
     * @return Ordered list of asset sync batches (always containing at least 1 batch).
     */
    public List<S2C_PacketSyncAssets> createSyncPackets() {
        return createSyncPackets(this.soundAssets, this.textureAssets, this.modelAssets, MAX_SYNC_BATCH_BYTES);
    }

    /**
     * Splits arbitrary sound and texture maps into size-bounded {@link S2C_PacketSyncAssets} batches.
     */
    public static List<S2C_PacketSyncAssets> createSyncPackets(Map<ResourceLocation, byte[]> sounds,
                                                               Map<ResourceLocation, byte[]> textures,
                                                               int maxBytesPerBatch) {
        return createSyncPackets(sounds, textures, Map.of(), maxBytesPerBatch);
    }

    /**
     * Splits sound, texture, and model/animation maps into size-bounded {@link S2C_PacketSyncAssets} batches.
     */
    public static List<S2C_PacketSyncAssets> createSyncPackets(Map<ResourceLocation, byte[]> sounds,
                                                               Map<ResourceLocation, byte[]> textures,
                                                               Map<ResourceLocation, byte[]> models,
                                                               int maxBytesPerBatch) {
        int safeLimit = Math.max(1024, maxBytesPerBatch);
        List<Map<ResourceLocation, byte[]>> soundBatches = new ArrayList<>();
        List<Map<ResourceLocation, byte[]>> textureBatches = new ArrayList<>();
        List<Map<ResourceLocation, byte[]>> modelBatches = new ArrayList<>();

        Map<ResourceLocation, byte[]> currentSounds = new HashMap<>();
        Map<ResourceLocation, byte[]> currentTextures = new HashMap<>();
        Map<ResourceLocation, byte[]> currentModels = new HashMap<>();
        int[] currentBytes = new int[]{0};

        appendAssetCategoryToBatches(sounds, soundBatches, textureBatches, modelBatches,
                currentSounds, currentTextures, currentModels, currentSounds, currentBytes, safeLimit);
        appendAssetCategoryToBatches(textures, soundBatches, textureBatches, modelBatches,
                currentSounds, currentTextures, currentModels, currentTextures, currentBytes, safeLimit);
        appendAssetCategoryToBatches(models, soundBatches, textureBatches, modelBatches,
                currentSounds, currentTextures, currentModels, currentModels, currentBytes, safeLimit);

        if (!currentSounds.isEmpty() || !currentTextures.isEmpty() || !currentModels.isEmpty() || soundBatches.isEmpty()) {
            soundBatches.add(currentSounds);
            textureBatches.add(currentTextures);
            modelBatches.add(currentModels);
        }

        int totalBatches = soundBatches.size();
        List<S2C_PacketSyncAssets> packets = new ArrayList<>(totalBatches);
        for (int i = 0; i < totalBatches; i++) {
            packets.add(new S2C_PacketSyncAssets(i, totalBatches, soundBatches.get(i), textureBatches.get(i), modelBatches.get(i)));
        }
        return packets;
    }

    private static void appendAssetCategoryToBatches(
            Map<ResourceLocation, byte[]> source,
            List<Map<ResourceLocation, byte[]>> soundBatches,
            List<Map<ResourceLocation, byte[]>> textureBatches,
            List<Map<ResourceLocation, byte[]>> modelBatches,
            Map<ResourceLocation, byte[]> currentSounds,
            Map<ResourceLocation, byte[]> currentTextures,
            Map<ResourceLocation, byte[]> currentModels,
            Map<ResourceLocation, byte[]> targetCurrent,
            int[] currentBytes,
            int safeLimit
    ) {
        if (source == null) {
            return;
        }
        for (Map.Entry<ResourceLocation, byte[]> entry : source.entrySet()) {
            byte[] data = entry.getValue() != null ? entry.getValue() : new byte[0];
            boolean batchHasContent = !currentSounds.isEmpty() || !currentTextures.isEmpty() || !currentModels.isEmpty();
            if (batchHasContent && currentBytes[0] + data.length > safeLimit) {
                soundBatches.add(new HashMap<>(currentSounds));
                textureBatches.add(new HashMap<>(currentTextures));
                modelBatches.add(new HashMap<>(currentModels));
                currentSounds.clear();
                currentTextures.clear();
                currentModels.clear();
                currentBytes[0] = 0;
            }
            targetCurrent.put(entry.getKey(), data);
            currentBytes[0] += data.length;
        }
    }

    private void registerRawAssetEntry(ResourceLocation fileLoc,
                                       byte[] bytes,
                                       Map<ResourceLocation, byte[]> target,
                                       String extension,
                                       String... prefixes) {
        String canonicalName = ResourceHelper.normalizeAssetPath(fileLoc.getPath(), extension, prefixes);
        ResourceLocation canonicalId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), canonicalName);
        target.put(canonicalId, bytes);
    }

    private void parseAssetDefinition(ResourceLocation fileLoc, InputStream stream, PreparedAssets prepared) {
        try {
            JsonObject json;
            if (HnsParserHelper.isHnsFile(fileLoc.getPath())) {
                json = HnsExtensionInterpreter.interpret(stream, fileLoc.toString());
            } else {
                json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            }

            if (json == null) return;

            String type = null;
            if (json.has("type")) {
                type = json.get("type").getAsString().toLowerCase();
            } else if (json.has("assetType")) {
                type = json.get("assetType").getAsString().toLowerCase();
            }

            if (type == null) return;

            ResourceLocation assetId;
            if (json.has("id")) {
                assetId = ResourceLocation.parse(json.get("id").getAsString());
            } else {
                String simpleName = HnsParserHelper.extractSimpleFileName(fileLoc.getPath());
                assetId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), simpleName);
            }

            String base64Data = null;
            if (json.has("data")) {
                base64Data = json.get("data").getAsString();
            } else if (json.has("sound_data")) {
                base64Data = json.get("sound_data").getAsString();
            } else if (json.has("texture_data")) {
                base64Data = json.get("texture_data").getAsString();
            }

            if (base64Data != null && !base64Data.isBlank()) {
                byte[] decoded = decodeBase64Safe(base64Data);
                if ("sound".equals(type) || "audio".equals(type) || "ogg".equals(type)) {
                    prepared.sounds.put(assetId, decoded);
                } else if ("texture".equals(type) || "image".equals(type) || "png".equals(type)) {
                    prepared.textures.put(assetId, decoded);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static byte[] decodeBase64Safe(String base64) {
        if (base64 == null || base64.isBlank()) {
            return new byte[0];
        }
        String cleaned = base64.trim();
        if (cleaned.contains(",")) {
            cleaned = cleaned.substring(cleaned.indexOf(',') + 1).trim();
        }
        cleaned = cleaned.replaceAll("\\s+", "");
        return Base64.getDecoder().decode(cleaned);
    }
}
