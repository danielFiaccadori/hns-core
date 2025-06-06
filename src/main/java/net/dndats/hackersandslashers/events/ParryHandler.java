package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.parry.Parry;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ParryHandler {

    @SubscribeEvent
    public static void updateLostHealth(LivingIncomingDamageEvent event) {
        try {
            if (event.getEntity() instanceof Mob target && event.getSource().getEntity() instanceof Player) {
                EntityHelper.updateLostHealth(target);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to update entity lost health data: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleParryBehavior(LivingIncomingDamageEvent event) {
        try {
            Parry.parryBehavior(25, event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to parry an attack: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleProjectileDeflectBehavior(ProjectileImpactEvent event) {
        try {
            Parry.projectileDeflectBehavior(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to deflect a projectile: {}", e.getMessage());
        }
    }

}
