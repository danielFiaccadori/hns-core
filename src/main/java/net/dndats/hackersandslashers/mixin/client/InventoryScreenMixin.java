package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.gui.PlayerInspectScreen;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.PlayerPreviewTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sets a render flag before and after the inventory player preview render,
 * allowing animation modifiers to swap FP bones for TP bones during
 * this specific render pass without stopping the FP animation.
 * Also dynamically records the player preview bounding box for generic GUI click detection.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends EffectRenderingInventoryScreen<InventoryMenu> {

    public InventoryScreenMixin(InventoryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("HEAD"))
    private static void hackersandslashers$beforeInventoryRender(
            GuiGraphics guiGraphics, int x1, int y1, int x2, int y2,
            int scale, float yOffset, float mouseX, float mouseY,
            LivingEntity entity, CallbackInfo ci) {
        InventoryRenderFlag.isRenderingInventory = true;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && !(mc.screen instanceof PlayerInspectScreen)) {
            PlayerPreviewTracker.record(x1, y1, x2, y2, mc.screen);
        }
    }

    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("RETURN"))
    private static void hackersandslashers$afterInventoryRender(
            GuiGraphics guiGraphics, int x1, int y1, int x2, int y2,
            int scale, float yOffset, float mouseX, float mouseY,
            LivingEntity entity, CallbackInfo ci) {
        InventoryRenderFlag.isRenderingInventory = false;
    }
}
