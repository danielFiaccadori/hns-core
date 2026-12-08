package net.dndats.hnscript.scripting.events;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Represents a registered combat domain in the event system, along with its supported
 * phases, aliases, execution side, default subject, and extensible parameter schema.
 */
public class EventDomain {

    private final String name;
    private final Set<EventPhase> supportedPhases;
    private final Map<String, EventPhase> aliases;
    private final Map<String, EventPhase> displayAliases;
    private final Map<String, EventParameterSpec> sharedParameters;
    private final Map<EventPhase, Map<String, EventParameterSpec>> phaseParameters;
    private final Map<EventPhase, String> phaseDefaultSubjects;
    private final Map<EventPhase, ExecutionSide> phaseExecutionSides;
    private ExecutionSide executionSide = ExecutionSide.SERVER;
    private boolean visualEvent = false;
    private String defaultSubject = "player";

    public EventDomain(String name) {
        this.name = name;
        this.supportedPhases = EnumSet.noneOf(EventPhase.class);
        this.aliases = new HashMap<>();
        this.displayAliases = new LinkedHashMap<>();
        this.sharedParameters = new LinkedHashMap<>();
        this.phaseParameters = new EnumMap<>(EventPhase.class);
        this.phaseDefaultSubjects = new EnumMap<>(EventPhase.class);
        this.phaseExecutionSides = new EnumMap<>(EventPhase.class);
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
            this.displayAliases.put(alias, phase);
        }
        return this;
    }

    /**
     * Declares the primary runtime side on which this domain's events execute.
     *
     * @param side Execution side ({@link ExecutionSide}).
     * @return This domain instance for chaining.
     */
    public EventDomain side(ExecutionSide side) {
        if (side != null) {
            this.executionSide = side;
        }
        return this;
    }

    /**
     * Marks this domain as a visual-oriented event permitted inside {@link ScriptEventCapability#CLIENT_SIDE}
     * definitions such as weapon trails.
     */
    public EventDomain visualEvent() {
        this.visualEvent = true;
        return this;
    }

    public boolean isVisualEvent() {
        return this.visualEvent;
    }

    /**
     * Overrides the runtime execution side for a specific phase within this domain.
     *
     * @param phase Target lifecycle phase.
     * @param side  Execution side for that phase.
     * @return This domain instance for chaining.
     */
    public EventDomain phaseSide(EventPhase phase, ExecutionSide side) {
        if (phase != null && side != null) {
            this.phaseExecutionSides.put(phase, side);
        }
        return this;
    }

    /**
     * Sets the default target subject parameter name for actions executed in this domain
     * outside explicit {@code at <param> { ... }} blocks.
     *
     * @param paramName Parameter identifier (e.g. "player", "defender").
     * @return This domain instance for chaining.
     */
    public EventDomain defaultSubject(String paramName) {
        if (paramName != null && !paramName.isBlank()) {
            this.defaultSubject = paramName;
        }
        return this;
    }

    /**
     * Sets the default target subject parameter name for a specific lifecycle phase.
     *
     * @param phase     Target lifecycle phase.
     * @param paramName Parameter identifier (e.g. "defender").
     * @return This domain instance for chaining.
     */
    public EventDomain phaseDefaultSubject(EventPhase phase, String paramName) {
        if (phase != null && paramName != null && !paramName.isBlank()) {
            this.phaseDefaultSubjects.put(phase, paramName);
        }
        return this;
    }

    /**
     * Registers a shared entity parameter available across all phases of this domain.
     *
     * @param name        Parameter identifier.
     * @param description Concise description of the entity role.
     * @return This domain instance for chaining.
     */
    public EventDomain entityParam(String name, String description) {
        return param(name, Entity.class, true, description);
    }

    /**
     * Registers a shared scalar/value parameter available across all phases of this domain.
     *
     * @param name        Parameter identifier.
     * @param type        Value class.
     * @param description Concise description of the parameter.
     * @return This domain instance for chaining.
     */
    public EventDomain param(String name, Class<?> type, String description) {
        return param(name, type, Entity.class.isAssignableFrom(type), description);
    }

    private EventDomain param(String name, Class<?> type, boolean entityTarget, String description) {
        if (name != null && !name.isBlank()) {
            this.sharedParameters.put(name, new EventParameterSpec(name, type, entityTarget, description));
        }
        return this;
    }

    /**
     * Registers an entity parameter available on a specific phase of this domain.
     *
     * @param phase       Target lifecycle phase.
     * @param name        Parameter identifier.
     * @param description Concise description of the entity role.
     * @return This domain instance for chaining.
     */
    public EventDomain phaseEntityParam(EventPhase phase, String name, String description) {
        return phaseParam(phase, name, Entity.class, true, description);
    }

    /**
     * Registers a scalar/value parameter available on a specific phase of this domain.
     *
     * @param phase       Target lifecycle phase.
     * @param name        Parameter identifier.
     * @param type        Value class.
     * @param description Concise description of the parameter.
     * @return This domain instance for chaining.
     */
    public EventDomain phaseParam(EventPhase phase, String name, Class<?> type, String description) {
        return phaseParam(phase, name, type, Entity.class.isAssignableFrom(type), description);
    }

    private EventDomain phaseParam(EventPhase phase, String name, Class<?> type, boolean entityTarget, String description) {
        if (phase != null && name != null && !name.isBlank()) {
            this.phaseParameters
                    .computeIfAbsent(phase, p -> new LinkedHashMap<>())
                    .put(name, new EventParameterSpec(name, type, entityTarget, description));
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

    public Map<String, EventPhase> getDisplayAliases() {
        return Collections.unmodifiableMap(displayAliases);
    }

    public ExecutionSide getExecutionSide(@Nullable EventPhase phase) {
        if (phase != null && this.phaseExecutionSides.containsKey(phase)) {
            return this.phaseExecutionSides.get(phase);
        }
        return this.executionSide;
    }

    public String getDefaultSubject(@Nullable EventPhase phase) {
        if (phase != null && this.phaseDefaultSubjects.containsKey(phase)) {
            return this.phaseDefaultSubjects.get(phase);
        }
        return this.defaultSubject;
    }

    /**
     * Returns all declared parameters for the given phase (shared + phase-specific).
     *
     * @param phase Lifecycle phase, or null for shared domain parameters only.
     * @return Unmodifiable map of parameter name to specification.
     */
    public Map<String, EventParameterSpec> getParameters(@Nullable EventPhase phase) {
        Map<String, EventParameterSpec> merged = new LinkedHashMap<>(this.sharedParameters);
        if (phase != null && this.phaseParameters.containsKey(phase)) {
            merged.putAll(this.phaseParameters.get(phase));
        }
        return Collections.unmodifiableMap(merged);
    }

    public boolean hasParameter(@Nullable EventPhase phase, String paramName) {
        if (paramName == null) {
            return false;
        }
        return this.sharedParameters.containsKey(paramName)
                || (phase != null && this.phaseParameters.getOrDefault(phase, Collections.emptyMap()).containsKey(paramName));
    }
}
