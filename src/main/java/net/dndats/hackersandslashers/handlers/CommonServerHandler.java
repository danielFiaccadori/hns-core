package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class CommonServerHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;

        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            var comboData = serverPlayer.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            comboData.tick(serverPlayer);
        }
    }

}
