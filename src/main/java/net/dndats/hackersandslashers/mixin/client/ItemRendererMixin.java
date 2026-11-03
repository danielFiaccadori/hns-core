package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.client.rendering.RuneItemRendererHelper;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts item rendering to display dynamic custom textures on RuneItems when specified.
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void hackersandslashers$onRenderItem(
            ItemStack stack, ItemDisplayContext displayContext, boolean leftHand,
            PoseStack poseStack, MultiBufferSource buffer, int combinedLight,
            int combinedOverlay, BakedModel model, CallbackInfo ci) {
        if (!stack.isEmpty() && stack.getItem() instanceof RuneItem) {
            poseStack.pushPose();
            model.getTransforms().getTransform(displayContext).apply(leftHand, poseStack);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            if (RuneItemRendererHelper.renderCustomRuneTexture(stack, poseStack, buffer, combinedLight, combinedOverlay)) {
                poseStack.popPose();
                ci.cancel();
                return;
            }
            poseStack.popPose();
        }
    }
}
