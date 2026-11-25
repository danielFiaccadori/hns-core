package net.dndats.hnscript.scripting.registry;

import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Central extensible registry for all HnScript datapack script domains, pre-populating core
 * generic engine domains ({@code event_emitter}) and allowing host mods to register custom schemas.
 */
public final class ScriptDomainRegistry {

    private static final Map<String, ScriptDomainDescriptor> BY_ROOT_TYPE = new ConcurrentHashMap<>();
    private static final Map<String, String> ALIAS_TO_CANONICAL = new ConcurrentHashMap<>();

    static {
        register(new ScriptDomainDescriptor(
                "event_emitter",
                ScriptSyncHelper.CATEGORY_EVENT_EMITTERS,
                Set.of("event_emitter", "event_emitters", "emitter", "emitters", "global_emitter"),
                ScriptEventCapability.COMBAT_AND_VISUAL,
                () -> EventEmitterLoader.INSTANCE,
                ScriptSyncHelper::applyEventEmitters,
                1000
        ));
    }

    private ScriptDomainRegistry() {
    }

    /**
     * Registers or replaces a {@link ScriptDomainDescriptor} and indexes all of its root keyword aliases.
     */
    public static synchronized void register(ScriptDomainDescriptor descriptor) {
        if (descriptor == null || descriptor.canonicalRootType() == null || descriptor.canonicalRootType().isBlank()) {
            return;
        }
        BY_ROOT_TYPE.put(descriptor.canonicalRootType(), descriptor);
        for (String alias : descriptor.rootAliases()) {
            ALIAS_TO_CANONICAL.put(alias.toLowerCase(Locale.ROOT), descriptor.canonicalRootType());
        }
    }

    @Nullable
    public static String canonicalizeRootType(@Nullable String rawType) {
        HnsBootstrapManager.ensureBootstrapped();
        if (rawType == null) {
            return null;
        }
        return ALIAS_TO_CANONICAL.get(rawType.toLowerCase(Locale.ROOT));
    }

    public static ScriptEventCapability getCapability(@Nullable String canonicalRootType) {
        HnsBootstrapManager.ensureBootstrapped();
        if (canonicalRootType == null) {
            return ScriptEventCapability.COMBAT_AND_VISUAL;
        }
        ScriptDomainDescriptor descriptor = BY_ROOT_TYPE.get(canonicalRootType);
        return descriptor != null ? descriptor.capability() : ScriptEventCapability.COMBAT_AND_VISUAL;
    }

    public static List<ScriptDomainDescriptor> getAllDescriptors() {
        HnsBootstrapManager.ensureBootstrapped();
        List<ScriptDomainDescriptor> ordered = new ArrayList<>(BY_ROOT_TYPE.values());
        ordered.sort(Comparator.comparingInt(ScriptDomainDescriptor::syncOrder)
                .thenComparing(ScriptDomainDescriptor::canonicalRootType));
        return Collections.unmodifiableList(ordered);
    }

    @Nullable
    public static ScriptDomainDescriptor getByRootType(@Nullable String canonicalRootType) {
        HnsBootstrapManager.ensureBootstrapped();
        if (canonicalRootType == null) {
            return null;
        }
        return BY_ROOT_TYPE.get(canonicalRootType);
    }

    public static String formatSupportedRootTypes() {
        return getAllDescriptors().stream()
                .map(ScriptDomainDescriptor::canonicalRootType)
                .collect(Collectors.joining(", "));
    }
}
