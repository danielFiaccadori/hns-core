package net.dndats.hackersandslashers.api.combat.critical.logic;

import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.utils.ItemHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// CRITICAL ATTACK OF TYPE RIPOSTE
public class RiposteLogic implements ICriticalLogic {

    private final float DAMAGE_MULTIPLIER;

    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     * @param damageMultiplier The multiplier of this critical hit.
     */

    public RiposteLogic(float damageMultiplier) {
        if (damageMultiplier <= 0) {
            throw new IllegalArgumentException("Damage multiplier must be greater than 0");
        }
        DAMAGE_MULTIPLIER = damageMultiplier;
    }

    /**
     * Verifies if the riposte can be applied if an entity has the Stun effect.
     * @param source The player attempting the riposte.
     * @param target The target entity.
     * @return True if the riposte can be applied, false otherwise.
     */

    @Override
    public boolean canBeApplied(Entity source, LivingEntity target) {
        if (!(source instanceof Player player)) return false;
        return target.hasEffect(ModMobEffects.STUN);
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        ItemStack usedItem = event.getSource().getWeaponItem();
        WeaponCategory usedWeaponCategory = WeaponCategoryVerifier.getUsingSwordType(usedItem);
        if (usedItem == null) return 0;
        if (usedWeaponCategory == WeaponCategory.NIMBLE || usedWeaponCategory == WeaponCategory.MEDIUM) {

            if (event.getSource().getEntity() instanceof Player player) {
                float attackSpeed = ItemHelper.getAttackSpeed(usedItem, player);
                float attackDamage = ItemHelper.getAttackDamage(usedItem, player);

                float multiplier = 0.125f;
                float damageMultiplier = (attackSpeed + attackDamage) * multiplier;

                return Math.max(Math.round(damageMultiplier), 0);
            }

        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {
        if (event.getEntity().hasEffect(ModMobEffects.STUN)) {
            event.getEntity().removeEffect(ModMobEffects.STUN);
            event.setAmount(event.getAmount() + event.getEntity().getMaxHealth() * 0.05F);
        }
        if (event.getSource().getEntity() instanceof Player player) {
            ItemStack usedItem = event.getSource().getWeaponItem();
            WeaponCategory usedWeaponCategory = WeaponCategoryVerifier.getUsingSwordType(usedItem);
            if (usedItem == null) return;
            if (usedWeaponCategory == WeaponCategory.HEAVY) {
                event.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        60,
                        1,
                        false,
                        false));
            }
        }
    }

    @Override
    public float getDamageMultiplier() {
        return DAMAGE_MULTIPLIER;
    }

}
