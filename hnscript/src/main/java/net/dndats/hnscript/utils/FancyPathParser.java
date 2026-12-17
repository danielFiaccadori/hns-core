package net.dndats.hnscript.utils;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExpression;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Single unified resource/asset path parser for HnScript.
 * Normalizes direct {@code data/<ns>/...} and {@code assets/<ns>/...} paths, namespaced IDs
 * ({@code modid:path}), and script-relative paths ({@code file.ext}, {@code ./file.ext},
 * {@code ../dir/file.ext}) into canonical {@link ResourceLocation}s.
 * Inline Base64 payloads embedded directly inside script lines are explicitly rejected.
 */
public final class FancyPathParser {

    /**
     * Normalized path classification returned by {@link #parse(String, ResourceLocation, ResourceManager)}.
     */
    public enum PathKind {
        EMPTY,
        RESOURCE_LOCATION
    }

    /**
     * Immutable result of parsing a raw resource path string.
     */
    public record ParsedPath(
            PathKind kind,
            @Nullable ResourceLocation location,
            @Nullable String rawInput
    ) {
        public static final ParsedPath EMPTY = new ParsedPath(PathKind.EMPTY, null, null);

        public boolean isEmpty() {
            return this.location == null;
        }

        public boolean isValid() {
            return this.location != null;
        }

        @Nullable
        public String asString() {
            return this.location != null ? this.location.toString() : null;
        }
    }

    /**
     * Strategy interface used to post-process or resolve literal string path parameters inside
     * script action AST nodes (for example registering audio assets when resolving sound paths).
     */
    @FunctionalInterface
    public interface ActionPathResolver {
        @Nullable
        String resolve(String rawValue, @Nullable ResourceLocation scriptSource, @Nullable ResourceManager resourceManager);
    }

    private static final String[] STANDARD_ASSET_EXTENSIONS = {
            ".geo.json",
            ".animation.json",
            ".png",
            ".ogg",
            ".json",
            ".hns",
            ".vfx",
            ".mcmeta",
            ".wav"
    };

    private static final String[] STANDARD_ROOT_DIRECTORIES = {
            "textures/",
            "sounds/",
            "models/",
            "animations/",
            "geo/",
            "particles/",
            "scripts/",
            "icons/"
    };

    private static final ThreadLocal<ResourceLocation> CURRENT_SCRIPT_SOURCE = new ThreadLocal<>();
    private static final ThreadLocal<ResourceManager> CURRENT_RESOURCE_MANAGER = new ThreadLocal<>();

    private static final Map<String, Set<String>> ACTION_PATH_KEYS = new ConcurrentHashMap<>();
    private static final Set<String> NESTED_EXPRESSION_PARAM_KEYS = ConcurrentHashMap.newKeySet();
    private static final Map<String, ActionPathResolver> ACTION_KEY_RESOLVERS = new ConcurrentHashMap<>();
    private static final Set<String> NUMERIC_SOUND_SKIP_KEYS = Set.of("pitch", "volume");

    static {
        registerActionPathKeys("spawnVfxEntity", "model", "texture", "animation");
        registerActionPathKeys("attachPlayerVfx", "model", "texture", "animation");
        registerActionPathKeys("replaceCrosshair", "texture");
    }

    private FancyPathParser() {
    }

    /**
     * Registers parameter keys whose literal string values should be resolved by
     * {@link FancyPathParser} for a specific HnScript action name.
     *
     * @param actionName Action identifier (e.g. {@code "spawnVfxEntity"}).
     * @param paramKeys  Parameter names holding asset paths.
     */
    public static void registerActionPathKeys(String actionName, String... paramKeys) {
        if (actionName == null || actionName.isBlank() || paramKeys == null || paramKeys.length == 0) {
            return;
        }
        String normalizedAction = stripActionNamespace(actionName);
        Set<String> keys = ACTION_PATH_KEYS.computeIfAbsent(normalizedAction, k -> ConcurrentHashMap.newKeySet());
        for (String key : paramKeys) {
            if (key != null && !key.isBlank()) {
                keys.add(key);
            }
        }
    }

    /**
     * Registers a custom resolver for a specific {@code actionName.paramKey} or standalone
     * {@code paramKey} (such as {@code "playSound.sound"} or {@code "weaponSounds"}).
     *
     * @param compositeOrParamKey Either {@code "<action>.<param>"} or a global {@code "<param>"} key.
     * @param resolver            Resolver transforming the raw path into a canonical value.
     */
    public static void registerPathResolver(String compositeOrParamKey, ActionPathResolver resolver) {
        if (compositeOrParamKey == null || compositeOrParamKey.isBlank() || resolver == null) {
            return;
        }
        ACTION_KEY_RESOLVERS.put(compositeOrParamKey, resolver);
    }

    /**
     * Registers a parameter key whose value may be a literal, array, or nested object block
     * containing path expressions (such as {@code weaponSounds}).
     *
     * @param paramKey Parameter key name.
     */
    public static void registerNestedPathParamKey(String paramKey) {
        if (paramKey != null && !paramKey.isBlank()) {
            NESTED_EXPRESSION_PARAM_KEYS.add(paramKey);
        }
    }

    /**
     * Executes {@code action} with thread-bound script source context and {@link ResourceManager}.
     */
    public static <T> T withContext(
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager,
            Supplier<T> action
    ) {
        ResourceLocation previousSource = CURRENT_SCRIPT_SOURCE.get();
        ResourceManager previousManager = CURRENT_RESOURCE_MANAGER.get();
        CURRENT_SCRIPT_SOURCE.set(scriptSource);
        CURRENT_RESOURCE_MANAGER.set(resourceManager);
        try {
            return action.get();
        } finally {
            restoreContext(previousSource, previousManager);
        }
    }

    /**
     * Executes {@code action} with thread-bound script source context and {@link ResourceManager}.
     */
    public static void withContext(
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager,
            Runnable action
    ) {
        withContext(scriptSource, resourceManager, () -> {
            action.run();
            return null;
        });
    }

    /**
     * Executes {@code action} with a thread-bound {@link ResourceManager} while preserving the
     * current script source context.
     */
    public static <T> T withResourceManager(@Nullable ResourceManager resourceManager, Supplier<T> action) {
        return withContext(CURRENT_SCRIPT_SOURCE.get(), resourceManager, action);
    }

    /**
     * Executes {@code action} with a thread-bound {@link ResourceManager} while preserving the
     * current script source context.
     */
    public static void withResourceManager(@Nullable ResourceManager resourceManager, Runnable action) {
        withContext(CURRENT_SCRIPT_SOURCE.get(), resourceManager, action);
    }

    private static void restoreContext(@Nullable ResourceLocation previousSource, @Nullable ResourceManager previousManager) {
        if (previousSource == null) {
            CURRENT_SCRIPT_SOURCE.remove();
        } else {
            CURRENT_SCRIPT_SOURCE.set(previousSource);
        }
        if (previousManager == null) {
            CURRENT_RESOURCE_MANAGER.remove();
        } else {
            CURRENT_RESOURCE_MANAGER.set(previousManager);
        }
    }

    @Nullable
    public static ResourceLocation currentScriptSource() {
        return CURRENT_SCRIPT_SOURCE.get();
    }

    @Nullable
    public static ResourceManager currentResourceManager() {
        return CURRENT_RESOURCE_MANAGER.get();
    }

    /**
     * Converts a parsed script {@code sourceName} (or fallback ID) into a valid script source
     * {@link ResourceLocation} carrying directory information when available.
     */
    @Nullable
    public static ResourceLocation parseSourceLocation(
            @Nullable String sourceName,
            @Nullable ResourceLocation fallbackId
    ) {
        if (sourceName != null && !sourceName.isBlank()) {
            ParsedPath parsed = parseRawIgnoringContext(sourceName.trim());
            if (parsed.isValid()) {
                return parsed.location();
            }
        }
        return fallbackId;
    }

    /**
     * Parses a resource/file path using the current thread-bound script source and resource manager.
     */
    public static ParsedPath parse(@Nullable String rawPath) {
        return parse(rawPath, CURRENT_SCRIPT_SOURCE.get(), CURRENT_RESOURCE_MANAGER.get());
    }

    /**
     * Parses a resource/file path against {@code scriptContext} using the current resource manager.
     */
    public static ParsedPath parse(@Nullable String rawPath, @Nullable ResourceLocation scriptContext) {
        return parse(rawPath, scriptContext, CURRENT_RESOURCE_MANAGER.get());
    }

    /**
     * Unified entrypoint that parses any supported HnScript asset/resource path into a {@link ParsedPath}.
     */
    public static ParsedPath parse(
            @Nullable String rawPath,
            @Nullable ResourceLocation scriptContext,
            @Nullable ResourceManager resourceManager
    ) {
        if (rawPath == null || rawPath.isBlank()) {
            return ParsedPath.EMPTY;
        }

        String trimmed = rawPath.trim();
        if (looksLikeInlineBase64(trimmed)) {
            HnScriptMod.LOGGER.warn(
                    "Inline Base64 asset payload in script line is not supported; use a file path instead."
            );
            return ParsedPath.EMPTY;
        }

        String normalized = trimmed.replace('\\', '/');
        String unprefixedRoot = stripLeadingSlashes(normalized);

        // 1. Direct pack paths: data/<ns>/<rest> or assets/<ns>/<rest>
        ResourceLocation packLocation = tryParsePackRootPath(unprefixedRoot);
        if (packLocation != null) {
            return new ParsedPath(PathKind.RESOURCE_LOCATION, packLocation, rawPath);
        }

        // 2. Explicit namespaced location: <ns>:<path>
        int colonIdx = normalized.indexOf(':');
        if (colonIdx > 0) {
            int firstSlash = normalized.indexOf('/');
            if (firstSlash < 0 || colonIdx < firstSlash) {
                ResourceLocation namespaced = tryBuildNamespaced(
                        normalized.substring(0, colonIdx),
                        normalized.substring(colonIdx + 1)
                );
                return namespaced != null
                        ? new ParsedPath(PathKind.RESOURCE_LOCATION, namespaced, rawPath)
                        : ParsedPath.EMPTY;
            }
        }

        // 3. Relative or root-implicit path without namespace
        ResourceLocation resolved = resolveUnnamespacedPath(normalized, scriptContext, resourceManager);
        return resolved != null
                ? new ParsedPath(PathKind.RESOURCE_LOCATION, resolved, rawPath)
                : ParsedPath.EMPTY;
    }

    /**
     * Convenience wrapper returning the parsed {@link ResourceLocation}, or {@code null}.
     */
    @Nullable
    public static ResourceLocation parseLocation(@Nullable String rawPath) {
        return parse(rawPath).location();
    }

    /**
     * Convenience wrapper returning the parsed {@link ResourceLocation} against {@code scriptContext}, or {@code null}.
     */
    @Nullable
    public static ResourceLocation parseLocation(@Nullable String rawPath, @Nullable ResourceLocation scriptContext) {
        return parse(rawPath, scriptContext).location();
    }

    /**
     * Convenience wrapper returning the parsed canonical string, or {@code null}.
     */
    @Nullable
    public static String parseString(@Nullable String rawPath) {
        return parse(rawPath).asString();
    }

    /**
     * Convenience wrapper returning the parsed canonical string against {@code scriptContext}, or {@code null}.
     */
    @Nullable
    public static String parseString(@Nullable String rawPath, @Nullable ResourceLocation scriptContext) {
        return parse(rawPath, scriptContext).asString();
    }

    /**
     * Attempts to resolve an existing file by trying the parsed path first, followed by appending
     * candidate file extensions (e.g. {@code .ogg}, {@code .png}, {@code .geo.json}) when omitted.
     */
    @Nullable
    public static ResourceLocation findExistingFile(
            @Nullable String rawPath,
            @Nullable ResourceLocation scriptContext,
            @Nullable ResourceManager resourceManager,
            String... candidateExtensions
    ) {
        if (rawPath == null || rawPath.isBlank() || looksLikeInlineBase64(rawPath.trim())) {
            return null;
        }
        String normalized = replace(rawPath.trim());
        ParsedPath direct = parse(normalized, scriptContext, resourceManager);
        if (direct.isValid() && resourceExists(resourceManager, direct.location())) {
            return direct.location();
        }
        if (candidateExtensions != null) {
            for (String ext : candidateExtensions) {
                if (ext == null || ext.isEmpty() || normalized.toLowerCase(Locale.ROOT).endsWith(ext)) {
                    continue;
                }
                ParsedPath extended = parse(normalized + ext, scriptContext, resourceManager);
                if (extended.isValid() && resourceExists(resourceManager, extended.location())) {
                    return extended.location();
                }
            }
        }
        return null;
    }

    /**
     * Returns {@code true} if {@code rawValue} looks like an inline Base64 data URI or Base64 asset header
     * rather than a resource path.
     */
    public static boolean looksLikeInlineBase64(@Nullable String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return false;
        }
        String trimmed = rawValue.trim();
        if (trimmed.regionMatches(true, 0, "data:", 0, 5) && trimmed.contains(";base64,")) {
            return true;
        }
        if (trimmed.startsWith("iVBORw0K") || trimmed.startsWith("/9j/")
                || trimmed.startsWith("T2dn") || trimmed.startsWith("SUQz")) {
            return true;
        }
        return !trimmed.contains("/")
                && !trimmed.contains("\\")
                && !trimmed.contains(":")
                && (trimmed.endsWith("=") || (trimmed.length() >= 48 && trimmed.contains("+")));
    }

    /**
     * Normalizes all registered asset path parameters inside every event block of {@code parsed}
     * against {@code scriptSource}.
     */
    public static void resolveEventBlockPaths(
            @Nullable ParsedHnsScript parsed,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        if (parsed == null || parsed.eventBlocks() == null || parsed.eventBlocks().isEmpty()) {
            return;
        }
        for (ScriptEventBlock block : parsed.eventBlocks().values()) {
            if (block != null && block.getStatements() != null) {
                resolveStatementList(block.getStatements(), scriptSource, resourceManager);
            }
        }
    }

    private static ParsedPath parseRawIgnoringContext(String clean) {
        String normalized = replace(clean);
        String stripped = stripLeadingSlashes(normalized);
        ResourceLocation pack = tryParsePackRootPath(stripped);
        if (pack != null) {
            return new ParsedPath(PathKind.RESOURCE_LOCATION, pack, clean);
        }
        int colonIdx = normalized.indexOf(':');
        if (colonIdx > 0) {
            ResourceLocation loc = tryBuildNamespaced(normalized.substring(0, colonIdx), normalized.substring(colonIdx + 1));
            if (loc != null) {
                return new ParsedPath(PathKind.RESOURCE_LOCATION, loc, clean);
            }
        }
        ResourceLocation direct = ResourceLocation.tryParse(normalized);
        return direct != null
                ? new ParsedPath(PathKind.RESOURCE_LOCATION, direct, clean)
                : ParsedPath.EMPTY;
    }

    @Nullable
    private static ResourceLocation tryParsePackRootPath(String normalized) {
        String remainder = null;
        if (normalized.startsWith("data/")) {
            remainder = normalized.substring("data/".length());
        } else if (normalized.startsWith("assets/")) {
            remainder = normalized.substring("assets/".length());
        }
        if (remainder == null) {
            return null;
        }
        int slashIdx = remainder.indexOf('/');
        if (slashIdx <= 0 || slashIdx == remainder.length() - 1) {
            return null;
        }
        String namespace = remainder.substring(0, slashIdx);
        String innerPath = remainder.substring(slashIdx + 1);
        return tryBuildNamespaced(namespace, innerPath);
    }

    @Nullable
    private static ResourceLocation tryBuildNamespaced(String rawNamespace, String rawSubPath) {
        String namespace = normalizeNamespace(rawNamespace);
        if (namespace.isEmpty()) {
            return null;
        }
        String cleanSub = stripLeadingSlashes(rawSubPath);
        if (cleanSub.startsWith("data/" + namespace + "/")) {
            cleanSub = cleanSub.substring(("data/" + namespace + "/").length());
        } else if (cleanSub.startsWith("assets/" + namespace + "/")) {
            cleanSub = cleanSub.substring(("assets/" + namespace + "/").length());
        }
        String collapsed = normalizePathSegments(cleanSub, true);
        if (collapsed == null || collapsed.isEmpty()) {
            return null;
        }
        return ResourceLocation.tryBuild(namespace, normalizeResourcePath(collapsed));
    }

    @Nullable
    private static ResourceLocation resolveUnnamespacedPath(
            String normalizedPath,
            @Nullable ResourceLocation scriptContext,
            @Nullable ResourceManager resourceManager
    ) {
        boolean explicitRelative = normalizedPath.startsWith("./") || normalizedPath.startsWith("../");
        String parentDir = extractParentDirectory(scriptContext);
        String contextNs = (scriptContext != null && !scriptContext.getNamespace().isBlank())
                ? normalizeNamespace(scriptContext.getNamespace())
                : normalizeNamespace(HnScriptMod.defaultNamespace());

        if (explicitRelative) {
            if (normalizedPath.startsWith("../") && parentDir.isEmpty()) {
                return null;
            }
            String combined = parentDir.isEmpty() ? normalizedPath : parentDir + "/" + normalizedPath;
            String collapsed = normalizePathSegments(combined, true);
            if (collapsed == null || collapsed.isEmpty()) {
                return null;
            }
            return ResourceLocation.tryBuild(contextNs, normalizeResourcePath(collapsed));
        }

        // Dotted identifiers without slashes or known asset extensions (e.g. "entity.blaze.shoot")
        // resolve as vanilla/default-root sound/registry IDs unless a sibling file matches.
        if (!normalizedPath.contains("/") && !hasKnownAssetExtension(normalizedPath) && normalizedPath.contains(".")) {
            if (scriptContext != null && !parentDir.isEmpty()) {
                String collapsedRelative = normalizePathSegments(parentDir + "/" + normalizedPath, true);
                ResourceLocation relLoc = collapsedRelative != null
                        ? ResourceLocation.tryBuild(contextNs, normalizeResourcePath(collapsedRelative))
                        : null;
                if (resourceExists(resourceManager, relLoc)) {
                    return relLoc;
                }
            }
            return ResourceLocation.tryParse(normalizeResourcePath(normalizedPath));
        }

        String rootCollapsed = normalizePathSegments(stripLeadingSlashes(normalizedPath), true);
        if (rootCollapsed == null || rootCollapsed.isEmpty()) {
            return null;
        }
        String cleanRootPath = normalizeResourcePath(rootCollapsed);

        if (scriptContext != null && !parentDir.isEmpty()) {
            String relCollapsed = normalizePathSegments(parentDir + "/" + rootCollapsed, true);
            ResourceLocation relCandidate = relCollapsed != null
                    ? ResourceLocation.tryBuild(contextNs, normalizeResourcePath(relCollapsed))
                    : null;
            ResourceLocation rootCandidate = ResourceLocation.tryBuild(contextNs, cleanRootPath);

            if (isStandardAssetRoot(cleanRootPath)) {
                if (resourceExists(resourceManager, relCandidate)) {
                    return relCandidate;
                }
                if (resourceExists(resourceManager, rootCandidate)) {
                    return rootCandidate;
                }
                if (resourceManager != null) {
                    ResourceLocation vanillaCandidate = ResourceLocation.tryBuild(ResourceLocation.DEFAULT_NAMESPACE, cleanRootPath);
                    if (resourceExists(resourceManager, vanillaCandidate)) {
                        return vanillaCandidate;
                    }
                }
                return rootCandidate != null ? rootCandidate : relCandidate;
            }

            if (relCandidate != null) {
                if (normalizedPath.contains("/")
                        && !resourceExists(resourceManager, relCandidate)
                        && resourceExists(resourceManager, rootCandidate)) {
                    return rootCandidate;
                }
                return relCandidate;
            }
            return rootCandidate;
        }

        // No directory context available
        if (scriptContext == null && !hasKnownAssetExtension(cleanRootPath) && !isStandardAssetRoot(cleanRootPath)) {
            ResourceLocation modCandidate = ResourceLocation.tryBuild(contextNs, cleanRootPath);
            if (resourceExists(resourceManager, modCandidate)) {
                return modCandidate;
            }
            return ResourceLocation.tryParse(cleanRootPath);
        }

        if (scriptContext == null) {
            ResourceLocation modCandidate = ResourceLocation.tryBuild(contextNs, cleanRootPath);
            if (resourceExists(resourceManager, modCandidate)) {
                return modCandidate;
            }
            ResourceLocation vanillaCandidate = ResourceLocation.tryBuild(ResourceLocation.DEFAULT_NAMESPACE, cleanRootPath);
            if (resourceManager != null && resourceExists(resourceManager, vanillaCandidate)) {
                return vanillaCandidate;
            }
            return modCandidate;
        }

        return ResourceLocation.tryBuild(contextNs, cleanRootPath);
    }

    private static boolean resourceExists(@Nullable ResourceManager rm, @Nullable ResourceLocation location) {
        if (location == null) {
            return false;
        }
        if (AssetLoader.INSTANCE.getSound(location) != null
                || AssetLoader.INSTANCE.getTexture(location) != null
                || AssetLoader.INSTANCE.getModel(location) != null) {
            return true;
        }
        byte[] bytes = ResourceHelper.readBytes(rm != null ? rm : CURRENT_RESOURCE_MANAGER.get(), location);
        return bytes != null && bytes.length > 0;
    }

    private static boolean hasKnownAssetExtension(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        for (String ext : STANDARD_ASSET_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStandardAssetRoot(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        for (String prefix : STANDARD_ROOT_DIRECTORIES) {
            if (lower.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String extractParentDirectory(@Nullable ResourceLocation scriptContext) {
        if (scriptContext == null) {
            return "";
        }
        String path = scriptContext.getPath().replace('\\', '/');
        int lastSlash = path.lastIndexOf('/');
        return lastSlash > 0 ? path.substring(0, lastSlash) : "";
    }

    /**
     * Collapses {@code .} and {@code ..} segments cleanly. When {@code rejectEscapingRoot} is true,
     * a {@code ..} that attempts to pop past the root directory returns {@code null}.
     */
    @Nullable
    public static String normalizePathSegments(@Nullable String rawPath, boolean rejectEscapingRoot) {
        if (rawPath == null) {
            return null;
        }
        String[] parts = rawPath.replace('\\', '/').split("/");
        Deque<String> stack = new ArrayDeque<>();
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                if (stack.isEmpty()) {
                    if (rejectEscapingRoot) {
                        return null;
                    }
                    continue;
                }
                stack.removeLast();
            } else {
                stack.addLast(part);
            }
        }
        return String.join("/", stack);
    }

    private static String stripLeadingSlashes(String value) {
        int start = 0;
        while (start < value.length() && value.charAt(start) == '/') {
            start++;
        }
        return start == 0 ? value : value.substring(start);
    }

    private static String stripActionNamespace(String actionName) {
        int colon = actionName.lastIndexOf(':');
        return colon >= 0 ? actionName.substring(colon + 1) : actionName;
    }

    private static String normalizeNamespace(@Nullable String rawNamespace) {
        if (rawNamespace == null) {
            return "";
        }
        return rawNamespace.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }

    private static String normalizeResourcePath(String rawPath) {
        return rawPath.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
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
            resolveStatement(stmt, scriptSource, resourceManager);
        }
    }

    private static void resolveStatement(
            @Nullable ScriptStatement statement,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        switch (statement) {
            case null -> {
                return;
            }
            case ScriptStatement.ActionStatement action -> {
                resolveActionParameters(action, scriptSource, resourceManager);
                return;
            }
            case ScriptStatement.BlockStatement(List<ScriptStatement> statements) ->
                    resolveStatementList(statements, scriptSource, resourceManager);
            case ScriptStatement.TargetScopeStatement targetScope ->
                    resolveStatementList(targetScope.statements(), scriptSource, resourceManager);
            case ScriptStatement.SpatialScopeStatement spatialScope ->
                    resolveStatementList(spatialScope.statements(), scriptSource, resourceManager);
            case ScriptStatement.AfterTicksStatement delayed ->
                    resolveStatementList(delayed.statements(), scriptSource, resourceManager);
            case ScriptStatement.IfStatement cond -> {
                resolveStatementList(cond.thenBranch(), scriptSource, resourceManager);
                if (cond.elseIfBranches() != null) {
                    for (ScriptStatement.ElseIfBranch branch : cond.elseIfBranches()) {
                        resolveStatementList(branch.statements(), scriptSource, resourceManager);
                    }
                }
                resolveStatementList(cond.elseBranch(), scriptSource, resourceManager);
            }
            case ScriptStatement.SwitchStatement sw -> {
                if (sw.cases() != null) {
                    for (ScriptStatement.SwitchCase arm : sw.cases()) {
                        resolveStatementList(arm.statements(), scriptSource, resourceManager);
                    }
                }
                resolveStatementList(sw.defaultBranch(), scriptSource, resourceManager);
            }
            case ScriptStatement.SrsStatement srs -> {
                resolveStatementList(srs.repeatBlock(), scriptSource, resourceManager);
                resolveStatementList(srs.onEveryInteraction(), scriptSource, resourceManager);
            }
            default -> {
            }
        }
    }

    private static void resolveActionParameters(
            ScriptStatement.ActionStatement action,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        Map<String, ScriptExpression> params = action.parameters();
        if (params == null || params.isEmpty()) {
            return;
        }
        String actionName = action.actionName() != null ? stripActionNamespace(action.actionName()) : "";
        Set<String> registeredKeys = ACTION_PATH_KEYS.get(actionName);

        boolean changed = false;
        Map<String, ScriptExpression> updated = new LinkedHashMap<>(params);
        for (Map.Entry<String, ScriptExpression> entry : params.entrySet()) {
            String paramKey = entry.getKey();
            ScriptExpression expr = entry.getValue();

            ActionPathResolver customResolver = ACTION_KEY_RESOLVERS.get(actionName + "." + paramKey);
            if (customResolver == null) {
                customResolver = ACTION_KEY_RESOLVERS.get(paramKey);
            }

            if (NESTED_EXPRESSION_PARAM_KEYS.contains(paramKey)) {
                ActionPathResolver leafResolver = customResolver != null
                        ? customResolver
                        : FancyPathParser::parseString;
                ScriptExpression resolvedExpr = resolveNestedExpression(expr, scriptSource, resourceManager, leafResolver);
                if (resolvedExpr != null && resolvedExpr != expr) {
                    updated.put(paramKey, resolvedExpr);
                    changed = true;
                }
            } else if (customResolver != null || (registeredKeys != null && registeredKeys.contains(paramKey))) {
                ActionPathResolver leafResolver = customResolver != null
                        ? customResolver
                        : FancyPathParser::parseString;
                if (expr instanceof ScriptExpression.LiteralExpression(Object value)
                        && value instanceof String rawVal && !rawVal.isBlank()) {
                    String resolved = leafResolver.resolve(rawVal, scriptSource, resourceManager);
                    if (resolved != null && !resolved.equals(rawVal)) {
                        updated.put(paramKey, new ScriptExpression.LiteralExpression(resolved));
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            action.replaceParameters(updated);
        }
    }

    @Nullable
    private static String parseString(
            String rawValue,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager
    ) {
        return parse(rawValue, scriptSource, resourceManager).asString();
    }

    @Nullable
    private static ScriptExpression resolveNestedExpression(
            @Nullable ScriptExpression expr,
            @Nullable ResourceLocation scriptSource,
            @Nullable ResourceManager resourceManager,
            ActionPathResolver leafResolver
    ) {
        switch (expr) {
            case null -> {
                return null;
            }
            case ScriptExpression.LiteralExpression(Object value) -> {
                if (value instanceof String rawVal && !rawVal.isBlank()) {
                    String resolved = leafResolver.resolve(rawVal, scriptSource, resourceManager);
                    if (resolved != null && !resolved.equals(rawVal)) {
                        return new ScriptExpression.LiteralExpression(resolved);
                    }
                }
                return expr;
            }
            case ScriptExpression.ArrayExpression(List<ScriptExpression> elements) -> {
                boolean changed = false;
                List<ScriptExpression> updated = new ArrayList<>(elements.size());
                for (ScriptExpression elem : elements) {
                    ScriptExpression resolved = resolveNestedExpression(elem, scriptSource, resourceManager, leafResolver);
                    if (resolved != elem) {
                        changed = true;
                    }
                    updated.add(resolved != null ? resolved : elem);
                }
                return changed ? new ScriptExpression.ArrayExpression(updated) : expr;
            }
            case ScriptExpression.ObjectExpression(Map<String, ScriptExpression> entries) -> {
                boolean changed = false;
                Map<String, ScriptExpression> updated = new LinkedHashMap<>(entries.size());
                for (Map.Entry<String, ScriptExpression> entry : entries.entrySet()) {
                    String key = entry.getKey();
                    ScriptExpression val = entry.getValue();
                    ScriptExpression resolvedVal = NUMERIC_SOUND_SKIP_KEYS.contains(key)
                            ? val
                            : resolveNestedExpression(val, scriptSource, resourceManager, leafResolver);
                    if (resolvedVal != val) {
                        changed = true;
                    }
                    updated.put(key, resolvedVal != null ? resolvedVal : val);
                }
                return changed ? new ScriptExpression.ObjectExpression(updated) : expr;
            }
            default -> {
            }
        }
        return expr;
    }

    private static String replace(String value) {
        return value.replace('\\', '/');
    }

}
