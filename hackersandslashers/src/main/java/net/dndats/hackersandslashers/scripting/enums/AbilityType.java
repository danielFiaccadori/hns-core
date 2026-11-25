package net.dndats.hackersandslashers.scripting.enums;

import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Defines the activation policy, triggerability, and HUD slot presentation for unified {@link Ability} definitions.
 */
public enum AbilityType {
    /**
     * Reactive background ability driven purely by scripted events; never bound to a keybind or HUD slot.
     */
    PASSIVE("passive", Ability.AbilityHudFrame.NONE, false) {
        @Override
        public boolean hasHudSlot(@Nullable String icon) {
            return false;
        }
    },
    /**
     * Active combat ability triggered via keybind; displays an ability HUD frame when an icon is configured.
     */
    ACTIVE("active", Ability.AbilityHudFrame.ABILITY, true) {
        @Override
        public boolean hasHudSlot(@Nullable String icon) {
            return icon != null && !icon.isBlank();
        }
    },
    /**
     * High-impact ultimate ability consuming Style Points and rendered in the dedicated ultimate HUD slot.
     */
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

    /**
     * Returns the canonical lowercase identifier for this ability type.
     *
     * @return Canonical ability type name.
     */
    public String canonicalName() {
        return this.canonicalName;
    }

    /**
     * Returns the HUD slot frame style used by this ability type.
     *
     * @return The {@link Ability.AbilityHudFrame}.
     */
    public Ability.AbilityHudFrame defaultHudFrame() {
        return this.defaultHudFrame;
    }

    /**
     * Indicates whether this ability type can be actively cast by player input.
     *
     * @return {@code true} for active/ultimate abilities, {@code false} for passives.
     */
    public boolean isActiveTriggerable() {
        return this.activeTriggerable;
    }

    /**
     * Evaluates whether an ability of this type exposes a HUD slot given its configured icon.
     *
     * @param icon Configured icon string or null.
     * @return {@code true} if visible on the Combat HUD.
     */
    public abstract boolean hasHudSlot(@Nullable String icon);

    /**
     * Resolves an {@link AbilityType} from a script declaration string.
     *
     * @param raw Raw type string (e.g., {@code "PASSIVE"}, {@code "ACTIVE"}, {@code "ULTIMATE"}).
     * @return Matching {@link AbilityType}, or {@code null} if unrecognized.
     */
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

