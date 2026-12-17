package net.dndats.hnscript.scripting.events;

import net.dndats.hnscript.api.HnsBootstrapManager;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ScriptEventRegistry {

    public record ResolvedEventTrigger(EventDomain domain, EventPhase phase) {
    }

    private static final Map<String, EventDomain> REGISTRY = new ConcurrentHashMap<>();

    private ScriptEventRegistry() {
    }

    public static EventDomain register(String name) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Domain name cannot be null or empty");
        }
        return REGISTRY.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new EventDomain(name));
    }

    public static EventDomain getDomain(String name) {
        HnsBootstrapManager.ensureBootstrapped();
        if (name == null) {
            return null;
        }
        return REGISTRY.get(name.toLowerCase(Locale.ROOT));
    }

    @Nullable
    public static ResolvedEventTrigger resolveByAlias(@Nullable String alias) {
        HnsBootstrapManager.ensureBootstrapped();
        if (alias == null || alias.isBlank()) {
            return null;
        }
        String trimmed = alias.trim();
        for (EventDomain domain : REGISTRY.values()) {
            EventPhase phase = domain.getAliasPhase(trimmed);
            if (phase != null) {
                return new ResolvedEventTrigger(domain, phase);
            }
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        EventDomain directDomain = REGISTRY.get(lower);
        if (directDomain != null) {
            Set<EventPhase> phases = directDomain.getSupportedPhases();
            if (phases.size() == 1) {
                return new ResolvedEventTrigger(directDomain, phases.iterator().next());
            }
            if (phases.isEmpty() || directDomain.isSupported(EventPhase.INSTANT)) {
                return new ResolvedEventTrigger(directDomain, EventPhase.INSTANT);
            }
        }
        return null;
    }

    public static Collection<EventDomain> getAllDomains() {
        HnsBootstrapManager.ensureBootstrapped();
        return Collections.unmodifiableCollection(REGISTRY.values());
    }
}
