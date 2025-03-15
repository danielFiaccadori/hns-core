package net.dndats.hackersandslashers.api.combat.critical.logic;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.interfaces.ICriticalLogic;
import net.dndats.hackersandslashers.api.item.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.api.item.WeaponCategory;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

// CRITICAL ATTACK OF TYPE BACKSTAB
public class SneakyAttackLogic implements ICriticalLogic {

    private final float DAMAGE_MULTIPLIER;

    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     *
     * @param damageMultiplier The multiplier of this critical hit.
     */

    public SneakyAttackLogic(float damageMultiplier) {
        if (damageMultiplier <= 0) {
            throw new IllegalArgumentException("Damage multiplier must be greater than 0");
        }
        DAMAGE_MULTIPLIER = damageMultiplier;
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
            ItemStack usedItem = event.getSource().getWeaponItem();
            WeaponCategory usedWeaponCategory = WeaponCategoryVerifier.getUsingWeaponCategory(player);
            if (usedItem == null) return 0;
            if (usedWeaponCategory == WeaponCategory.LIGHT) {
                float attackSpeed = ItemHelper.getAttackSpeed(usedItem, player);
                float baseDamage = ItemHelper.getAttackDamage(usedItem, player);

                float multiplier = 10f;
                float alpha = 1.9f;
                float cap = 20f;

                float speedMultiplier = (float) Math.pow((attackSpeed - alpha), multiplier);

                speedMultiplier = Math.min(speedMultiplier, cap);

                float damageMultiplier = (1 + speedMultiplier) * baseDamage;

                return (Math.max(Math.round(damageMultiplier), 0)) * ((PlayerHelper.getSneakyAttackFactorAugment(player) / 100) + 1);
            }
            return PlayerHelper.getSneakyAttackFactorAugment(player) / 100;
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {

    }

    @Override
    public float getDamageMultiplier() {
        return DAMAGE_MULTIPLIER;
    }

}
