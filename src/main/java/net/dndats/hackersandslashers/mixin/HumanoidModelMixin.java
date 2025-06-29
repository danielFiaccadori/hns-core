package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {

    @Final
    @Shadow
    public ModelPart body;

    @Final
    @Shadow
    public ModelPart head;

    @Final
    @Shadow
    public ModelPart rightArm;

    @Final
    @Shadow
    public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void HnS$addSneakSprintPose(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof Player player) {
            if (PlayerHelper.hasSneakSprintModifier(player)) {
                this.body.y += 1.2F;

                this.rightArm.xRot -= 0.5F;
                this.leftArm.xRot -= 0.5F;

                this.rightArm.zRot += 0.1F;
                this.leftArm.zRot -= 0.1F;
            }
        }
    }

}
