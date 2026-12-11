package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Represents a single {@link ScriptableObject} event source resolved for a combat dispatch cycle,
 * along with its cadence/persistence scope key and optional per-instance parameter overrides.
 */
public record ResolvedEventSource(
        String sourceKey,
        ScriptableObject owner,
        @Nullable Map<String, Object> paramOverrides,
        boolean deduplicateAttachedAbilities
) {
    public ResolvedEventSource(String sourceKey, ScriptableObject owner) {
        this(sourceKey, owner, null, false);
    }

    public ResolvedEventSource(String sourceKey, ScriptableObject owner, @Nullable Map<String, Object> paramOverrides) {
        this(sourceKey, owner, paramOverrides, false);
    }
}
