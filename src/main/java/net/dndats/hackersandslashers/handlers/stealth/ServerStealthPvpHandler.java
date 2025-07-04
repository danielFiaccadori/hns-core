package net.dndats.hackersandslashers.handlers.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPutShadowFormTimeout;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ServerStealthPvpHandler {

    @SubscribeEvent
    public static void onEntityAttacked(AttackEntityEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            if (event.getTarget() instanceof Player observer && event.getEntity() instanceof Player attacker) {
                PacketDistributor.sendToPlayer((ServerPlayer) observer, new S2C_PacketPutShadowFormTimeout(observer.getUUID(), attacker.getUUID()));
            }
        }
    }

}
