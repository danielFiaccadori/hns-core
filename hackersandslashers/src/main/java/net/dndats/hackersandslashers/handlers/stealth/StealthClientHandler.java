package net.dndats.hackersandslashers.handlers.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class StealthClientHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        // Updates PvP alert level
        StealthPvp.updatePvpAlertLevel();

        Level level = Minecraft.getInstance().level;
        if (level != null && level.getGameTime() % 100 == 0) {
            StealthClientManager.getUiStates().keySet().removeIf(id ->
                    level.getEntity(id) == null || !level.getEntity(id).isAlive());
        }
    }

    @SubscribeEvent
    public static void updateSenseStatus(ClientTickEvent.Pre event) {
        StealthClientManager.updateActiveSense();
    }

    @SubscribeEvent
    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        StealthPvp.renderShadowForm(event);
    }

    @SubscribeEvent
    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        StealthPvp.updateShadowFormStatus(event);
    }

    @SubscribeEvent
    public static void removeShadowFormTimeout(ClientTickEvent.Pre event) {
        StealthClientManager.removeShadowFormTimeout(event);
    }

    @SubscribeEvent
    public static void renderCustomEffects(RenderLevelStageEvent event) {

    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void forceRenderHandInShadowForm(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        if (player != null && event.isCanceled()) {
            float alpha = StealthClientManager.getShadowFormIntensity(player.getUUID());
            if (alpha > 0.0f && alpha < 1.0f) {
                event.setCanceled(false);
            }
        }
    }

}
