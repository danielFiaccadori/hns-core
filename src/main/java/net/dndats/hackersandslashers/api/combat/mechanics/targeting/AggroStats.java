package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public class AggroStats {

    /**
     * This class stores the data about each player in combat.
     */

    private double threat;
    private double damageDealt;
    private double mitigatedDamage;

    private double totalDamageInWindow = 0; // Tracks damage over 20 ticks
    private int tickCounter = 0;            // Resets every 20 ticks
    private double lastDPS = 0;             // Last recorded DPS
    private long lastAttackTime = 0;        // Time of last attack

    public void recordDamage(double damage) {
        damageDealt += damage;
        totalDamageInWindow += damage;
        lastAttackTime = System.currentTimeMillis();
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

    public void generateThreat(float amount, Player player, Mob mob) {
        double dpsMultiplier = 1.0 + (getDPS() / 10.0);
        float firstAttackerMultiplier = !TargetSelectorHelper.hasTargets(mob) ? 1.25F : 1;

        double distance = EntityHelper.getDistanceBetweenEntities(player, mob);
        boolean isRanged = distance > 5;
        double distanceFactor = isRanged ? (distance * 0.5) : 0;

        this.threat += ((amount * dpsMultiplier * firstAttackerMultiplier) - distanceFactor);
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

    public void addMitigatedDamage(double mitigatedDamage) {
        this.mitigatedDamage += mitigatedDamage;
    }
}

