package net.dndats.hackersandslashers.debug;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUpdateClientTargetData;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class DebugManagerDataGetter {

    @SubscribeEvent
    public static void sendDebugDataPeriodically(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();

        if (server.getTickCount() % 10 != 0) {
            return;
        }

        for (ServerPlayer serverPlayer : server.getPlayerList().getPlayers()) {
            for (Mob mob : serverPlayer.level().getEntitiesOfClass(Mob.class, serverPlayer.getBoundingBox().inflate(64))) {

                List<Integer> targetIds = TargetSelectorHelper.getTargets(mob).keySet().stream()
                        .map(LivingEntity::getId)
                        .toList();

                S2C_PacketUpdateClientTargetData packet = new S2C_PacketUpdateClientTargetData(mob.getId(), targetIds);
                PacketDistributor.sendToPlayer(serverPlayer, packet);
            }
        }
    }

}
