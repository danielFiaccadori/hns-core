package net.dndats.hackersandslashers.handlers;

import net.dndats.api.events.LivingAttackCriticalEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnAttackParticle;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnCritParticle;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakyAttackLogic;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class DamageHandler {

    @SubscribeEvent
    public static void disableCritical(LivingAttackCriticalEvent event) {
        if (event.getCriticalLogic() instanceof SneakyAttackLogic && !HackersAndSlashers.serverConfig.enable_sneaky_attack) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof RiposteLogic && !HackersAndSlashers.serverConfig.enable_riposte) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof HeadshotLogic && !HackersAndSlashers.serverConfig.enable_headshot) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyDamageModifiers(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() != null && DamageManager.isAnyCriticalEnabled()) {
                boolean isCritical = false;
                if (event.getSource().getEntity() instanceof Player player) {
                    isCritical = DamageManager.applyDamageModifiers(event);
                    if (isCritical) {
                        PacketDistributor.sendToPlayer((ServerPlayer) player, new S2C_PacketPlayCameraShake(10, 1 + Math.min(event.getAmount() / 100, 50)));
                        PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new S2C_PacketSpawnCritParticle(event.getEntity().getId()));
                        PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new S2C_PacketDamageFlashEffect(event.getEntity().getId(), 0xDFD7FC));
                    }
                    if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                        PacketDistributor.sendToPlayersInDimension((ServerLevel) player.level(),
                                new S2C_PacketSpawnAttackParticle(projectile.getId(),
                                        (int) event.getAmount(),
                                        isCritical));
                    } else if (ItemHelper.isMeleeWeapon(player.getWeaponItem())){
                        PacketDistributor.sendToPlayersInDimension((ServerLevel) player.level(),
                                new S2C_PacketSpawnAttackParticle(event.getEntity().getId(),
                                        (int) event.getAmount(),
                                        isCritical));
                    }
                }

            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void applyDamageFlash(LivingIncomingDamageEvent event) {
        try {
            DamageManager.applyHurtFlash(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
