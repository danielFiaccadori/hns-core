package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Event handler responsible for intercepting client ticks and render stages
 * to drive the afterimage effect system.
 * Strictly delegates execution to {@link AfterimageManager}.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class AfterimageHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        AfterimageManager.tick();
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity() instanceof AbstractClientPlayer player
                && event.getRenderer() instanceof PlayerRenderer playerRenderer) {
            AfterimageManager.onPlayerRendered(player, playerRenderer);
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            DistortionDirectMeshHelper.setFrameModelView(event.getModelViewMatrix());
            AfterimageManager.render(
                    event.getPoseStack(),
                    event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(true)
            );
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();
            if (shadersActive && DistortionDirectMeshHelper.hasQueuedQuads()) {
                DistortionDirectMeshHelper.renderAll();
            }
        }
    }
}
