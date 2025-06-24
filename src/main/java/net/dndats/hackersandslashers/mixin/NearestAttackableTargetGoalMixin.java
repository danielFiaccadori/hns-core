package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(NearestAttackableTargetGoal.class)
public abstract class NearestAttackableTargetGoalMixin extends TargetGoalMixin {

    @Shadow
    @Nullable
    protected LivingEntity target;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void HnS$CanUse(CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            if (target instanceof Player player) {
                double alertLevel = EntityHelper.getSightLevel(player, super.mob);
                if (alertLevel < 90) {
                    cir.setReturnValue(false);
                }
            }
        }
    }

}
