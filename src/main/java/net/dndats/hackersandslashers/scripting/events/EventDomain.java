package net.dndats.hackersandslashers.scripting.events;

import net.dndats.hackersandslashers.scripting.events.EventPhase;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Represents a registered combat domain in the event system.
 */
public class EventDomain {

    private final String name;
    private final Set<EventPhase> supportedPhases;
    private final Map<String, EventPhase> aliases;

    public EventDomain(String name) {
        this.name = name;
        this.supportedPhases = EnumSet.noneOf(EventPhase.class);
        this.aliases = new HashMap<>();
    }

    /**
     * Declares the phases supported by this domain.
     *
     * @param phases Varargs of supported EventPhases.
     * @return This domain instance for chaining.
     */
    public EventDomain supports(EventPhase... phases) {
        Collections.addAll(this.supportedPhases, phases);
        return this;
    }

    /**
     * Registers a custom alias pointing to a specific phase of this domain.
     *
     * @param alias The alias string (e.g. "onCharging").
     * @param phase The target phase for this alias.
     * @return This domain instance for chaining.
     */
    public EventDomain alias(String alias, EventPhase phase) {
        if (alias != null && phase != null) {
            this.aliases.put(alias.toLowerCase(), phase);
        }
        return this;
    }

    /**
     * Checks if this domain supports the given phase.
     *
     * @param phase The phase to test.
     * @return True if supported, false otherwise.
     */
    public boolean isSupported(EventPhase phase) {
        return this.supportedPhases.isEmpty() || this.supportedPhases.contains(phase);
    }

    /**
     * Resolves an alias registered directly under this domain.
     *
     * @param alias The raw alias string.
     * @return The mapped EventPhase, or null if not registered.
     */
    public EventPhase getAliasPhase(String alias) {
        if (alias == null) return null;
        return this.aliases.get(alias.toLowerCase());
    }

    public String getName() {
        return name;
    }

    public Set<EventPhase> getSupportedPhases() {
        return Collections.unmodifiableSet(supportedPhases);
    }

    public Map<String, EventPhase> getAliases() {
        return Collections.unmodifiableMap(aliases);
    }
}
