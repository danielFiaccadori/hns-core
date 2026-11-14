package net.dndats.hackersandslashers.scripting.events;

/**
 * Metadata descriptor for a named parameter exposed to HnScript blocks when an event fires.
 *
 * @param name         Parameter identifier used inside scripts (e.g. {@code defender}, {@code attacker}, {@code damage}).
 * @param type         Expected Java value type.
 * @param entityTarget Whether this parameter resolves to an entity eligible for {@code at <param> { ... }} targeting.
 * @param description  Concise English documentation describing the parameter value.
 */
public record EventParameterSpec(
        String name,
        Class<?> type,
        boolean entityTarget,
        String description
) {
}

