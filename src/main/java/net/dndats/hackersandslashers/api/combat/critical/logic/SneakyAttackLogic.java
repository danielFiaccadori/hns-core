package net.dndats.hackersandslashers.api.combat.critical.logic;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// CRITICAL ATTACK OF TYPE BACKSTAB
public class SneakyAttackLogic implements ICriticalLogic {


    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     */

    public SneakyAttackLogic() {
    }

    /**
     * Verifies if the backstab can be applied based on the position of the player and the target.
     * Also, applies the backstab if it's not being actively targeted (for mobs).
     *
     * @param source The player attempting the backstab.
     * @param target The target entity.
     * @return True if the backstab can be applied, false otherwise.
     */

    @Override
    public boolean canBeApplied(Entity source, LivingEntity target) {
        if (!(source instanceof Player player)) return false;
        if (target instanceof Player) {
            return StealthHelper.isBehind(target, player)
                    || source.isInvisible();
        }
        if (target instanceof Mob mob) {
            if (mob instanceof AgeableMob ageableMob) {
                return !ageableMob.isPanicking()
                        && ageableMob.getLastAttacker() != player
                        && !mob.isAggressive()
                        && StealthHelper.isBehind(target, player);
            }
            // Only activates sneaky attack on unsuspecting entities if the stealth system is currently active
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                return EntityHelper.getSightLevel(mob) < 60;
            }
        }
        return false;
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            return (PlayerHelper.getSneakyAttackFactorAugment(player) / 100);
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {

    }

    @Override
    public boolean isActive() {
        return HackersAndSlashers.serverConfig.enable_sneaky_attack;
    }

}
