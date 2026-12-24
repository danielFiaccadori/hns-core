package net.dndats.hnscript.scripting.registry;

import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;

import java.util.function.Consumer;
import java.util.function.Supplier;

public record ScriptDomainDescriptor(
        String canonicalRootType,
        String syncCategory,
        ScriptEventCapability capability,
        Supplier<HnsScriptReloadListener> loaderSupplier,
        Consumer<ScriptSyncHelper.CategorySyncData> syncApplier,
        int syncOrder
) {

    public static final int DEFAULT_SYNC_ORDER = 50;

    public ScriptDomainDescriptor(
            String canonicalRootType,
            String syncCategory,
            ScriptEventCapability capability,
            Supplier<HnsScriptReloadListener> loaderSupplier,
            Consumer<ScriptSyncHelper.CategorySyncData> syncApplier
    ) {
        this(canonicalRootType, syncCategory, capability, loaderSupplier, syncApplier, DEFAULT_SYNC_ORDER);
    }

    public HnsScriptReloadListener loader() {
        return this.loaderSupplier.get();
    }

    public void applySyncData(ScriptSyncHelper.CategorySyncData data) {
        this.syncApplier.accept(data);
    }
}
