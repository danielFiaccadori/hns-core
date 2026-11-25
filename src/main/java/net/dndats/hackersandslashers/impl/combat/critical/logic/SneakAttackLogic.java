package net.dndats.hackersandslashers.impl.combat.critical.logic;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.dndats.hackersandslashers.common.setup.ModTags;

// CRITICAL ATTACK OF TYPE BACKSTAB
public class SneakAttackLogic extends AbstractCriticalHit {


    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     */

    public SneakAttackLogic() {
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

        if (player.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH))) {
            return true;
        }
        if (target instanceof Player) {
            return !StealthHelper.isOnFov(target, player, 180)
                    || source.isInvisible();
        }
        if (target instanceof Mob mob) {
            // Only activates sneaky ohAttack on unsuspecting entities if the stealth system is currently active
            if (ServerConfig.ENABLE_STEALTH_SYSTEM.get()) {
                return EntityHelper.getSightLevel(player, mob) < 60;
            }
        }
        return false;
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            return (PlayerHelper.getSneakyAttackFactorAugment(player));
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player && event.getEntity() instanceof LivingEntity target) {
            long now = target.level().getGameTime();

            target.getPersistentData().putLong("last_sneak_attack_time", now);
        }
    }

    @Override
    public boolean isActive() {
        return ServerConfig.ENABLE_SNEAK_ATTACK.get();
    }

}
