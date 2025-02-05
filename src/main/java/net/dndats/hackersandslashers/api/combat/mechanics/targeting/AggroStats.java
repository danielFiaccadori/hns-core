package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

public class AggroStats {

    /**
     * This class stores the data about each player on fights
     */

    protected double threat;

    public double getThreatLevel() {
        return threat;
    }

    public void generateThreat(double amount, double reductionFactor) {
        threat += (amount - reductionFactor);
    }
}
