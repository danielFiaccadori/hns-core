package net.dndats.hackersandslashers.mixin.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>> {

    @Redirect(
            method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;" +
                    "Lnet/minecraft/client/renderer/MultiBufferSource;I" +
                    "Lnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource;" +
                            "getBuffer(Lnet/minecraft/client/renderer/RenderType;)" +
                            "Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            )
    )
    private VertexConsumer hns$redirectArmorBuffer(
            MultiBufferSource bufferSource,
            RenderType originalRenderType,
            PoseStack poseStack,
            MultiBufferSource originalBuffer,
            int light,
            Model model,
            int color,
            ResourceLocation texture
    ) {
        if (Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.isCrouching()) {

            RenderType translucent = RenderType.entityTranslucent(texture);
            return bufferSource.getBuffer(translucent);
        }

        return bufferSource.getBuffer(originalRenderType);
    }

//    @ModifyArg(
//            method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;" +
//                    "Lnet/minecraft/client/renderer/MultiBufferSource;I" +
//                    "Lnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",
//            at = @At(
//                    value = "INVOKE",
//                    target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
//            ),
//            index = 4
//    )
//    private int HnS$injectArmorAlpha(int originalColor) {
//        float alphaF = StealthOMeterManager.getAlpha();
//        if (alphaF < 1.0f) {
//            int a = (int)(alphaF * 255.0f) & 0xFF;
//            int r = (originalColor >> 16) & 0xFF;
//            int g = (originalColor >> 8) & 0xFF;
//            int b =  originalColor        & 0xFF;
//            return (a << 24) | (r << 16) | (g << 8) | b;
//        }
//        return originalColor;
//    }

}