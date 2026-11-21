package net.dndats.hackersandslashers.scripting.registry;

import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Declarative descriptor unifying root type aliases, event capabilities, datapack reload listeners,
 * and multiplayer sync dispatch for a single HnScript domain.
 *
 * @param canonicalRootType Canonical HnScript root block keyword (e.g., {@code "ability"}, {@code "weapon_vfx"}).
 * @param syncCategory      Identifier used in {@link ScriptSyncHelper.SyncBundle#categories}.
 * @param rootAliases       Lowercase root block keywords accepted by {@code HnsExtensionParser}.
 * @param capability        Event/action security badge enforced during script compilation.
 * @param loaderSupplier    Lazy supplier resolving the domain's reload listener singleton.
 * @param syncApplier       Consumer reconstructing domain definitions from synced client payloads.
 */
public record ScriptDomainDescriptor(
        String canonicalRootType,
        String syncCategory,
        Set<String> rootAliases,
        ScriptEventCapability capability,
        Supplier<HnsScriptReloadListener> loaderSupplier,
        Consumer<ScriptSyncHelper.CategorySyncData> syncApplier
) {
    /**
     * Resolves this domain's {@link HnsScriptReloadListener} instance.
     *
     * @return The domain reload listener.
     */
    public HnsScriptReloadListener loader() {
        return this.loaderSupplier.get();
    }

    /**
     * Applies a synchronized {@link ScriptSyncHelper.CategorySyncData} payload to this domain's client registry.
     *
     * @param data Synced script sources for this category.
     */
    public void applySyncData(ScriptSyncHelper.CategorySyncData data) {
        this.syncApplier.accept(data);
    }
}

