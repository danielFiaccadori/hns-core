package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Gui.class)
public class GuiMixin {

    @Redirect(
            method = {"renderCrosshair", "renderHotbar"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"
            )
    )
    private Object hns$suppressAttackIndicator(OptionInstance<?> instance) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && ItemHelper.isHoldingCombatItem(mc.player)) {
            if (instance == mc.options.attackIndicator()) {
                return AttackIndicatorStatus.OFF;
            }
        }
        return instance.get();
    }
}
