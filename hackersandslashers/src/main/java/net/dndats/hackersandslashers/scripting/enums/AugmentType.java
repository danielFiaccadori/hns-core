package net.dndats.hackersandslashers.scripting.enums;

public enum AugmentType {
    RUNE {
        @Override
        public boolean allowsAbilities() {
            return true;
        }

        @Override
        public boolean allowsAttributes() {
            return false;
        }

        @Override
        public boolean allowsEvents() {
            return true;
        }

        @Override
        public boolean allowsAbilityType(AbilityType type) {
            return type == AbilityType.PASSIVE;
        }
    },
    FRAGMENT {
        @Override
        public boolean allowsAbilities() {
            return false;
        }

        @Override
        public boolean allowsAttributes() {
            return true;
        }

        @Override
        public boolean allowsEvents() {
            return false;
        }

        @Override
        public boolean allowsAbilityType(AbilityType type) {
            return false;
        }
    };

    public abstract boolean allowsAbilities();

    public abstract boolean allowsAttributes();

    public abstract boolean allowsEvents();

    public abstract boolean allowsAbilityType(AbilityType type);

    public static AugmentType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return RUNE;
        }
        String normalized = raw.trim();
        if ("FRAGMENT".equalsIgnoreCase(normalized) || "SHARD".equalsIgnoreCase(normalized)) {
            return FRAGMENT;
        }
        return RUNE;
    }
}
