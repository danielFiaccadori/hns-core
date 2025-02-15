package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.api.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.api.combat.critical.logic.SneakyAttackLogic;
import net.dndats.hackersandslashers.api.events.PlayerAttackCriticalEvent;
import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.client.effects.VisualEffects;
import net.dndats.hackersandslashers.api.manager.CriticalManager;
import net.dndats.hackersandslashers.common.network.packets.PacketPlayCameraShake;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class CriticalHandler {

    @SubscribeEvent
    public static void disableCritical(PlayerAttackCriticalEvent event) {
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
    public static void dealCriticalHit(LivingIncomingDamageEvent event) {
        try {
            if (event.getSource().getEntity() != null) {
                boolean isCritical = false;
                if (event.getSource().getEntity() instanceof Player player) {
                    isCritical = CriticalManager.applyCriticalHit(event);
                    if (isCritical) {
                        PacketDistributor.sendToPlayer((ServerPlayer) player, new PacketPlayCameraShake(10, 1));
                        SoundEffects.playCriticalSound(event.getEntity());
                        VisualEffects.spawnCriticalParticle(event.getEntity().level(),
                                event.getEntity().getX(),
                                event.getEntity().getEyeY() + 1,
                                event.getEntity().getZ(),
                                event.getSource());
                    }
                }
                if (event.getSource().getEntity() != null) {
                    CombatHelper.spawnCombatParticles(event, isCritical);
                }
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to apply a critical hit: {}", e.getMessage());
        }
    }

}
