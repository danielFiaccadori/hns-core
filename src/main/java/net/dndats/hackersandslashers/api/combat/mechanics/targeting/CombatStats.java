package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.world.phys.Vec3;

public class CombatStats {

    /**
     * This class stores the data about each player in combat.
     */

    private double threat;
    private double damageDealt;
    private double healingDone;
    private int playerAssistance;
    private int effectsApplied;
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

    public void recordHealingDone(double amount) {
        this.healingDone += amount;
    }

    public void addPlayerAssistance() {
        playerAssistance += 1;
    }

    public void recordEffectsApplied(int effectStrength) {
        effectsApplied += effectStrength;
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

    public int getPlayerAssistance() {
        return playerAssistance;
    }

    public double getHealingDone() {
        return healingDone;
    }

    public int getEffectsApplied() {
        return effectsApplied;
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
                + "\neffectsApplied: " + getEffectsApplied()
                + "\nDPS: " + getDPS()
                + "\nCurrent EXP score: " + getScore();
    }

    public int getScore() {
        return (int)(damageDealt * HackersAndSlashers.serverConfig.exp_per_damage
                + mitigatedDamage * HackersAndSlashers.serverConfig.exp_per_mitigated_damage
                + effectsApplied * HackersAndSlashers.serverConfig.exp_per_effect_strength
                + playerAssistance * HackersAndSlashers.serverConfig.exp_per_player_interaction
                + healingDone * HackersAndSlashers.serverConfig.exp_per_healing_done
        );
    }

    public Vec3 getRGBColorWeighted() {
        double red = this.getDamageDealt();
        double green = this.getMitigatedDamage();
        double blue = this.getEffectsApplied() + this.getPlayerAssistance() + this.getHealingDone();

        double total = red + green + blue;

        if (total == 0) return new Vec3(1, 1, 1);

        double r = red / total;
        double g = green / total;
        double b = blue / total;

        return new Vec3(r, g, b);
    }

    public double getMitigatedDamage() {
        return mitigatedDamage;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

}

