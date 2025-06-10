package net.dndats.api.helper;

import net.dndats.hackersandslashers.common.network.packets.PacketDamageFlashEffect;
import net.dndats.hackersandslashers.common.network.packets.PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.PacketSpawnCritParticle;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class DamageHelper {

    public static void dealCriticalDamage(LivingIncomingDamageEvent event, float multiplier) {
        if (DamageManager.isAnyCriticalEnabled()) {
            if (event.getSource().getEntity() instanceof Player player) {
                PacketDistributor.sendToPlayer((ServerPlayer) player, new PacketPlayCameraShake(10, 1 + event.getAmount() / 100));
            }
            PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new PacketSpawnCritParticle(event.getEntity().getId()));
            PacketDistributor.sendToPlayersTrackingEntity(event.getEntity(), new PacketDamageFlashEffect(event.getEntity().getId(), 0xDFD7FC));
            event.setAmount(event.getAmount() * multiplier);
        }
    }

}
