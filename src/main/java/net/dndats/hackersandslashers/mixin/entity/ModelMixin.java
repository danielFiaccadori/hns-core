package net.dndats.hackersandslashers.mixin.entity;

import net.minecraft.client.model.Model;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Model.class)
public abstract class ModelMixin {

//    @ModifyArg(
//            method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V",
//            at = @At(
//                    value = "INVOKE",
//                    target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
//            ),
//            index = 4
//    )
//    private int HnS$injectUniversalAlpha(int originalColor) {
//        float alphaF = StealthClientManager.getShadowFormIntensity();
//
//        if (alphaF < 1.0f) {
//            int a = (int)(alphaF * 255.0f) & 0xFF;
//            int r = (originalColor >> 16) & 0xFF;
//            int g = (originalColor >> 8) & 0xFF;
//            int b =  originalColor        & 0xFF;
//            return (a << 24) | (r << 16) | (g << 8) | b;
//        }
//
//        return originalColor;
//    }

}
