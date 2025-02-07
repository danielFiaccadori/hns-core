package net.dndats.hackersandslashers.api.combat.mechanics.targeting;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public class AggroStats {

    /**
     * This class stores the data about each player on fights
     */

    protected double threat;

    protected double damageDealt;
    protected double mitigatedDamage;

    public String getStats() {
        return "---TOTAL THREAT: " + getThreatLevel() + "---\n" + "\nDamage dealt: " + getDamageDealt() + "\nMitigated damage: " + getMitigatedDamage();
    }

    public double getMitigatedDamage() {
        return mitigatedDamage;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

    public void addDamageDealt(double damageDealt) {
        this.damageDealt += damageDealt;
    }

    public void addMitigatedDamage(double mitigatedDamage) {
        this.mitigatedDamage += mitigatedDamage;
    }

    public void generateThreat(Float amount, Player player, Mob mob) {
        this.threat += amount - (EntityHelper.getDistanceBetweenEntities(player, mob) * 0.5);
    }

    public double getThreatLevel() {
        return threat;
    }

}
