package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExpression;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Unified sound resolution and Base64/.ogg conversion helper for HnScript.
 * <p>
 * Supports traditional {@link ResourceLocation} sound IDs, script-relative {@code .ogg} files
 * located in the same folder as an {@code .hns} script, and inline Base64-encoded Ogg Vorbis payloads.
 */
public final class HnsSoundHelper {

    private static final String OGG_MAGIC_BASE64_PREFIX = "T2dnUw";
    private static final String DATA_AUDIO_PREFIX = "data:audio/";
    private static final String OGG_EXTENSION = ".ogg";
    private static final String SOUNDS_PREFIX = "sounds/";
    private static final String ASSETS_PREFIX = "assets/";
    private static final String ASSETS_SOUNDS_PREFIX = "assets/sounds/";

    private static final ThreadLocal<ResourceLocation> CURRENT_SCRIPT_SOURCE = new ThreadLocal<>();
    private static final ThreadLocal<ResourceManager> CURRENT_RESOURCE_MANAGER = new ThreadLocal<>();
    private static final Set<String> REGISTERED_SOUND_PARAM_KEYS = ConcurrentHashMap.newKeySet();

    static {
        REGISTERED_SOUND_PARAM_KEYS.add("sound");
    }

    private static volatile BiConsumer<ResourceLocation, byte[]> clientAssetCacheRegistrar;

    private HnsSoundHelper() {
    }

    /**
     * Registers a client-side hook so resolved runtime sounds (e.g. Base64 payloads) also populate
     * the client {@code AssetCache} without introducing client classloading references here.
     */
    public static void registerClientAssetRegistrar(@Nullable BiConsumer<ResourceLocation, byte[]> registrar) {
        clientAssetCacheRegistrar = registrar;
    }

    /**
     * Runs {@code action} with an active script source location and {@link ResourceManager}
     * bound to the current loading thread so nested components resolve relative {@code .ogg} files automatically.
     */
    public static <T> T withScriptContext(
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager,
            Supplier<T> action
    ) {
        ResourceLocation prevSource = CURRENT_SCRIPT_SOURCE.get();
        ResourceManager prevManager = CURRENT_RESOURCE_MANAGER.get();
        if (scriptSource != null) {
            CURRENT_SCRIPT_SOURCE.set(scriptSource);
        }
        if (resourceManager != null) {
            CURRENT_RESOURCE_MANAGER.set(resourceManager);
        }
        try {
            return action.get();
        } finally {
            restoreThreadLocal(CURRENT_SCRIPT_SOURCE, prevSource);
            restoreThreadLocal(CURRENT_RESOURCE_MANAGER, prevManager);
        }
    }

    /**
     * Runs {@code action} with an active {@link ResourceManager} bound to the current loading thread.
     */
    public static void withResourceManager(@Nullable ResourceManager resourceManager, Runnable action) {
        ResourceManager prevManager = CURRENT_RESOURCE_MANAGER.get();
        if (resourceManager != null) {
            CURRENT_RESOURCE_MANAGER.set(resourceManager);
        }
        try {
            action.run();
        } finally {
            restoreThreadLocal(CURRENT_RESOURCE_MANAGER, prevManager);
        }
    }

    private static <T> void restoreThreadLocal(ThreadLocal<T> local, @Nullable T previous) {
        if (previous == null) {
            local.remove();
        } else {
            local.set(previous);
        }
    }

    /**
     * Returns the full file {@link ResourceLocation} of the script currently being deserialized, if any.
     */
    @Nullable
    public static ResourceLocation currentScriptSource() {
        return CURRENT_SCRIPT_SOURCE.get();
    }

    /**
     * Returns the {@link ResourceManager} bound to the current datapack reload thread, if any.
     */
    @Nullable
    public static ResourceManager currentResourceManager() {
        return CURRENT_RESOURCE_MANAGER.get();
    }

    /**
     * Parses a raw script source location string (e.g. from {@link ParsedHnsScript#sourceName()})
     * into a {@link ResourceLocation}, falling back to {@code fallbackId} if needed.
     */
    @Nullable
    public static ResourceLocation parseSourceLocation(
            @Nullable String rawSourceName,
            @Nullable ResourceLocation fallbackId
    ) {
        if (rawSourceName != null && !rawSourceName.isBlank()) {
            ResourceLocation resolved = ResourceHelper.resolvePath(null, rawSourceName.trim());
            if (resolved != null) {
                return resolved;
            }
        }
        return fallbackId;
    }

    /**
     * Checks whether {@code input} appears to be a Base64-encoded Ogg Vorbis audio payload.
     */
    public static boolean isBase64Sound(@Nullable String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String trimmed = input.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith(DATA_AUDIO_PREFIX)) {
            return true;
        }
        if (trimmed.length() < 16 || trimmed.contains(" ") || trimmed.contains(":")) {
            return false;
        }
        String cleaned = cleanBase64(trimmed);
        if (cleaned.startsWith(OGG_MAGIC_BASE64_PREFIX)) {
            return true;
        }
        if (cleaned.length() >= 32) {
            try {
                byte[] decoded = Base64.getDecoder().decode(cleaned);
                return hasOggHeader(decoded);
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        return false;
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
     * Strips optional data URI metadata and whitespace from a Base64 audio payload.
     */
    public static String cleanBase64(@Nullable String input) {
        return ResourceHelper.cleanBase64(input).replaceAll("\\s+", "");
    }

    /**
     * Decodes a Base64 Ogg Vorbis string into raw {@code .ogg} bytes.
     */
    public static byte[] decodeBase64Ogg(@Nullable String input) {
        if (input == null || input.isBlank()) {
            return new byte[0];
        }
        try {
            return Base64.getDecoder().decode(cleanBase64(input));
        } catch (IllegalArgumentException e) {
            HnScriptMod.LOGGER.warn("Failed to decode Base64 sound payload: {}", e.getMessage());
            return new byte[0];
        }
    }

    /**
     * Encodes raw {@code .ogg} audio bytes to a standard Base64 string.
     */
    @Nullable
    public static String encodeOggToBase64(@Nullable byte[] oggBytes) {
        if (oggBytes == null || oggBytes.length == 0) {
            return null;
        }
        return Base64.getEncoder().encodeToString(oggBytes);
    }

    /**
     * Reads an {@code .ogg} sound resource and converts its bytes to Base64 using optional script context.
     */
    @Nullable
    public static String readSoundAsBase64(
            @Nullable ResourceManager resourceManager,
            @Nullable ResourceLocation scriptSourceContext,
            @Nullable String rawPath
    ) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }
        if (isBase64Sound(rawPath)) {
            return cleanBase64(rawPath);
        }
        ResourceLocation fileLoc = resolveRelativeOggFileLocation(rawPath.trim(), scriptSourceContext);
        if (fileLoc == null) {
            return null;
        }
        byte[] bytes = ResourceHelper.readBytes(resourceManager, fileLoc);
        if (bytes == null || bytes.length == 0) {
            bytes = AssetLoader.INSTANCE.getSound(fileLoc);
        }
        return encodeOggToBase64(bytes);
    }

    /**
     * Resolves any sound input (vanilla/mod ID, relative {@code .ogg} path in the script folder,
     * datapack {@code data/...} path, or inline Base64 {@code .ogg} string) using the currently bound
     * loading thread context, returning the canonical playable sound string (or {@code rawSound} if unchanged).
     */
    @Nullable
    public static String resolveSoundString(@Nullable String rawSound) {
        return resolveSoundString(rawSound, CURRENT_SCRIPT_SOURCE.get(), CURRENT_RESOURCE_MANAGER.get());
    }

    /**
     * Resolves any sound input using explicit script source context and {@link ResourceManager}.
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
     * Resolves any sound input into a playable {@link ResourceLocation}, registering discovered {@code .ogg}
     * files or decoded Base64 Ogg Vorbis payloads in {@link AssetLoader} (and client cache if applicable).
     */
    @Nullable
    public static ResourceLocation resolveAndRegisterSound(
            @Nullable String rawSound,
            @Nullable ResourceLocation scriptSourceContext,
            @Nullable ResourceManager resourceManager
    ) {
        if (rawSound == null || rawSound.isBlank()) {
            return null;
        }
        String trimmed = rawSound.trim().replace('\\', '/');

        // 1. Inline Base64 .ogg payload -> decode, hash to deterministic ID, register bytes
        if (isBase64Sound(trimmed)) {
            byte[] oggBytes = decodeBase64Ogg(trimmed);
            if (oggBytes.length == 0) {
                return null;
            }
            String ns = (scriptSourceContext != null && !scriptSourceContext.getNamespace().isBlank())
                    ? scriptSourceContext.getNamespace()
                    : HnScriptMod.defaultNamespace();
            ResourceLocation inlineId = computeDeterministicSoundId(oggBytes, ns);
            registerSoundAsset(inlineId, oggBytes);
            return inlineId;
        }

        // 2. Explicit datapack path (data/... or assets/...)
        if (trimmed.startsWith("data/") || trimmed.startsWith("assets/")) {
            ResourceLocation parsed = ResourceHelper.resolvePath(null, trimmed);
            if (parsed == null) {
                return null;
            }
            ResourceLocation oggFileLoc = ensureOggPath(parsed);
            ResourceLocation canonicalId = toCanonicalSoundId(parsed);
            tryRegisterFromResourceManager(canonicalId, oggFileLoc, resourceManager);
            return canonicalId;
        }

        // 3. Explicit namespace:path ID (still allow lazy .ogg lookup in AssetLoader/ResourceManager)
        if (trimmed.contains(":")) {
            ResourceLocation parsed = ResourceHelper.resolveSoundLocation(trimmed);
            if (parsed == null) {
                return null;
            }
            ResourceLocation oggCandidate = ensureOggPath(ResourceLocation.tryParse(trimmed));
            tryRegisterFromResourceManager(parsed, oggCandidate, resourceManager);
            return parsed;
        }

        // 4. Unqualified / relative reference (e.g. "meu_swing.ogg", "./swing", "sfx/slash")
        if (scriptSourceContext != null) {
            ResourceLocation relativeFile = resolveRelativeOggFileLocation(trimmed, scriptSourceContext);
            if (relativeFile != null) {
                ResourceLocation canonicalRelativeId = toCanonicalSoundId(relativeFile);
                if (AssetLoader.INSTANCE.getSound(canonicalRelativeId) != null
                        || AssetLoader.INSTANCE.getSound(relativeFile) != null) {
                    return canonicalRelativeId;
                }
                if (tryRegisterFromResourceManager(canonicalRelativeId, relativeFile, resourceManager)) {
                    return canonicalRelativeId;
                }
            }
        }

        // 5. Fallback to default namespace canonical lookup
        String defaultNs = (scriptSourceContext != null && !scriptSourceContext.getNamespace().isBlank())
                ? scriptSourceContext.getNamespace()
                : HnScriptMod.defaultNamespace();
        String normalizedPath = ResourceHelper.normalizeAssetPath(trimmed, OGG_EXTENSION, ASSETS_SOUNDS_PREFIX, ASSETS_PREFIX, SOUNDS_PREFIX);
        ResourceLocation fallbackId = ResourceLocation.tryBuild(defaultNs, normalizedPath);
        if (fallbackId != null) {
            ResourceLocation oggCandidate = ensureOggPath(fallbackId);
            tryRegisterFromResourceManager(fallbackId, oggCandidate, resourceManager);
        }
        return fallbackId;
    }

    /**
     * Pre-resolves literal {@code sound} arguments inside compiled {@code playSound} event statements
     * so relative {@code .ogg} paths and inline Base64 payloads declared in {@code .hns} scripts bind
     * to the script's own folder during cold-path datapack loading.
     */
    public static void resolveEventBlockSounds(
            @Nullable ParsedHnsScript parsed,
            @Nullable ResourceLocation fallbackId,
            @Nullable ResourceManager resourceManager
    ) {
        if (parsed == null || parsed.eventBlocks() == null || parsed.eventBlocks().isEmpty()) {
            return;
        }
        ResourceLocation scriptSource = parseSourceLocation(parsed.sourceName(), fallbackId);
        if (scriptSource == null && resourceManager == null) {
            return;
        }
        for (ScriptEventBlock block : parsed.eventBlocks().values()) {
            if (block != null && block.getStatements() != null) {
                for (ScriptStatement stmt : block.getStatements()) {
                    resolveStatementSounds(stmt, scriptSource, resourceManager);
                }
            }
        }
    }

    private static void resolveStatementSounds(
            @Nullable ScriptStatement statement,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        if (statement == null) {
            return;
        }
        if (statement instanceof ScriptStatement.ActionStatement action) {
            String name = action.actionName();
            if ("playSound".equals(name) || (name != null && name.endsWith(":playSound"))) {
                ScriptExpression soundExpr = action.parameters().get("sound");
                if (soundExpr instanceof ScriptExpression.LiteralExpression lit
                        && lit.value() instanceof String rawSound) {
                    String resolved = resolveSoundString(rawSound, scriptSource, resourceManager);
                    if (resolved != null && !resolved.equals(rawSound)) {
                        Map<String, ScriptExpression> updated = new LinkedHashMap<>(action.parameters());
                        updated.put("sound", new ScriptExpression.LiteralExpression(resolved));
                        action.replaceParameters(updated);
                    }
                }
            } else if (action.parameters().containsKey("weaponSounds")) {
                ScriptExpression soundsExpr = action.parameters().get("weaponSounds");
                ScriptExpression resolvedExpr = resolveSoundBlockExpression(soundsExpr, scriptSource, resourceManager);
                if (resolvedExpr != null && resolvedExpr != soundsExpr) {
                    Map<String, ScriptExpression> updated = new LinkedHashMap<>(action.parameters());
                    updated.put("weaponSounds", resolvedExpr);
                    action.replaceParameters(updated);
                }
            }
            return;
        }

        if (statement instanceof ScriptStatement.BlockStatement block) {
            resolveStatementList(block.statements(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.TargetScopeStatement targetScope) {
            resolveStatementList(targetScope.statements(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.SpatialScopeStatement spatialScope) {
            resolveStatementList(spatialScope.statements(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.AfterTicksStatement delayed) {
            resolveStatementList(delayed.statements(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.IfStatement cond) {
            resolveStatementList(cond.thenBranch(), scriptSource, resourceManager);
            if (cond.elseIfBranches() != null) {
                for (ScriptStatement.ElseIfBranch branch : cond.elseIfBranches()) {
                    resolveStatementList(branch.statements(), scriptSource, resourceManager);
                }
            }
            resolveStatementList(cond.elseBranch(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.SwitchStatement sw) {
            if (sw.cases() != null) {
                for (ScriptStatement.SwitchCase arm : sw.cases()) {
                    resolveStatementList(arm.statements(), scriptSource, resourceManager);
                }
            }
            resolveStatementList(sw.defaultBranch(), scriptSource, resourceManager);
        } else if (statement instanceof ScriptStatement.SrsStatement srs) {
            resolveStatementList(srs.repeatBlock(), scriptSource, resourceManager);
            resolveStatementList(srs.onEveryInteraction(), scriptSource, resourceManager);
        }
    }

    private static void resolveStatementList(
            @Nullable List<ScriptStatement> statements,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        if (statements == null) {
            return;
        }
        for (ScriptStatement stmt : statements) {
            resolveStatementSounds(stmt, scriptSource, resourceManager);
        }
    }

    @Nullable
    private static ScriptExpression resolveSoundBlockExpression(
            @Nullable ScriptExpression expr,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        if (expr == null) {
            return null;
        }
        if (expr instanceof ScriptExpression.LiteralExpression lit) {
            if (lit.value() instanceof String rawSound && !rawSound.isBlank()) {
                String resolved = resolveSoundString(rawSound, scriptSource, resourceManager);
                if (resolved != null && !resolved.equals(rawSound)) {
                    return new ScriptExpression.LiteralExpression(resolved);
                }
            }
            return expr;
        }
        if (expr instanceof ScriptExpression.ArrayExpression array) {
            boolean changed = false;
            List<ScriptExpression> updated = new ArrayList<>(array.elements().size());
            for (ScriptExpression elem : array.elements()) {
                ScriptExpression resolved = resolveSoundBlockExpression(elem, scriptSource, resourceManager);
                if (resolved != elem) {
                    changed = true;
                }
                updated.add(resolved != null ? resolved : elem);
            }
            return changed ? new ScriptExpression.ArrayExpression(updated) : expr;
        }
        if (expr instanceof ScriptExpression.ObjectExpression obj) {
            boolean changed = false;
            Map<String, ScriptExpression> updated = new LinkedHashMap<>(obj.entries().size());
            for (Map.Entry<String, ScriptExpression> entry : obj.entries().entrySet()) {
                String key = entry.getKey();
                ScriptExpression val = entry.getValue();
                ScriptExpression resolvedVal = ("pitch".equals(key) || "volume".equals(key))
                        ? val
                        : resolveSoundBlockExpression(val, scriptSource, resourceManager);
                if (resolvedVal != val) {
                    changed = true;
                }
                updated.put(key, resolvedVal != null ? resolvedVal : val);
            }
            return changed ? new ScriptExpression.ObjectExpression(updated) : expr;
        }
        return expr;
    }

    @Nullable
    private static ResourceLocation resolveRelativeOggFileLocation(
            String rawPath,
            @Nullable ResourceLocation scriptSourceContext
    ) {
        String candidate = rawPath.endsWith(OGG_EXTENSION) ? rawPath : rawPath + OGG_EXTENSION;
        ResourceLocation resolved = ResourceHelper.resolvePath(scriptSourceContext, candidate);
        if (resolved == null && !candidate.endsWith(OGG_EXTENSION)) {
            resolved = ResourceHelper.resolvePath(scriptSourceContext, candidate + OGG_EXTENSION);
        }
        return resolved;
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
        ResourceManager effectiveManager = resourceManager != null ? resourceManager : CURRENT_RESOURCE_MANAGER.get();
        byte[] bytes = ResourceHelper.readBytes(effectiveManager, oggFileLocation);
        if (bytes != null && bytes.length > 0) {
            // Convert via Base64 round-trip only when validating/storing dynamically loaded script sounds
            String base64 = encodeOggToBase64(bytes);
            byte[] normalizedBytes = decodeBase64Ogg(base64);
            if (normalizedBytes.length > 0) {
                registerSoundAsset(canonicalId, normalizedBytes);
                return true;
            }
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

    private static ResourceLocation computeDeterministicSoundId(byte[] oggBytes, String namespace) {
        String safeNs = (namespace != null && !namespace.isBlank()) ? namespace.trim() : HnScriptMod.defaultNamespace();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(oggBytes);
            StringBuilder hex = new StringBuilder(16);
            for (int i = 0; i < 8 && i < hash.length; i++) {
                hex.append(String.format("%02x", hash[i]));
            }
            return ResourceLocation.fromNamespaceAndPath(safeNs, "inline_sound_" + hex);
        } catch (NoSuchAlgorithmException e) {
            return ResourceLocation.fromNamespaceAndPath(
                    safeNs,
                    "inline_sound_" + Integer.toHexString(new String(oggBytes, StandardCharsets.ISO_8859_1).hashCode())
            );
        }
    }
}
