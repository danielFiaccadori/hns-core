package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.DamageFlashLayer;
import net.dndats.hackersandslashers.client.effects.layers.MarkedTargetLayer;
import net.dndats.hackersandslashers.compat.geckolib.GeckolibCompatHandler;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class RendererHandler {

    @SuppressWarnings("unchecked")
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> entityType : event.getEntityTypes()) {
            if (entityType == EntityType.PLAYER) {
                continue;
            }

            var renderer = event.getRenderer((EntityType<LivingEntity>) entityType);

            if (renderer instanceof LivingEntityRenderer<?, ?> vanillaRenderer) {
                addGenericLayersToRenderer(vanillaRenderer);
            } else if (ModList.get().isLoaded("geckolib")) {
                GeckolibCompatHandler.addLayerToGeckoRenderer(renderer);
            }
        }
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void addGenericLayersToRenderer(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new DamageFlashLayer<>(renderer));
        renderer.addLayer(new MarkedTargetLayer<>(renderer));
    }

}
