package net.dndats.hackersandslashers.mixin.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponColorCache;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin {

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void HnS$captureWeaponPosition(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        if (entity == Minecraft.getInstance().player) {

            if (stack.isEmpty()) return;

            boolean isRenderMainHand = (stack == entity.getMainHandItem());
            boolean isRenderOffHand = (stack == entity.getOffhandItem());

            if (!isRenderMainHand && !isRenderOffHand) return;

            try {
                Matrix4f matrix = poseStack.last().pose();
                Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                float offsetUp = 0.5f;

                var override = ItemHelper.resolvePresetStats(stack);
                if (override != null && override.visuals != null) {
                    Vector3f start = override.visuals.getTrailStart();
                    Vector3f end = override.visuals.getTrailEnd();
                    if (start != null && end != null) {
                        offsetUp = (start.y + end.y) / 2.0f;
                    }
                }

                Vector4f centerPos = new Vector4f(0.0f, offsetUp, 0.0f, 1.0f).mul(matrix);

                if (isRenderMainHand) {
                    BladeTracker.currentMainHandWeaponTipPosition.set(
                            centerPos.x + (float)cameraPos.x,
                            centerPos.y + (float)cameraPos.y,
                            centerPos.z + (float)cameraPos.z
                    );
                } else if (isRenderOffHand) {
                    BladeTracker.currentOffhandWeaponTipPosition.set(
                            centerPos.x + (float)cameraPos.x,
                            centerPos.y + (float)cameraPos.y,
                            centerPos.z + (float)cameraPos.z
                    );
                }
            } catch (Exception e) {
                FancyLogger.log(e);
            }
        }
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void HnS$captureThirdPersonTrail(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        if (entity instanceof Player player) {

            boolean isAttacking = false;
            boolean isAttackOffhand = false;
            BladeTracker.SwingDirection swingDirection = BladeTracker.SwingDirection.ANY;
            BladeTracker.AttackShape attackShape = BladeTracker.AttackShape.NONE;

            if (player == Minecraft.getInstance().player) {
                isAttacking = BladeTracker.isEffectivelyAttacking();
                isAttackOffhand = PlayerHelper.wasLastAttackLeftHanded(player);
                swingDirection = BladeTracker.getCurrentSwingDirection();
                attackShape = BladeTracker.getCurrentAttackShape();
            } else {
                RemoteAttackManager.RemoteTrail info = RemoteAttackManager.getTrail(player.getId());

                if (info != null && info.warmupLeft <= 0 && info.ticksLeft > 0) {
                    isAttacking = true;
                    isAttackOffhand = info.isOffhand;
                    swingDirection = info.direction;
                    attackShape = info.shape;
                }
            }

            if (!isAttacking) return;

            boolean isRenderArmLeft = (arm == HumanoidArm.LEFT);

            var currentStep = PlayerHelper.lastComboStep(player);
            boolean isBothHands = false;

            if (currentStep != null && currentStep.usedHand != null) {
                isBothHands = currentStep.usedHand.equals(UsedHand.BOTH);
            }

            if (!isBothHands && (isRenderArmLeft != isAttackOffhand)) {
                return;
            }

            var override = ItemHelper.resolvePresetStats(stack);
            if (override != null && override.visuals != null) {

                if (attackShape == BladeTracker.AttackShape.SWING || attackShape == BladeTracker.AttackShape.OVERHEAD) {

                    boolean isTrailMirrored = !swingDirection.equals(BladeTracker.SwingDirection.RIGHT);
                    if (isBothHands && isRenderArmLeft) {
                        isTrailMirrored = !isTrailMirrored;
                    }

                    BladeTracker.AttackShape currentShape = BladeTracker.getCurrentAttackShape();
                    if (currentShape == BladeTracker.AttackShape.NONE) return;

                    Vector3f jsonStart = new Vector3f(0.0f, 0.1f, 0.0f);

                    float hitboxReach = (float) (currentShape.depth * BladeTracker.getCurrentRangeMultiplier());
                    Vector3f jsonEnd = new Vector3f(0.0f, hitboxReach, 0.0f);

                    Matrix4f matrix = poseStack.last().pose();
                    Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                    Vector4f startRel = new Vector4f(jsonStart, 1.0f).mul(matrix);
                    Vector4f endRel = new Vector4f(jsonEnd, 1.0f).mul(matrix);

                    Vector3f worldStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    Vector3f worldEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    int weaponColor = WeaponColorCache.getItemColor(stack);

                    double attackSpeedAttribute = entity.getAttributeValue(Attributes.ATTACK_SPEED);
                    long baseLifetime = 50L;
                    float speedFactor = (float) (attackSpeedAttribute / 4.0);
                    long dynamicLifetime = (long) (baseLifetime / speedFactor);
                    dynamicLifetime += 100L;

                    TrailSystem.recordPoint(entity.getId(), worldStart, worldEnd, weaponColor, isTrailMirrored, dynamicLifetime);
                }
            }
        }
    }

}