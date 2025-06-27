package net.dndats.hackersandslashers.compat.geckolib;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.compat.irons.IronsCompatHandler;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.neoforged.neoforge.common.NeoForge;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class GeckolibCompatHandler {

    public static void register() {
        NeoForge.EVENT_BUS.register(new IronsCompatHandler());
        HackersAndSlashers.LOGGER.info("Loaded compatibility with Geckolib");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void addLayerToGeckoRenderer(EntityRenderer renderer) {
        if (renderer instanceof GeoEntityRenderer geoRenderer) {
            geoRenderer.addRenderLayer(new MarkedTargetGeoLayer(geoRenderer));
        }
    }


}
