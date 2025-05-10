package net.dndats.hackersandslashers.api.combat.critical.logic;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// CRITICAL ATTACK OF TYPE RIPOSTE
public class RiposteLogic implements ICriticalLogic {


    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     */

    public RiposteLogic() {
    }

    /**
     * Verifies if the riposte can be applied if an entity has the Stagger effect.
     *
     * @param source The player attempting the riposte.
     * @param target The target entity.
     * @return True if the riposte can be applied, false otherwise.
     */

    @Override
    public boolean canBeApplied(Entity source, LivingEntity target) {
        if (!(source instanceof Player)) return false;
        return target.hasEffect(ModMobEffects.STAGGER);
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            return (PlayerHelper.getRiposteFactorAugment(player) / 100);
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {
        if (event.getEntity().hasEffect(ModMobEffects.STAGGER)) {
            event.getEntity().removeEffect(ModMobEffects.STAGGER);
        }
    }

    @Override
    public boolean isActive() {
        return HackersAndSlashers.serverConfig.enable_riposte;
    }

}
