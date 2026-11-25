package net.dndats.hackersandslashers.compat.geckolib;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.renderer.entity.EntityRenderer;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class GeckolibCompatHandler {

    public static void register() {
        HackersAndSlashers.LOGGER.info("Loaded compatibility with Geckolib");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void addLayerToGeckoRenderer(EntityRenderer renderer) {
        if (renderer instanceof GeoEntityRenderer geoRenderer) {
            geoRenderer.addRenderLayer(new MarkedTargetGeoLayer(geoRenderer));
            geoRenderer.addRenderLayer(new DamageFlashGeoLayer(geoRenderer));
        }
    }

}
