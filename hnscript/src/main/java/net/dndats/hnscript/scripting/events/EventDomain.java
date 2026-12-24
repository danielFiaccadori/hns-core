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

    public EventDomain supports(EventPhase... phases) {
        Collections.addAll(this.supportedPhases, phases);
        return this;
    }

    public EventDomain alias(String alias, EventPhase phase) {
        if (alias != null && phase != null) {
            this.aliases.put(alias.toLowerCase(), phase);
            this.displayAliases.put(alias, phase);
        }
        return this;
    }

    public EventDomain side(ExecutionSide side) {
        if (side != null) {
            this.executionSide = side;
        }
        return this;
    }

    public EventDomain visualEvent() {
        this.visualEvent = true;
        return this;
    }

    public boolean isVisualEvent() {
        return this.visualEvent;
    }

    public EventDomain phaseSide(EventPhase phase, ExecutionSide side) {
        if (phase != null && side != null) {
            this.phaseExecutionSides.put(phase, side);
        }
        return this;
    }

    public EventDomain defaultSubject(String paramName) {
        if (paramName != null && !paramName.isBlank()) {
            this.defaultSubject = paramName;
        }
        return this;
    }

    public EventDomain phaseDefaultSubject(EventPhase phase, String paramName) {
        if (phase != null && paramName != null && !paramName.isBlank()) {
            this.phaseDefaultSubjects.put(phase, paramName);
        }
        return this;
    }

    public EventDomain entityParam(String name, String description) {
        return param(name, Entity.class, true, description);
    }

    public EventDomain param(String name, Class<?> type, String description) {
        return param(name, type, Entity.class.isAssignableFrom(type), description);
    }

    private EventDomain param(String name, Class<?> type, boolean entityTarget, String description) {
        if (name != null && !name.isBlank()) {
            this.sharedParameters.put(name, new EventParameterSpec(name, type, entityTarget, description));
        }
        return this;
    }

    public EventDomain phaseEntityParam(EventPhase phase, String name, String description) {
        return phaseParam(phase, name, Entity.class, true, description);
    }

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

    public boolean isSupported(EventPhase phase) {
        return this.supportedPhases.isEmpty() || this.supportedPhases.contains(phase);
    }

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
