package net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump;

public enum JumpOrigin {

    NONE(false, false),

    GROUND_JUMP(true, true),

    GROUND_JUMP_CONSUMED(false, true),

    INTERRUPTED(false, false);

    private final boolean allowsJumpActions;
    private final boolean allowsFallNegation;

    JumpOrigin(boolean allowsJumpActions, boolean allowsFallNegation) {
        this.allowsJumpActions = allowsJumpActions;
        this.allowsFallNegation = allowsFallNegation;
    }

    public boolean allowsJumpActions() {
        return this.allowsJumpActions;
    }

    public boolean allowsFallNegation() {
        return this.allowsFallNegation;
    }

    public static JumpOrigin fromOrdinal(int ordinal) {
        JumpOrigin[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return NONE;
        }
        return values[ordinal];
    }
}
