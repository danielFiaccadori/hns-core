package net.dndats.hnscript.scripting.registry;

import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Declarative descriptor unifying root type aliases, event capabilities, datapack reload listeners,
 * sync ordering priority, and multiplayer sync dispatch for a single HnScript domain.
 *
 * @param canonicalRootType Canonical HnScript root block keyword (e.g., {@code "library"}, {@code "ability"}).
 * @param syncCategory      Identifier used in {@link ScriptSyncHelper.SyncBundle#categories}.
 * @param rootAliases       Lowercase root block keywords accepted by {@code HnsExtensionParser}.
 * @param capability        Event/action security badge enforced during script compilation.
 * @param loaderSupplier    Lazy supplier resolving the domain's reload listener singleton.
 * @param syncApplier       Consumer reconstructing domain definitions from synced client payloads.
 * @param syncOrder         Deterministic ascending sort weight for reload and multiplayer sync order.
 */
public record ScriptDomainDescriptor(
        String canonicalRootType,
        String syncCategory,
        Set<String> rootAliases,
        ScriptEventCapability capability,
        Supplier<HnsScriptReloadListener> loaderSupplier,
        Consumer<ScriptSyncHelper.CategorySyncData> syncApplier,
        int syncOrder
) {

    public static final int DEFAULT_SYNC_ORDER = 50;

    public ScriptDomainDescriptor(
            String canonicalRootType,
            String syncCategory,
            Set<String> rootAliases,
            ScriptEventCapability capability,
            Supplier<HnsScriptReloadListener> loaderSupplier,
            Consumer<ScriptSyncHelper.CategorySyncData> syncApplier
    ) {
        this(canonicalRootType, syncCategory, rootAliases, capability, loaderSupplier, syncApplier, DEFAULT_SYNC_ORDER);
    }

    public HnsScriptReloadListener loader() {
        return this.loaderSupplier.get();
    }

    public void applySyncData(ScriptSyncHelper.CategorySyncData data) {
        this.syncApplier.accept(data);
    }
}
