package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

public class AggroStats {

    /**
     * This class stores the data about each player on fights
     */

    protected double damageDealt;
    protected double mitigatedDamage;

    public String getStats() {
        return "---THREAT STATS---\n" + "\nDamage dealt: " + damageDealt + "\nMitigated damage: " + mitigatedDamage;
    }

    public double getMitigatedDamage() {
        return mitigatedDamage;
    }

    public void addMitigatedDamage(double mitigatedDamage) {
        this.mitigatedDamage += mitigatedDamage;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

    public void addDamageDealt(double damageDealt) {
        this.damageDealt += damageDealt;
    }

    public double getThreatLevel() {
        return
                getDamageDealt() * 1.5 +
                getMitigatedDamage() * 0.5;
    }

}
