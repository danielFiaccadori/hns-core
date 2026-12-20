package net.dndats.hackersandslashers.mixin.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.client.animations.ModelPartCache;
import net.dndats.hackersandslashers.client.rendering.EnvelopmentRenderHelper;
import net.dndats.hackersandslashers.client.rendering.WeaponRenderTransformHelper;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.dndats.hackersandslashers.client.utils.ShaderHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.dndats.hackersandslashers.utils.helper.WeaponMotionMathHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin {

    @Redirect(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack hns$resolvePairedThirdPersonOffhand(LivingEntity entity) {
        return SynergyHelper.getEffectiveSecondaryWeapon(entity);
    }

    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource HnS$wrapArmBuffer(MultiBufferSource buffer, LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm) {
        return EnvelopmentRenderHelper.wrapBufferIfNeeded(entity, stack, arm == HumanoidArm.LEFT, buffer);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void HnS$finishArmBuffer(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        EnvelopmentRenderHelper.finishRender();
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void HnS$renderWithCustomItemBone(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!stack.isEmpty()) {
            boolean isLeftHand = arm == HumanoidArm.LEFT;
            String boneName = isLeftHand ? "left_item" : "right_item";

            ModelPart itemBone = ModelPartCache.getCachedModelPart(entity, boneName);
            if (itemBone != null) {
                ci.cancel();
                poseStack.pushPose();
                
                // Apply the custom item bone transformation instead of the arm's translation
                itemBone.translateAndRotate(poseStack);
                poseStack.scale(itemBone.xScale, itemBone.yScale, itemBone.zScale);
                
                // Apply standard Vanilla item offsets so it matches exactly how right_arm expects it
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.translate((float) (isLeftHand ? -1 : 1) / 16.0F, 0.125F, -0.625F);
                
                boolean isFirstPerson = !InventoryRenderFlag.isRenderingInventory
                        && !ShaderHelper.isShadowPass()
                        && entity == Minecraft.getInstance().player
                        && (FirstPersonMode.isFirstPersonPass() || Minecraft.getInstance().options.getCameraType().isFirstPerson());
                WeaponRenderTransformHelper.applyTransforms(entity, stack, isLeftHand, poseStack, isFirstPerson);

                boolean isAttacking = (entity == Minecraft.getInstance().player) && BladeTracker.isEffectivelyAttacking();
                if (!isAttacking) {
                    WeaponMotionMathHelper.captureMotionTrail(entity, stack, isLeftHand, displayContext, poseStack, false);
                }

                MultiBufferSource effectiveBuffer = EnvelopmentRenderHelper.wrapBufferIfNeeded(entity, stack, isLeftHand, buffer);

                Minecraft.getInstance().getItemRenderer().renderStatic(
                        entity, 
                        stack, 
                        displayContext, 
                        isLeftHand, 
                        poseStack, 
                        effectiveBuffer, 
                        entity.level(), 
                        packedLight, 
                        OverlayTexture.NO_OVERLAY, 
                        entity.getId() + displayContext.ordinal()
                );
                EnvelopmentRenderHelper.finishRender();
                
                poseStack.popPose();
            }
        }
    }
}