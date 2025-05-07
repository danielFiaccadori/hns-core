package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.world.phys.Vec3;

public class CombatStats {

    /**
     * This class stores the data about each player in combat.
     */

    private double threat;
    private double damageDealt;
    private double damageAbsorbed;
    private double healingDone;
    private int effectTicksApplied;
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

    public void recordDamageAbsorbed(double damageAbsorbed) {
        this.damageAbsorbed += damageAbsorbed;
    }

    public void recordHealingDone(double amount) {
        this.healingDone += amount;
    }

    public void recordEffectTicksApplied(int effectDuration) {
        effectTicksApplied += effectDuration;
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

    public double getHealingDone() {
        return healingDone;
    }

    public int getEffectTicksApplied() {
        return effectTicksApplied;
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
                + "\nMitigated damage: " + getDamageAbsorbed()
                + "\nAssistance ticks: " + getEffectTicksApplied()
                + "\nHealing done: " + getHealingDone()
                + "\nDPS: " + getDPS()
                + "\nCurrent EXP score: " + getScore();
    }

    public float getScore() {
        return (int)(damageDealt * HackersAndSlashers.serverConfig.score_per_damage
                + damageAbsorbed * HackersAndSlashers.serverConfig.score_per_mitigated_damage
                + effectTicksApplied * HackersAndSlashers.serverConfig.score_per_effect_tick
                + healingDone * HackersAndSlashers.serverConfig.score_per_healing_done
        );
    }

    public Vec3 getRGBColorWeighted() {
        double red = this.getDamageDealt();
        double green = this.getDamageAbsorbed();
        double blue = this.getEffectTicksApplied() + this.getHealingDone();

        double total = red + green + blue;

        if (total == 0) return new Vec3(1, 1, 1);

        double r = red / total;
        double g = green / total;
        double b = blue / total;

        return new Vec3(r, g, b);
    }

    public double getDamageAbsorbed() {
        return damageAbsorbed;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

}

