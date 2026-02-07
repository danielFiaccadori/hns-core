package net.dndats.hackersandslashers.mixin.player;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponColorCache;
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
    private void HnS$captureThirdPersonTrail(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        boolean isAttacking;
        boolean isAttackOffhand;

        if (entity == Minecraft.getInstance().player) {
            isAttacking = BladeTracker.isEffectivelyAttacking();
            isAttackOffhand = PlayerHelper.wasLastAttackLeftHanded((Player) entity);

            if (!isAttacking) return;

            boolean isRenderArmLeft = (arm == HumanoidArm.LEFT);

            boolean attackShouldBeLeft = isAttackOffhand;

            if (isRenderArmLeft != attackShouldBeLeft) {
                return;
            }

            var override = ItemHelper.resolvePresetStats(stack);
            if (override != null && override.visuals != null) {

                BladeTracker.SwingDirection swingDirection = BladeTracker.getCurrentSwingDirection();
                BladeTracker.AttackShape attackShape = BladeTracker.getCurrentAttackShape();

                if (attackShape == BladeTracker.AttackShape.SWING || attackShape == BladeTracker.AttackShape.OVERHEAD) {
                    boolean isTrailMirrored = !swingDirection.equals(BladeTracker.SwingDirection.RIGHT);

                    Vector3f jsonStart = override.visuals.getTrailStart();
                    Vector3f jsonEnd = override.visuals.getTrailEnd();

                    Matrix4f matrix = poseStack.last().pose();

                    Vector4f startRel = new Vector4f(jsonStart, 1.0f).mul(matrix);
                    Vector4f endRel = new Vector4f(jsonEnd, 1.0f).mul(matrix);

                    Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

                    Vector3f worldStart = new Vector3f(startRel.x, startRel.y, startRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    Vector3f worldEnd = new Vector3f(endRel.x, endRel.y, endRel.z)
                            .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);

                    int weaponColor = WeaponColorCache.getItemColor(stack);

                    long baseLifetime = 50L;
                    float speedFactor;
                    double attackSpeedAttribute = entity.getAttributeValue(Attributes.ATTACK_SPEED);

                    speedFactor = (float) (attackSpeedAttribute / 4.0);
                    long dynamicLifetime = (long) (baseLifetime / speedFactor);
                    dynamicLifetime += 100L;

                    TrailSystem.recordPoint(entity.getId(), worldStart, worldEnd, weaponColor, isTrailMirrored, dynamicLifetime);
                }
            }
        }
    }

}
