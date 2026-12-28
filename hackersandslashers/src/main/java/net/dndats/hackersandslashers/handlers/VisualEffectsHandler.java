package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.vfx.VisualEffectCommand;
import net.dndats.hackersandslashers.client.effects.vfx.VisualEffectsManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ProjectileTrailSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class VisualEffectsHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        VisualEffectsManager.tick();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        TrailSystem.onRenderLevel(event);
        ProjectileTrailSystem.onRenderLevel(event);
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            VisualEffectsManager.renderWorld(event);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            VisualEffectsManager.renderScreen(event);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        VisualEffectsManager.renderGui(
                event.getGuiGraphics(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false)
        );
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        VisualEffectCommand.register(event.getDispatcher());
    }
}

