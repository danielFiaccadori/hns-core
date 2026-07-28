package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientCombatState {
    public int currentLastAttackComboTicker = 0;

    public int pressStartTick = -1;
    public int chargeAnimStartTick = -1;
    public String pendingChargeAnim = null;

    public int attackSlowdownTicks = 0;
    public int maxAttackSlowdownDuration = 2;

    public boolean isNextAttackPowerAttack = false;
    public int lastChargeHoldTicks = 0;

    public String currentMoveId = null;
    public float currentAttackAnimSpeed = 1.0f;
    public float currentPowerAttackMultiplier = 1.0f;
    public boolean isWaitingForPowerAttackHit = false;

    public float currentAnimationTimeSeconds = 0.0f;
    public java.util.Set<String> firedInstructions = new java.util.HashSet<>();

    public void resetCharge() {
        pressStartTick = -1;
        chargeAnimStartTick = -1;
        pendingChargeAnim = null;
    }
}
