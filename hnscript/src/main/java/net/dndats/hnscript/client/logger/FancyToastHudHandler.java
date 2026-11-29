package net.dndats.hnscript.client.logger;

import net.dndats.hnscript.HnScriptMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Client-side event handler that intercepts HUD and ChatScreen rendering/input events
 * and delegates execution to {@link FancyToastManager}.
 */
@EventBusSubscriber(modid = HnScriptMod.MODID, value = Dist.CLIENT)
public final class FancyToastHudHandler {

    private FancyToastHudHandler() {
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ChatScreen)) {
            FancyToastManager.render(event.getGuiGraphics(), -1, -1);
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof ChatScreen) {
            FancyToastManager.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent
    public static void onScreenMouseClickPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen) {
            if (FancyToastManager.onMouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMouseScrollPre(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof ChatScreen) {
            if (FancyToastManager.onMouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDeltaY())) {
                event.setCanceled(true);
            }
        }
    }
}
