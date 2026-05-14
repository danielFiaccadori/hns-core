package net.dndats.hackersandslashers.impl.combat.mechanics.combo.attack;

public enum AttackPhase {

    IDLE(0),
    WINDUP(1),
    ACTIVE(2),
    RECOVERY(3);

    private int actionStack;

    public int getActionStack() {
        return actionStack;
    }

    AttackPhase(int attackStack) {
        this.actionStack = attackStack;
    }

}
