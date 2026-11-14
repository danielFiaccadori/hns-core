package net.dndats.hackersandslashers.scripting.events;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Target audience visibility modifier for multi-audience HnScript actions (e.g. {@code for self}, {@code for all}).
 */
public enum ActionAudience {
    ALL("all"),
    SELF("self");

    private final String id;

    ActionAudience(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    /**
     * Parses an audience token case-insensitively ({@code self}, {@code all}, {@code tracking}).
     *
     * @param raw Raw identifier token from script.
     * @return Matched {@link ActionAudience}, or {@code null} if unrecognized.
     */
    @Nullable
    public static ActionAudience fromString(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "self" -> SELF;
            case "all", "tracking" -> ALL;
            default -> null;
        };
    }
}

