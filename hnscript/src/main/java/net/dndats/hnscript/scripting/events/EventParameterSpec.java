package net.dndats.hnscript.scripting.events;

public record EventParameterSpec(
        String name,
        Class<?> type,
        boolean entityTarget,
        String description
) {
}

