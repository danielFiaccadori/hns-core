package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(TargetGoal.class)
public abstract class TargetGoalMixin {

    @Final
    @Shadow
    protected Mob mob;

    @Unique
    private int hns_unseenTicks;

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void HnS$CanContinueToUse(CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            LivingEntity target = mob.getTarget();

            if (target instanceof Player player) {
                double alertLevel = EntityHelper.getSightLevel(player, mob);

                if (alertLevel >= 90) {
                    this.hns_unseenTicks = 0;
                } else {
                    this.hns_unseenTicks++;
                }

                if (this.hns_unseenTicks > 60) {
                    cir.setReturnValue(false);
                }
            }

        }
    }

    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void HnS$CanAttack(@Nullable LivingEntity potentialTarget, TargetingConditions targetPredicate, CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            if (potentialTarget instanceof Player player) {
                double alertLevel = EntityHelper.getSightLevel(player, mob);
                if (alertLevel < 90) {
                    cir.setReturnValue(false);
                }
            }
        }
    }

    @Inject(method = "getFollowDistance", at = @At("RETURN"), cancellable = true)
    private void HnS$modifyFollowDistance(CallbackInfoReturnable<Double> cir) {
        double originalDistance = cir.getReturnValue();

        double vision = DatapackHelper.getMobVisionRange(this.mob);
        double hearing = DatapackHelper.getMobListeningRange(this.mob);
        double maxPerceptionRange = Math.max(vision, hearing);

        if (maxPerceptionRange > originalDistance) {
            cir.setReturnValue(maxPerceptionRange);
        }
    }

}
