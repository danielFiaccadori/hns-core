package net.dndats.hackersandslashers.scripting.enums;

import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum AbilityType {
    PASSIVE("passive", Ability.AbilityHudFrame.NONE, false) {
        @Override
        public boolean hasHudSlot(@Nullable String icon) {
            return false;
        }
    },
    ACTIVE("active", Ability.AbilityHudFrame.ABILITY, true) {
        @Override
        public boolean hasHudSlot(@Nullable String icon) {
            return icon != null && !icon.isBlank();
        }
    },
    ULTIMATE("ultimate", Ability.AbilityHudFrame.ULTIMATE, true) {
        @Override
        public boolean hasHudSlot(@Nullable String icon) {
            return true;
        }
    };

    private final String canonicalName;
    private final Ability.AbilityHudFrame defaultHudFrame;
    private final boolean activeTriggerable;

    AbilityType(String canonicalName, Ability.AbilityHudFrame defaultHudFrame, boolean activeTriggerable) {
        this.canonicalName = canonicalName;
        this.defaultHudFrame = defaultHudFrame;
        this.activeTriggerable = activeTriggerable;
    }

    public String canonicalName() {
        return this.canonicalName;
    }

    public Ability.AbilityHudFrame defaultHudFrame() {
        return this.defaultHudFrame;
    }

    public boolean isActiveTriggerable() {
        return this.activeTriggerable;
    }

    public abstract boolean hasHudSlot(@Nullable String icon);

    @Nullable
    public static AbilityType fromString(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "PASSIVE", "PASSIVE_ABILITY", "PASSIVE_ABILITIES" -> PASSIVE;
            case "ACTIVE", "BASIC", "BASIC_ABILITY", "BASIC_ABILITIES", "ABILITY" -> ACTIVE;
            case "ULTIMATE", "ULTIMATE_ABILITY", "ULTIMATES" -> ULTIMATE;
            default -> null;
        };
    }
}

