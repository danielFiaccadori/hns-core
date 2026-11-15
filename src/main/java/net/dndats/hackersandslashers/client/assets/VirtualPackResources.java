package net.dndats.hackersandslashers.client.assets;

import net.dndats.hackersandslashers.utils.helper.ResourceHelper;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * In-memory virtual resource pack providing dynamic audio and texture streams directly
 * to Minecraft's SoundManager, OpenAL sound engine, and TextureManager.
 */
public class VirtualPackResources implements PackResources {

    public static final String PACK_ID = "hns_virtual_assets";
    private final PackLocationInfo locationInfo;

    public VirtualPackResources(PackLocationInfo locationInfo) {
        this.locationInfo = locationInfo;
    }

    public static void registerVirtualPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }

        PackLocationInfo info = new PackLocationInfo(
                PACK_ID,
                Component.literal("HnS Virtual Assets"),
                PackSource.BUILT_IN,
                Optional.empty()
        );

        Pack pack = Pack.readMetaAndCreate(
                info,
                new Pack.ResourcesSupplier() {
                    @Override
                    public PackResources openPrimary(PackLocationInfo info) {
                        return new VirtualPackResources(info);
                    }

                    @Override
                    public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) {
                        return new VirtualPackResources(info);
                    }
                },
                PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, false)
        );

        if (pack != null) {
            event.addRepositorySource(packConsumer -> packConsumer.accept(pack));
        }
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String @NotNull ... segments) {
        if (segments.length == 1 && "pack.mcmeta".equals(segments[0])) {
            int packVersion = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
            String mcmeta = "{\"pack\":{\"pack_format\":" + packVersion + ",\"description\":\"HnS Virtual Dynamic Assets\"}}";
            byte[] bytes = mcmeta.getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(bytes);
        }
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(@NotNull PackType type, @NotNull ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) {
            return null;
        }

        String path = location.getPath();

        // 1. Dynamic sounds.json synthesis
        if ("sounds.json".equals(path)) {
            byte[] jsonBytes = AssetCache.INSTANCE.getSyntheticSoundsJson(location.getNamespace());
            if (jsonBytes != null) {
                return () -> new ByteArrayInputStream(jsonBytes);
            }
        }

        // 2. Dynamic sound .ogg stream
        if (path.endsWith(".ogg")) {
            byte[] soundBytes = AssetCache.INSTANCE.getSound(location);
            if (soundBytes != null) {
                return () -> new ByteArrayInputStream(soundBytes);
            }
        }

        // 3. Dynamic texture .png stream
        if (path.endsWith(".png")) {
            byte[] textureBytes = AssetCache.INSTANCE.getTexture(location);
            if (textureBytes != null) {
                return () -> new ByteArrayInputStream(textureBytes);
            }
        }

        // 4. Dynamic Bedrock model / animation JSON stream
        if (path.endsWith(".geo.json") || path.endsWith(".animation.json")) {
            byte[] modelBytes = AssetCache.INSTANCE.getModelData(location, "");
            if (modelBytes != null) {
                return () -> new ByteArrayInputStream(modelBytes);
            }
        }

        return null;
    }

    @Override
    public void listResources(@NotNull PackType type,
                              @NotNull String namespace,
                              @NotNull String path,
                              @NotNull ResourceOutput resourceOutput) {
        if (type != PackType.CLIENT_RESOURCES) {
            return;
        }

        String normalizedDir = normalizeDirectoryPath(path);

        // List sounds.json
        if (normalizedDir.isEmpty() || "sounds.json".equals(normalizedDir)) {
            byte[] soundsJson = AssetCache.INSTANCE.getSyntheticSoundsJson(namespace);
            if (soundsJson != null) {
                resourceOutput.accept(
                        ResourceLocation.fromNamespaceAndPath(namespace, "sounds.json"),
                        () -> new ByteArrayInputStream(soundsJson)
                );
            }
        }

        // List dynamic sounds only within the requested directory prefix
        if (normalizedDir.isEmpty() || "sounds".equals(normalizedDir) || normalizedDir.startsWith("sounds/")) {
            for (Map.Entry<ResourceLocation, byte[]> entry : AssetCache.INSTANCE.getAllSounds().entrySet()) {
                ResourceLocation id = entry.getKey();
                if (id.getNamespace().equalsIgnoreCase(namespace)) {
                    String cleanSubPath = ResourceHelper.normalizeAssetPath(id.getPath(), ".ogg", "sounds/") + ".ogg";
                    byte[] bytes = entry.getValue();

                    String canonicalPath = "sounds/" + cleanSubPath;
                    if (matchesDirectory(canonicalPath, normalizedDir)) {
                        ResourceLocation resolvedLoc = ResourceLocation.fromNamespaceAndPath(namespace, canonicalPath);
                        resourceOutput.accept(resolvedLoc, () -> new ByteArrayInputStream(bytes));
                    }

                    // Nested sounds/sounds/ path expected by Sound.SOUND_LISTER for synthetic sounds.json entries
                    String nestedPath = "sounds/sounds/" + cleanSubPath;
                    if (matchesDirectory(nestedPath, normalizedDir)) {
                        ResourceLocation nestedLoc = ResourceLocation.fromNamespaceAndPath(namespace, nestedPath);
                        resourceOutput.accept(nestedLoc, () -> new ByteArrayInputStream(bytes));
                    }
                }
            }
        }

        // List dynamic textures only within the requested directory prefix so DirectoryLister never slices foreign paths
        if (normalizedDir.isEmpty() || "textures".equals(normalizedDir) || normalizedDir.startsWith("textures/")) {
            for (Map.Entry<ResourceLocation, byte[]> entry : AssetCache.INSTANCE.getAllTextures().entrySet()) {
                ResourceLocation id = entry.getKey();
                if (id.getNamespace().equalsIgnoreCase(namespace)) {
                    String subPath = id.getPath();
                    if (!subPath.startsWith("textures/")) {
                        subPath = "textures/" + subPath;
                    }
                    if (!subPath.endsWith(".png")) {
                        subPath = subPath + ".png";
                    }
                    if (matchesDirectory(subPath, normalizedDir)) {
                        byte[] bytes = entry.getValue();
                        ResourceLocation resolvedLoc = ResourceLocation.fromNamespaceAndPath(namespace, subPath);
                        resourceOutput.accept(resolvedLoc, () -> new ByteArrayInputStream(bytes));
                    }
                }
            }
        }
    }

    private static String normalizeDirectoryPath(@Nullable String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        String trimmed = path;
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static boolean matchesDirectory(String candidatePath, String normalizedDir) {
        if (normalizedDir.isEmpty()) {
            return true;
        }
        return candidatePath.startsWith(normalizedDir + "/") || candidatePath.equals(normalizedDir);
    }

    @Override
    public @NotNull Set<String> getNamespaces(@NotNull PackType type) {
        if (type != PackType.CLIENT_RESOURCES) {
            return Collections.emptySet();
        }
        return AssetCache.INSTANCE.getNamespaces();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> @Nullable T getMetadataSection(@NotNull MetadataSectionSerializer<T> serializer) {
        if (serializer == PackMetadataSection.TYPE) {
            int packVersion = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
            return (T) new PackMetadataSection(
                    Component.literal("HnS Virtual Assets"),
                    packVersion,
                    Optional.empty()
            );
        }
        return null;
    }

    @Override
    public @NotNull PackLocationInfo location() {
        return this.locationInfo;
    }

    @Override
    public void close() {
        // No underlying physical file descriptors to close
    }
}

