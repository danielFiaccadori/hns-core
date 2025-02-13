package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

public class CombatStats {

    /**
     * This class stores the data about each player in combat.
     */

    private double threat;
    private double damageDealt;
    private double mitigatedDamage;
    private boolean isAggroLeader;

    private double totalDamageInWindow = 0; // Tracks damage over 20 ticks
    private int tickCounter = 0;            // Resets every 20 ticks
    private double lastDPS = 0;             // Last recorded DPS
    private long lastAttackTime = 0;        // Time of last attack

    public boolean isAggroLeader() {
        return isAggroLeader;
    }

    public void setAggroLeader(boolean aggroLeader) {
        isAggroLeader = aggroLeader;
    }

    public void recordDamage(double damage) {
        damageDealt += damage;
        totalDamageInWindow += damage;
        lastAttackTime = System.currentTimeMillis();
    }

    public void recordMitigatedDamage(double mitigatedDamage) {
        this.mitigatedDamage += mitigatedDamage;
    }

    public void updateDPS() {
        if (totalDamageInWindow > 0) {
            tickCounter++;
            if (tickCounter >= 20) {
                lastDPS = totalDamageInWindow;
                totalDamageInWindow = 0;
                tickCounter = 0;
            }
        }
        if (System.currentTimeMillis() - lastAttackTime > 5000) {
            lastDPS = 0;
        }
    }

    public double getDPS() {
        return lastDPS;
    }

    public void generateThreat(float amount) {
        this.threat += amount;
    }

    public void decayThreat(double decayRate) {
        this.threat = Math.max(0, this.threat - decayRate);
    }

    public double getThreatLevel() {
        return threat;
    }

    public String getCombatStats() {
        return "---TOTAL THREAT: " + getThreatLevel() + "---\n"
                + "\nDamage dealt: " + getDamageDealt()
                + "\nMitigated damage: " + getMitigatedDamage()
                + "\nDPS: " + getDPS();
    }

    public String getThreatStats() {
        return "---TOTAL THREAT: " + getThreatLevel() + "---";
    }

    public double getMitigatedDamage() {
        return mitigatedDamage;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

}

