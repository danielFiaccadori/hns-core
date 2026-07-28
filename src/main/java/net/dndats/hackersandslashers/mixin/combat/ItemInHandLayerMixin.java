package net.dndats.hackersandslashers.mixin.combat;

import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin {
    // Moved to ItemInHandRendererMixin to capture PoseStack AFTER PlayerAnimator applies the right_item bone transformation
}