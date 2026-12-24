package net.dndats.hnscript.scripting.events;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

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

