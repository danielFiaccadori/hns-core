package net.dndats.hnscript.scripting.events;

import net.dndats.hnscript.api.HnsBootstrapManager;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Host-agnostic central registry catalog for HnScript event domains, supported lifecycle phases,
 * execution sides, and extensible parameter schemas. Host mods register their domains during bootstrap.
 */
public final class ScriptEventRegistry {

    private static final Map<String, EventDomain> REGISTRY = new ConcurrentHashMap<>();

    private ScriptEventRegistry() {
    }

    /**
     * Registers or returns an existing script event domain into the catalog.
     *
     * @param name The domain name.
     * @return The {@link EventDomain} instance for fluent configuration.
     */
    public static EventDomain register(String name) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Domain name cannot be null or empty");
        }
        return REGISTRY.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new EventDomain(name));
    }

    /**
     * Resolves a registered domain by its case-insensitive name.
     */
    public static EventDomain getDomain(String name) {
        HnsBootstrapManager.ensureBootstrapped();
        if (name == null) {
            return null;
        }
        return REGISTRY.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Retrieves an unmodifiable collection of all registered domains.
     */
    public static Collection<EventDomain> getAllDomains() {
        HnsBootstrapManager.ensureBootstrapped();
        return Collections.unmodifiableCollection(REGISTRY.values());
    }
}
