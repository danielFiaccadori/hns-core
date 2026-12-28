package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.api.resources.ResourceHudStyle;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatResourceRegistry {

    private static final Map<ResourceLocation, ICombatResourceProvider> PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<String, ResourceLocation> ALIAS_INDEX = new ConcurrentHashMap<>();

    static {
        VanillaResourceProviders.registerAll();
    }

    private CombatResourceRegistry() {
    }

    public static synchronized void registerProvider(@Nullable ICombatResourceProvider provider) {
        if (provider == null || provider.getId() == null) {
            return;
        }
        PROVIDERS.put(provider.getId(), provider);
        rebuildAliases();
    }

    public static synchronized void unregisterProvider(@Nullable ResourceLocation id) {
        if (id == null) {
            return;
        }
        PROVIDERS.remove(id);
        rebuildAliases();
    }

    public static Map<ResourceLocation, ICombatResourceProvider> getAllProviders() {
        return Collections.unmodifiableMap(new HashMap<>(PROVIDERS));
    }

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
        return (loc != null && PROVIDERS.containsKey(loc)) ? loc : null;
    }

    @Nullable
    public static ICombatResourceProvider resolveProvider(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        ICombatResourceProvider provider = PROVIDERS.get(id);
        return (provider != null && provider.isEnabled()) ? provider : null;
    }

    @Nullable
    public static ICombatResourceProvider resolveFirstAvailable(@Nullable String resourceExpr) {
        if (resourceExpr == null || resourceExpr.isBlank()) {
            return null;
        }
        String[] parts = resourceExpr.split("\\|");
        for (String part : parts) {
            ICombatResourceProvider provider = resolveProvider(resolveResourceId(part));
            if (provider != null) {
                return provider;
            }
        }
        return null;
    }

    public static boolean hasAvailableResource(@Nullable String idOrChain) {
        return resolveFirstAvailable(idOrChain) != null;
    }

    public static boolean isResourceActive(@Nullable ResourceLocation id) {
        return resolveProvider(id) != null;
    }

    public static List<ICombatResourceProvider> getVisibleHudResources() {
        List<ICombatResourceProvider> entries = new ArrayList<>();
        for (ICombatResourceProvider provider : PROVIDERS.values()) {
            if (provider.isEnabled() && provider.getHudStyle() != ResourceHudStyle.NONE) {
                entries.add(provider);
            }
        }
        entries.sort(Comparator
                .comparing((ICombatResourceProvider p) -> !VanillaResourceProviders.ENERGY_ID.equals(p.getId()))
                .thenComparing(p -> p.getId() != null ? p.getId().toString() : ""));
        return entries;
    }

    private static void rebuildAliases() {
        Map<String, ResourceLocation> nextAliases = new HashMap<>();
        for (Map.Entry<ResourceLocation, ICombatResourceProvider> entry : PROVIDERS.entrySet()) {
            ResourceLocation id = entry.getKey();
            ICombatResourceProvider provider = entry.getValue();
            indexAlias(nextAliases, id.toString(), id);
            indexAlias(nextAliases, id.getPath(), id);
            for (String alias : provider.getAliases()) {
                indexAlias(nextAliases, alias, id);
            }
        }
        ALIAS_INDEX.keySet().retainAll(nextAliases.keySet());
        ALIAS_INDEX.putAll(nextAliases);
    }

    private static void indexAlias(Map<String, ResourceLocation> index, @Nullable String alias, ResourceLocation id) {
        if (alias != null && !alias.isBlank()) {
            index.putIfAbsent(alias.trim().toLowerCase(Locale.ROOT), id);
        }
    }
}
