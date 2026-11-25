package net.dndats.hnscript.client;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.client.assets.AssetCache;
import net.dndats.hnscript.client.assets.VirtualPackResources;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Client-side MOD-bus lifecycle subscriber for HnScript: registers the virtual dynamic resource pack,
 * client {@link ResourceHelper} cache fallback, and dynamic texture cache invalidation on resource reload.
 */
@EventBusSubscriber(modid = HnScriptMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HnsClientModEvents {

    private HnsClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ResourceHelper.registerFallbackByteResolver(AssetCache.INSTANCE::resolveBytes);
    }

    @SubscribeEvent
    public static void onAddPackFinders(AddPackFindersEvent event) {
        VirtualPackResources.registerVirtualPack(event);
    }

    @SubscribeEvent
    public static void onClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> DynamicTextureManager.clearCache());
    }
}
