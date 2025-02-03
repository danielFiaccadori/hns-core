package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

public class AggroStats {

    /**
     * This class stores the data about each player on fights
     */

    private double damageDealt;
    private double distance;
    private int damageFrequency;

    public double getDamageDealt() {
        return damageDealt;
    }

    public void setDamageDealt(double damageDealt) {
        this.damageDealt = damageDealt;
    }

    public int getDamageFrequency() {
        return damageFrequency;
    }

    public void setDamageFrequency(int damageFrequency) {
        this.damageFrequency = damageFrequency;
    }

    public double getDistance() {
        return distance;
    }

    public void setDistance(double distance) {
        this.distance = distance;
    }

}
