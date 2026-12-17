package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.utils.FancyPathParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Unified sound resolution and asset-registration helper for HnScript.
 * <p>
 * Delegates path normalization and thread-local loading context to {@link FancyPathParser},
 * supporting traditional {@link ResourceLocation} sound IDs as well as script-relative and
 * datapack {@code .ogg} files while disallowing inline Base64 sound payloads.
 */
public final class HnsSoundHelper {

    private static final String OGG_EXTENSION = ".ogg";
    private static final String SOUNDS_PREFIX = "sounds/";
    private static final String ASSETS_PREFIX = "assets/";
    private static final String ASSETS_SOUNDS_PREFIX = "assets/sounds/";

    private static final Set<String> REGISTERED_SOUND_PARAM_KEYS = ConcurrentHashMap.newKeySet();
    private static volatile BiConsumer<ResourceLocation, byte[]> clientAssetCacheRegistrar;

    static {
        REGISTERED_SOUND_PARAM_KEYS.add("sound");
        FancyPathParser.registerActionPathKeys("playSound", "sound");
        FancyPathParser.registerPathResolver("playSound.sound", HnsSoundHelper::resolveSoundString);
        FancyPathParser.registerNestedPathParamKey("weaponSounds");
        FancyPathParser.registerPathResolver("weaponSounds", HnsSoundHelper::resolveSoundString);
    }

    private HnsSoundHelper() {
    }

    /**
     * Ensures static sound path resolvers are registered with {@link FancyPathParser}.
     */
    public static void init() {
        // Trigger static initialization cleanly
    }

    /**
     * Registers a client-side hook so dynamically discovered sound bytes also populate
     * the client {@code AssetCache} without introducing client classloading references here.
     */
    public static void registerClientAssetRegistrar(@Nullable BiConsumer<ResourceLocation, byte[]> registrar) {
        clientAssetCacheRegistrar = registrar;
    }

    /**
     * Runs {@code action} with thread-bound script source and {@link ResourceManager} context.
     */
    public static <T> T withScriptContext(
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager,
            Supplier<T> action
    ) {
        ResourceLocation effectiveSource = scriptSource != null ? scriptSource : FancyPathParser.currentScriptSource();
        ResourceManager effectiveManager = resourceManager != null ? resourceManager : FancyPathParser.currentResourceManager();
        return FancyPathParser.withContext(effectiveSource, effectiveManager, action);
    }

    /**
     * Runs {@code action} with thread-bound {@link ResourceManager} context.
     */
    public static void withResourceManager(@Nullable ResourceManager resourceManager, Runnable action) {
        if (resourceManager != null) {
            FancyPathParser.withResourceManager(resourceManager, action);
        } else {
            action.run();
        }
    }

    @Nullable
    public static ResourceLocation currentScriptSource() {
        return FancyPathParser.currentScriptSource();
    }

    @Nullable
    public static ResourceManager currentResourceManager() {
        return FancyPathParser.currentResourceManager();
    }

    @Nullable
    public static ResourceLocation parseSourceLocation(
            @Nullable String rawSourceName,
            @Nullable ResourceLocation fallbackId
    ) {
        return FancyPathParser.parseSourceLocation(rawSourceName, fallbackId);
    }

    /**
     * Checks if {@code bytes} begins with the Ogg Vorbis container magic bytes ({@code OggS}).
     */
    public static boolean hasOggHeader(@Nullable byte[] bytes) {
        return bytes != null
                && bytes.length >= 4
                && bytes[0] == 'O'
                && bytes[1] == 'g'
                && bytes[2] == 'g'
                && bytes[3] == 'S';
    }

    /**
     * Registers domain-specific parameter keys that hold sound references so host mods can extend sound resolution.
     */
    public static void registerSoundParameterKeys(String... keys) {
        if (keys == null) {
            return;
        }
        for (String key : keys) {
            if (key != null && !key.isBlank()) {
                REGISTERED_SOUND_PARAM_KEYS.add(key.trim());
            }
        }
    }

    /**
     * Checks whether a script parameter key is registered to carry a sound reference.
     */
    public static boolean isSoundParameterKey(@Nullable String key) {
        return key != null && REGISTERED_SOUND_PARAM_KEYS.contains(key);
    }

    /**
     * Resolves any sound path using the currently bound loading thread context.
     */
    @Nullable
    public static String resolveSoundString(@Nullable String rawSound) {
        return resolveSoundString(rawSound, currentScriptSource(), currentResourceManager());
    }

    /**
     * Resolves any sound path using explicit script source context and {@link ResourceManager}.
     */
    @Nullable
    public static String resolveSoundString(
            @Nullable String rawSound,
            @Nullable ResourceLocation scriptSourceContext,
            @Nullable ResourceManager resourceManager
    ) {
        if (rawSound == null || rawSound.isBlank()) {
            return rawSound;
        }
        ResourceLocation resolved = resolveAndRegisterSound(rawSound, scriptSourceContext, resourceManager);
        return resolved != null ? resolved.toString() : rawSound.trim();
    }

    /**
     * Resolves a sound reference into a playable {@link ResourceLocation}, registering discovered
     * {@code .ogg} files in {@link AssetLoader} (and client cache if applicable).
     */
    @Nullable
    public static ResourceLocation resolveAndRegisterSound(
            @Nullable String rawSound,
            @Nullable ResourceLocation scriptSourceContext,
            @Nullable ResourceManager resourceManager
    ) {
        if (rawSound == null || rawSound.isBlank() || FancyPathParser.looksLikeInlineBase64(rawSound)) {
            return null;
        }

        ResourceLocation existingFile = FancyPathParser.findExistingFile(
                rawSound, scriptSourceContext, resourceManager, OGG_EXTENSION
        );
        if (existingFile != null) {
            ResourceLocation canonicalId = toCanonicalSoundId(existingFile);
            if (AssetLoader.INSTANCE.getSound(canonicalId) == null) {
                tryRegisterFromResourceManager(canonicalId, existingFile, resourceManager);
            }
            return canonicalId;
        }

        FancyPathParser.ParsedPath parsed = FancyPathParser.parse(rawSound, scriptSourceContext, resourceManager);
        if (!parsed.isValid()) {
            return null;
        }

        ResourceLocation parsedLoc = parsed.location();
        ResourceLocation canonicalId = toCanonicalSoundId(parsedLoc);
        if (AssetLoader.INSTANCE.getSound(canonicalId) != null
                || AssetLoader.INSTANCE.getSound(parsedLoc) != null) {
            return canonicalId;
        }

        tryRegisterFromResourceManager(canonicalId, ensureOggPath(parsedLoc), resourceManager);
        return canonicalId;
    }

    /**
     * Pre-resolves registered sound arguments inside compiled event statements against {@code fallbackId}.
     */
    public static void resolveEventBlockSounds(
            @Nullable ParsedHnsScript parsed,
            @Nullable ResourceLocation fallbackId,
            @Nullable ResourceManager resourceManager
    ) {
        ResourceLocation scriptSource = parseSourceLocation(parsed != null ? parsed.sourceName() : null, fallbackId);
        FancyPathParser.resolveEventBlockPaths(parsed, scriptSource, resourceManager);
    }

    @Nullable
    private static ResourceLocation ensureOggPath(@Nullable ResourceLocation location) {
        if (location == null) {
            return null;
        }
        String path = location.getPath();
        if (path.endsWith(OGG_EXTENSION)) {
            return location;
        }
        return ResourceLocation.tryBuild(location.getNamespace(), path + OGG_EXTENSION);
    }

    private static ResourceLocation toCanonicalSoundId(ResourceLocation fileLocation) {
        String normalized = ResourceHelper.normalizeAssetPath(
                fileLocation.getPath(), OGG_EXTENSION, ASSETS_SOUNDS_PREFIX, ASSETS_PREFIX, SOUNDS_PREFIX
        );
        return ResourceLocation.fromNamespaceAndPath(fileLocation.getNamespace(), normalized);
    }

    private static boolean tryRegisterFromResourceManager(
            ResourceLocation canonicalId,
            @Nullable ResourceLocation oggFileLocation,
            @Nullable ResourceManager resourceManager
    ) {
        if (canonicalId == null || oggFileLocation == null) {
            return false;
        }
        if (AssetLoader.INSTANCE.getSound(canonicalId) != null) {
            return true;
        }
        ResourceManager effectiveManager = resourceManager != null ? resourceManager : currentResourceManager();
        byte[] bytes = ResourceHelper.readBytes(effectiveManager, oggFileLocation);
        if (bytes != null && bytes.length > 0) {
            registerSoundAsset(canonicalId, bytes);
            return true;
        }
        return false;
    }

    private static void registerSoundAsset(ResourceLocation id, byte[] oggBytes) {
        AssetLoader.INSTANCE.registerSound(id, oggBytes);
        BiConsumer<ResourceLocation, byte[]> clientRegistrar = clientAssetCacheRegistrar;
        if (clientRegistrar != null) {
            clientRegistrar.accept(id, oggBytes);
        }
    }
}
