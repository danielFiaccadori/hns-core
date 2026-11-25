package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry managing polymorphic combat resources across built-in providers,
 * annotated {@code @HnsResource} addons, typed addons, and datapack {@code resource { ... }} files
 * (including global {@code redirectTo} conversion rules).
 */
public final class CombatResourceRegistry {

    /**
     * Resolved execution target after following any active {@code redirectTo} chain.
     *
     * @param provider Effective destination {@link ICombatResourceProvider}.
     * @param scale    Cumulative conversion multiplier from source units to destination units.
     * @param redirected {@code true} if at least one redirect hop was followed.
     */
    public record ResolvedTarget(ICombatResourceProvider provider, double scale, boolean redirected) {
    }

    private static final int MAX_REDIRECT_DEPTH = 8;

    private static final Map<ResourceLocation, ICombatResourceProvider> NATIVE_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, CombatResourceDefinition> DATAPACK_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ICombatResourceProvider> EFFECTIVE_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<String, ResourceLocation> ALIAS_INDEX = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ResourceRedirectRule> REDIRECT_RULES = new ConcurrentHashMap<>();

    static {
        VanillaResourceProviders.registerAll();
    }

    private CombatResourceRegistry() {
    }

    /**
     * Registers a native or external mod {@link ICombatResourceProvider} preserved across datapack reloads.
     *
     * @param provider Resource provider implementation.
     */
    public static synchronized void registerNativeProvider(@Nullable ICombatResourceProvider provider) {
        if (provider == null || provider.getId() == null) {
            return;
        }
        NATIVE_PROVIDERS.put(provider.getId(), provider);
        rebuildEffectiveState();
    }

    /**
     * Unregisters a native/IMC provider by ID (primarily intended for test isolation).
     */
    public static synchronized void unregisterNativeProvider(@Nullable ResourceLocation id) {
        if (id == null) {
            return;
        }
        NATIVE_PROVIDERS.remove(id);
        rebuildEffectiveState();
    }

    /**
     * Replaces all datapack {@link CombatResourceDefinition} entries and rebuilds providers,
     * aliases, and redirect rules while preserving native providers.
     */
    public static synchronized void replaceDatapackDefinitions(@Nullable Map<ResourceLocation, CombatResourceDefinition> definitions) {
        DATAPACK_DEFINITIONS.clear();
        if (definitions != null) {
            DATAPACK_DEFINITIONS.putAll(definitions);
        }
        rebuildEffectiveState();
    }

    @Nullable
    public static CombatResourceDefinition getDatapackDefinition(@Nullable ResourceLocation id) {
        return id != null ? DATAPACK_DEFINITIONS.get(id) : null;
    }

    public static Collection<DataDrivenResourceProvider> getDataDrivenProviders() {
        List<DataDrivenResourceProvider> list = new ArrayList<>();
        for (ICombatResourceProvider provider : EFFECTIVE_PROVIDERS.values()) {
            if (provider instanceof DataDrivenResourceProvider dataProvider) {
                list.add(dataProvider);
            }
        }
        return list;
    }

    public static Map<ResourceLocation, ICombatResourceProvider> getAllProviders() {
        return Collections.unmodifiableMap(new HashMap<>(EFFECTIVE_PROVIDERS));
    }

    /**
     * Resolves a single resource ID or alias to its registered {@link ResourceLocation}, or {@code null}.
     */
    @Nullable
    public static ResourceLocation resolveResourceId(@Nullable String idOrAlias) {
        if (idOrAlias == null || idOrAlias.isBlank()) {
            return null;
        }
        String clean = idOrAlias.trim();
        ResourceLocation exactAlias = ALIAS_INDEX.get(clean.toLowerCase(Locale.ROOT));
        if (exactAlias != null) {
            return exactAlias;
        }
        String normalized = clean.contains(":") ? clean : HackersAndSlashers.MODID + ":" + clean.toLowerCase(Locale.ROOT);
        ResourceLocation loc = ResourceLocation.tryParse(normalized);
        if (loc != null && EFFECTIVE_PROVIDERS.containsKey(loc)) {
            return loc;
        }
        return null;
    }

    /**
     * Resolves the first enabled/available resource candidate in a {@code "|"} chain.
     */
    @Nullable
    public static ResolvedTarget resolveFirstAvailable(@Nullable String resourceExpr) {
        if (resourceExpr == null || resourceExpr.isBlank()) {
            return null;
        }
        String[] parts = resourceExpr.split("\\|");
        for (String part : parts) {
            ResourceLocation id = resolveResourceId(part);
            if (id == null) {
                continue;
            }
            ResolvedTarget target = resolveTarget(id);
            if (target != null && target.provider().isEnabled()) {
                return target;
            }
        }
        return null;
    }

    /**
     * Resolves a resource ID into its effective {@link ICombatResourceProvider} after following active
     * {@code redirectTo} rules (ignoring inactive or missing redirect targets cleanly).
     */
    @Nullable
    public static ResolvedTarget resolveTarget(@Nullable ResourceLocation sourceId) {
        if (sourceId == null) {
            return null;
        }
        ICombatResourceProvider current = EFFECTIVE_PROVIDERS.get(sourceId);
        if (current == null || !current.isEnabled()) {
            return null;
        }

        double cumulativeScale = 1.0;
        boolean redirected = false;
        Set<ResourceLocation> visited = new HashSet<>();
        ResourceLocation cursor = sourceId;

        for (int depth = 0; depth < MAX_REDIRECT_DEPTH; depth++) {
            visited.add(cursor);
            ResourceRedirectRule rule = REDIRECT_RULES.get(cursor);
            if (rule == null || rule.targetId() == null || visited.contains(rule.targetId())) {
                break;
            }
            ICombatResourceProvider nextProvider = EFFECTIVE_PROVIDERS.get(rule.targetId());
            if (nextProvider == null || !nextProvider.isEnabled()) {
                // Target mod/resource not active -> keep functioning cleanly on current source!
                break;
            }
            cumulativeScale *= rule.conversionScale();
            cursor = rule.targetId();
            current = nextProvider;
            redirected = true;
        }

        return new ResolvedTarget(current, cumulativeScale, redirected);
    }

    /**
     * Checks whether at least one candidate in {@code idOrChain} resolves to an active resource.
     */
    public static boolean hasAvailableResource(@Nullable String idOrChain) {
        return resolveFirstAvailable(idOrChain) != null;
    }

    /**
     * Returns {@code true} if the specified resource exists and is enabled.
     */
    public static boolean isResourceActive(@Nullable ResourceLocation id) {
        return resolveTarget(id) != null;
    }

    /**
     * Indicates whether the source resource's default HUD overlay should be suppressed because
     * an active redirect rule specifies {@code hideDefaultHud = true}.
     */
    public static boolean isDefaultHudHidden(@Nullable ResourceLocation sourceId) {
        if (sourceId == null) {
            return false;
        }
        ResourceRedirectRule rule = REDIRECT_RULES.get(sourceId);
        if (rule == null || !rule.hideDefaultHud()) {
            return false;
        }
        ICombatResourceProvider target = EFFECTIVE_PROVIDERS.get(rule.targetId());
        return target != null && target.isEnabled();
    }

    /**
     * Descriptor linking an active resource ID to its declarative {@link ResourceHudConfig}.
     */
    public record HudResourceEntry(ResourceLocation id, ResourceHudConfig hudConfig) {
    }

    /**
     * Collects all active resources that declare a visible HUD bar ({@link ResourceHudType#BAR} or
     * {@link ResourceHudType#PILLS}) and are not hidden by {@code hideDefaultHud}, sorted by {@code order} ascending.
     */
    public static List<HudResourceEntry> getVisibleHudEntries() {
        List<HudResourceEntry> entries = new ArrayList<>();

        for (Map.Entry<ResourceLocation, ICombatResourceProvider> entry : EFFECTIVE_PROVIDERS.entrySet()) {
            ResourceLocation id = entry.getKey();
            ICombatResourceProvider provider = entry.getValue();
            if (!provider.isEnabled() || isDefaultHudHidden(id)) {
                continue;
            }
            CombatResourceDefinition def = DATAPACK_DEFINITIONS.get(id);
            ResourceHudConfig hudCfg;
            if (def != null) {
                hudCfg = def.getHudSpec();
            } else if (VanillaResourceProviders.ENERGY_ID.equals(id)) {
                hudCfg = ResourceHudConfig.defaultEnergy();
            } else {
                continue;
            }
            if (hudCfg.type() == ResourceHudType.NONE) {
                continue;
            }
            entries.add(new HudResourceEntry(id, hudCfg));
        }

        entries.sort(Comparator.comparingInt((HudResourceEntry e) -> e.hudConfig().order())
                .thenComparing(e -> e.id().toString()));
        return entries;
    }

    private static synchronized void rebuildEffectiveState() {
        Map<ResourceLocation, ICombatResourceProvider> nextProviders = new HashMap<>(NATIVE_PROVIDERS);
        Map<ResourceLocation, ResourceRedirectRule> nextRules = new HashMap<>();

        for (Map.Entry<ResourceLocation, CombatResourceDefinition> entry : DATAPACK_DEFINITIONS.entrySet()) {
            ResourceLocation id = entry.getKey();
            CombatResourceDefinition def = entry.getValue();
            if (!nextProviders.containsKey(id)) {
                nextProviders.put(id, new DataDrivenResourceProvider(id, def));
            }
            if (def.getRedirectTo() != null && !def.getRedirectTo().isBlank()) {
                ResourceLocation targetLoc = CombatResourceDefinition.resolveResourceLocation(
                        def.getRedirectTo(), id.getNamespace()
                );
                nextRules.put(id, new ResourceRedirectRule(
                        id, targetLoc, def.getConversionScale(), def.isHideDefaultHud()
                ));
            }
        }

        Map<String, ResourceLocation> nextAliases = new HashMap<>();
        for (Map.Entry<ResourceLocation, ICombatResourceProvider> entry : nextProviders.entrySet()) {
            ResourceLocation id = entry.getKey();
            ICombatResourceProvider provider = entry.getValue();
            indexAlias(nextAliases, id.toString(), id);
            indexAlias(nextAliases, id.getPath(), id);
            for (String alias : provider.getAliases()) {
                indexAlias(nextAliases, alias, id);
            }
        }

        replaceMap(EFFECTIVE_PROVIDERS, nextProviders);
        replaceMap(ALIAS_INDEX, nextAliases);
        replaceMap(REDIRECT_RULES, nextRules);
    }

    private static void indexAlias(Map<String, ResourceLocation> index, @Nullable String alias, ResourceLocation id) {
        if (alias != null && !alias.isBlank()) {
            index.putIfAbsent(alias.trim().toLowerCase(Locale.ROOT), id);
        }
    }

    private static <K, V> void replaceMap(Map<K, V> target, Map<K, V> next) {
        target.keySet().retainAll(next.keySet());
        target.putAll(next);
    }
}
