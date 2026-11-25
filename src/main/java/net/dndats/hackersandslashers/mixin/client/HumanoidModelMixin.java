package net.dndats.hackersandslashers.mixin.client;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.geom.ModelPart;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {

    @Shadow public boolean crouching;
    @Shadow public ModelPart head;
    @Shadow public ModelPart hat;
    @Shadow public ModelPart body;
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightLeg;
    @Shadow public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void hns$disableCrouchWhenAnimating(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player) {
            
            var poseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER);
            var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
            var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
            var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);

            boolean isAnyLayerActive = (poseLayer instanceof PlayerAnimationController pc && pc.isActive())
                    || (attackLayer instanceof PlayerAnimationController ac && ac.isActive())
                    || (actionLayer instanceof PlayerAnimationController actc && actc.isActive())
                    || (defenseLayer instanceof PlayerAnimationController dc && dc.isActive());

            if (isAnyLayerActive) {
                // Desativa a pose visual de agachamento do vanilla para não conflitar com a animação da PAL.
                this.crouching = false;
            }
        }
    }

}
