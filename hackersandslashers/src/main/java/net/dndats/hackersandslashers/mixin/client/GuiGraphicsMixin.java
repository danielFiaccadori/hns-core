package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.rendering.SynergyGuiRendererHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {

    @Shadow
    protected abstract void renderItem(@Nullable LivingEntity entity, @Nullable Level level, ItemStack stack, int x, int y, int seed, int guiOffset);

    @Inject(
            method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void hns$renderPairedItemIcon(
            @Nullable LivingEntity entity,
            @Nullable Level level,
            ItemStack stack,
            int x,
            int y,
            int seed,
            int guiOffset,
            CallbackInfo ci
    ) {
        if (!SynergyGuiRendererHelper.isRenderingPairedIcon() && SynergyHelper.hasPairedWeapon(stack)) {
            SynergyGuiRendererHelper.renderPairedItem(
                    (GuiGraphics) (Object) this,
                    entity,
                    level,
                    stack,
                    x,
                    y,
                    seed,
                    guiOffset,
                    this::renderItem
            );
            ci.cancel();
        }
    }

    @Redirect(
            method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;isBarVisible()Z"
            )
    )
    private boolean hns$suppressSingleBarForPaired(ItemStack stack) {
        if (SynergyHelper.hasPairedWeapon(stack)) {
            return false;
        }
        return stack.isBarVisible();
    }

    @Inject(
            method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/client/ItemDecoratorHandler;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"
            )
    )
    private void hns$renderPairedBars(Font font, ItemStack stack, int x, int y, @Nullable String text, CallbackInfo ci) {
        if (SynergyHelper.hasPairedWeapon(stack)) {
            SynergyGuiRendererHelper.renderPairedDurabilityBars((GuiGraphics) (Object) this, stack, x, y);
        }
    }
}
