package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.loaders.AssetLoader;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Event handler responsible for intercepting player lifecycle events
 * and synchronizing dynamic datapack assets (sounds and textures).
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class AssetHandler {

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AssetLoader.INSTANCE.syncToPlayer(serverPlayer);
        }
    }
}

