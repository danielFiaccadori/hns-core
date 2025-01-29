package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.VisualEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public class CombatHelper {

    private static final double PARTICLE_Y_OFFSET = 0.25;

    // Modifiers

    public static float dealCriticalDamage(float multiplier, LivingIncomingDamageEvent event) {
        if (multiplier <= 0) {
            HackersAndSlashers.LOGGER.warn("Invalid critical damage multiplier: {}", multiplier);
            return 0;
        }
        try {
            float finalAmount = event.getOriginalAmount() * multiplier;
            event.setAmount(finalAmount);
            return finalAmount;
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while applying critical damage: {}", e.getMessage());
            return 0;
        }
    }

    public static void stunAttackingEntity(LivingIncomingDamageEvent event) {
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity entity ? entity : null;
        if (attacker == null || !(event.getEntity() instanceof Player)) {
            return;
        }
        try {
            EntityHelper.stunTarget(attacker);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while stunning target: {}", e.getMessage());
        }
    }

    public static void spawnCombatParticles(LivingIncomingDamageEvent event, boolean isCritical) {
        LivingEntity target = event.getEntity();
        if (target == null) {
            HackersAndSlashers.LOGGER.warn("Target entity is null for particle spawning.");
            return;
        }

        ItemStack weaponItemStack = event.getSource().getWeaponItem();
        Item usedItem = (weaponItemStack != null) ? weaponItemStack.getItem() : null;

        if (usedItem instanceof SwordItem) {
            spawnParticles(target.level(), target.getX(),
                    target.getY() + PARTICLE_Y_OFFSET + target.getBbHeight() / 2,
                    target.getZ(), (int) event.getAmount(), isCritical);
        } else if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
            spawnParticles(projectile.level(), projectile.getX(), projectile.getY(), projectile.getZ(),
                    (int) event.getAmount(), isCritical);
        }
    }

    private static void spawnParticles(Level level, double x, double y, double z, int amount, boolean isCritical) {
        if (isCritical) {
            VisualEffects.spawnAttackCritParticles(level, x, y, z, amount);
        } else {
            VisualEffects.spawnAttackParticles(level, x, y, z, amount);
        }
    }
}
