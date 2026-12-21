package net.dndats.hackersandslashers.handlers.datapack;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.utils.helper.DatapackValidatorHelper;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ServerSyncDatapacksHandler {

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MinecraftServer server = null;
        if (event.getPlayerList() != null) {
            server = event.getPlayerList().getServer();
        } else if (event.getPlayer() instanceof ServerPlayer sp) {
            server = sp.getServer();
        }

        // When event.getPlayer() is null, a global reload or server startup occurred
        if (event.getPlayer() == null) {
            DatapackValidatorHelper.validateAll(server, null);
        } else {
            FancyLogger.notifyOperatorIfIssues(event.getPlayer());
        }

        if (event.getPlayer() != null) {
            ServerPlayer player = (ServerPlayer) event.getPlayer();
            player.getData(ModDataAttachments.PLAYER_RUNE_DATA).syncToClient(player);
            player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA).syncToClient(player);
            CombatResourceHelper.syncCustomResourcesToClient(player, player.getData(ModDataAttachments.CUSTOM_RESOURCES));
            RuneManager.refreshPlayerRuneAttributes(player);
        } else if (event.getPlayerList() != null) {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                player.getData(ModDataAttachments.PLAYER_RUNE_DATA).syncToClient(player);
                player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA).syncToClient(player);
                CombatResourceHelper.syncCustomResourcesToClient(player, player.getData(ModDataAttachments.CUSTOM_RESOURCES));
                RuneManager.refreshPlayerRuneAttributes(player);
            }
        }
    }
}

