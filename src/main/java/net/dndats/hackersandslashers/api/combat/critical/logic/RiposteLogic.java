package net.dndats.hackersandslashers.api.combat.critical.logic;

import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// CRITICAL ATTACK OF TYPE RIPOSTE
public class RiposteLogic implements ICriticalLogic {


    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     *
     * @param damageMultiplier The multiplier of this critical hit.
     */

    public RiposteLogic() {
    }

    /**
     * Verifies if the riposte can be applied if an entity has the Stun effect.
     *
     * @param source The player attempting the riposte.
     * @param target The target entity.
     * @return True if the riposte can be applied, false otherwise.
     */

    @Override
    public boolean canBeApplied(Entity source, LivingEntity target) {
        if (!(source instanceof Player)) return false;
        return target.hasEffect(ModMobEffects.STUN);
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            ItemStack usedItem = event.getSource().getWeaponItem();
            WeaponCategory usedWeaponCategory = WeaponCategoryVerifier.getUsingWeaponCategory(player);
            float additionalModifiers = 0;
            if (usedItem == null) return 0;
            if (usedWeaponCategory == WeaponCategory.MEDIUM) {
                additionalModifiers += 2F;
            } else if (usedWeaponCategory == WeaponCategory.HEAVY) {
                additionalModifiers += 0.5F;
            }
            return (PlayerHelper.getRiposteFactorAugment(player) / 100) + additionalModifiers;
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {
        if (event.getEntity().hasEffect(ModMobEffects.STUN)) {
            event.getEntity().removeEffect(ModMobEffects.STUN);
        }
    }

}
