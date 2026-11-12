package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncAssets;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side reload listener that scans datapack 'assets/' directories for raw audio (.ogg),
 * texture (.png), and JSON/HNS Base64 asset declarations.
 * Maintains the server asset registry and coordinates client synchronization via S2C_PacketSyncAssets.
 */
public class AssetLoader extends SimplePreparableReloadListener<AssetLoader.PreparedAssets> {

    public static final AssetLoader INSTANCE = new AssetLoader();

    private final Map<ResourceLocation, byte[]> soundAssets = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> textureAssets = new ConcurrentHashMap<>();

    public static class PreparedAssets {
        final Map<ResourceLocation, byte[]> sounds = new HashMap<>();
        final Map<ResourceLocation, byte[]> textures = new HashMap<>();
    }

    public AssetLoader() {
    }

    public byte[] getSound(ResourceLocation id) {
        if (id == null) return null;
        return this.soundAssets.get(id);
    }

    public byte[] getTexture(ResourceLocation id) {
        if (id == null) return null;
        return this.textureAssets.get(id);
    }

    public Map<ResourceLocation, byte[]> getSoundAssets() {
        return Collections.unmodifiableMap(this.soundAssets);
    }

    public Map<ResourceLocation, byte[]> getTextureAssets() {
        return Collections.unmodifiableMap(this.textureAssets);
    }

    public void registerSound(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            this.soundAssets.put(id, bytes);
        }
    }

    public void registerTexture(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            this.textureAssets.put(id, bytes);
        }
    }

    @Override
    protected @NotNull PreparedAssets prepare(@NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
        PreparedAssets prepared = new PreparedAssets();

        // 1. Scan raw audio (.ogg) and textures (.png) under 'assets/'
        Map<ResourceLocation, Resource> rawResources = resourceManager.listResources("assets", path -> {
            String p = path.getPath();
            return p.endsWith(".ogg") || p.endsWith(".png") || p.endsWith(".json") || HnsParserHelper.isHnsFile(p);
        });

        for (Map.Entry<ResourceLocation, Resource> entry : rawResources.entrySet()) {
            ResourceLocation fileLoc = entry.getKey();
            String path = fileLoc.getPath();

            try (InputStream stream = entry.getValue().open()) {
                if (path.endsWith(".ogg")) {
                    byte[] bytes = stream.readAllBytes();
                    registerRawSoundEntry(fileLoc, bytes, prepared);
                } else if (path.endsWith(".png")) {
                    byte[] bytes = stream.readAllBytes();
                    registerRawTextureEntry(fileLoc, bytes, prepared);
                } else if (path.endsWith(".json") || HnsParserHelper.isHnsFile(path)) {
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

        this.soundAssets.putAll(prepared.sounds);
        this.textureAssets.putAll(prepared.textures);

        HackersAndSlashers.LOGGER.info("Loaded {} sound assets and {} texture assets from datapacks",
                this.soundAssets.size(), this.textureAssets.size());

        syncToAll();
    }

    /**
     * Synchronizes current assets to all connected players on the dedicated or integrated server.
     */
    public void syncToAll() {
        if (ServerLifecycleHooks.getCurrentServer() != null) {
            S2C_PacketSyncAssets packet = new S2C_PacketSyncAssets(this.soundAssets, this.textureAssets);
            PacketDistributor.sendToAllPlayers(packet);
        }
    }

    /**
     * Synchronizes current assets to a specific connecting player.
     *
     * @param player Target ServerPlayer.
     */
    public void syncToPlayer(ServerPlayer player) {
        if (player != null) {
            S2C_PacketSyncAssets packet = new S2C_PacketSyncAssets(this.soundAssets, this.textureAssets);
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private void registerRawSoundEntry(ResourceLocation fileLoc, byte[] bytes, PreparedAssets prepared) {
        String path = fileLoc.getPath();
        String soundName = path;
        if (soundName.startsWith("assets/sounds/")) {
            soundName = soundName.substring("assets/sounds/".length());
        } else if (soundName.startsWith("assets/")) {
            soundName = soundName.substring("assets/".length());
        }
        if (soundName.endsWith(".ogg")) {
            soundName = soundName.substring(0, soundName.length() - ".ogg".length());
        }

        ResourceLocation canonicalId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), soundName);
        prepared.sounds.put(canonicalId, bytes);

        // Also register with sounds/ prefix for direct resource lookups
        ResourceLocation fullPathId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), "sounds/" + soundName);
        prepared.sounds.put(fullPathId, bytes);
    }

    private void registerRawTextureEntry(ResourceLocation fileLoc, byte[] bytes, PreparedAssets prepared) {
        String path = fileLoc.getPath();
        String texName = path;
        if (texName.startsWith("assets/textures/")) {
            texName = texName.substring("assets/textures/".length());
        } else if (texName.startsWith("assets/")) {
            texName = texName.substring("assets/".length());
        }
        if (texName.endsWith(".png")) {
            texName = texName.substring(0, texName.length() - ".png".length());
        }

        ResourceLocation canonicalId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), texName);
        prepared.textures.put(canonicalId, bytes);

        ResourceLocation fullPathId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), "textures/" + texName);
        prepared.textures.put(fullPathId, bytes);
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

            ResourceLocation assetId = null;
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
            // Non-asset JSONs under assets directory are safely ignored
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

