package net.dndats.hackersandslashers.scripting.events;

import org.jetbrains.annotations.Nullable;

/**
 * Capability badge declaring whether a {@link net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject}
 * can declare and receive event blocks, and which event/action categories are permitted.
 */
public enum ScriptEventCapability {
    /**
     * Pure data, channel, or reusable library definitions that cannot declare or receive event blocks.
     */
    NONE,
    /**
     * Visual-only definitions (such as weapon trails) limited to visual events and audiovisual actions.
     */
    VISUAL_ONLY,
    /**
     * Full combat and visual scriptable objects supporting gameplay and audiovisual events/actions.
     */
    COMBAT_AND_VISUAL;

    /**
     * Resolves the event capability badge associated with a canonical HnScript root object type.
     *
     * @param canonicalRootType Canonical root type string from {@code HnsExtensionParser}.
     * @return The corresponding {@link ScriptEventCapability}.
     */
    public static ScriptEventCapability forRootType(@Nullable String canonicalRootType) {
        if (canonicalRootType == null) {
            return COMBAT_AND_VISUAL;
        }
        return switch (canonicalRootType) {
            case "library", "envelopment", "animatable_channel", "mob_modifiers" -> NONE;
            case "weapon_vfx" -> VISUAL_ONLY;
            default -> COMBAT_AND_VISUAL;
        };
    }

    /**
     * Returns whether this capability allows any event blocks at all.
     */
    public boolean supportsEvents() {
        return this != NONE;
    }

    /**
     * Returns whether the given event domain is permitted under this capability.
     */
    public boolean allowsDomain(@Nullable EventDomain domain) {
        return switch (this) {
            case NONE -> false;
            case VISUAL_ONLY -> domain != null && domain.isVisualEvent();
            case COMBAT_AND_VISUAL -> true;
        };
    }
}

