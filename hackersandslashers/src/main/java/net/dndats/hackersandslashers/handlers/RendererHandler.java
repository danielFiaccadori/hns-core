package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.DamageFlashLayer;
import net.dndats.hackersandslashers.client.effects.layers.MarkedTargetLayer;
import net.dndats.hackersandslashers.client.effects.layers.PlayerVfxLayer;
import net.dndats.hackersandslashers.compat.geckolib.GeckolibCompatHandler;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class RendererHandler {

    @SuppressWarnings({"unchecked"})
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model model : event.getSkins()) {
            LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer = event.getSkin(model);
            if (renderer != null) {
                addGenericLayersToRenderer(renderer);
                renderer.addLayer(new PlayerVfxLayer(renderer));
            }
        }

        for (EntityType<?> entityType : event.getEntityTypes()) {
            if (entityType.equals(EntityType.PLAYER)) {
                continue;
            }

// if (entityType.getCategory() == MobCategory.MISC) {
// continue;
// }

            var renderer = event.getRenderer((EntityType<LivingEntity>) entityType);

            if (renderer instanceof LivingEntityRenderer<?, ?> vanillaRenderer) {
                addGenericLayersToRenderer(vanillaRenderer);
            }
            else if (ModList.get().isLoaded("geckolib")) {
                GeckolibCompatHandler.addLayerToGeckoRenderer(renderer);
            }
        }
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void addGenericLayersToRenderer(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new DamageFlashLayer<>(renderer));
        renderer.addLayer(new MarkedTargetLayer<>(renderer));
    }

}