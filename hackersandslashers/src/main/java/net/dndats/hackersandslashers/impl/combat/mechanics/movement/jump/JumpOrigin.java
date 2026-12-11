package net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump;

/**
 * Represents the causal origin of a player's airborne state.
 * Drives polymorphic eligibility for jump-gated combat actions and roll fall-damage negation.
 */
public enum JumpOrigin {

    /**
     * Player is grounded, walking off a ledge without jumping, swimming, climbing, or riding.
     */
    NONE(false, false),

    /**
     * Player voluntarily initiated a jump from solid ground.
     */
    GROUND_JUMP(true, true),

    /**
     * Player jumped from ground and consumed their single-use jump attack,
     * remaining eligible for roll fall negation until landing or interruption.
     */
    GROUND_JUMP_CONSUMED(false, true),

    /**
     * An active jump was interrupted mid-air by external knockback, combat damage, flight, or water/climbing.
     */
    INTERRUPTED(false, false);

    private final boolean allowsJumpActions;
    private final boolean allowsFallNegation;

    JumpOrigin(boolean allowsJumpActions, boolean allowsFallNegation) {
        this.allowsJumpActions = allowsJumpActions;
        this.allowsFallNegation = allowsFallNegation;
    }

    /**
     * Returns whether actions requiring a player-initiated jump (such as {@code event.isJumping}) are allowed.
     */
    public boolean allowsJumpActions() {
        return this.allowsJumpActions;
    }

    /**
     * Returns whether a roll may negate incoming {@code DamageTypes.FALL} damage.
     */
    public boolean allowsFallNegation() {
        return this.allowsFallNegation;
    }

    /**
     * Resolves an enum constant safely from a serialized ordinal, falling back to {@link #NONE}.
     */
    public static JumpOrigin fromOrdinal(int ordinal) {
        JumpOrigin[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return NONE;
        }
        return values[ordinal];
    }
}
