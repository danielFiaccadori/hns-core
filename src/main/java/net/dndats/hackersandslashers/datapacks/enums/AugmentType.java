package net.dndats.hackersandslashers.datapacks.enums;

/**
 * Defines the socket category of an augment definition.
 * RUNE fits in the primary top slot (index 0); FRAGMENT fits in the three secondary lower slots (indices 1-3).
 */
public enum AugmentType {
    RUNE,
    FRAGMENT;

    /**
     * Parses a string into an AugmentType, defaulting to RUNE if null or unrecognized.
     *
     * @param raw The raw string representation.
     * @return Resolved AugmentType.
     */
    public static AugmentType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return RUNE;
        }
        if ("FRAGMENT".equalsIgnoreCase(raw.trim()) || "SHARD".equalsIgnoreCase(raw.trim())) {
            return FRAGMENT;
        }
        return RUNE;
    }
}

