package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RangedAttackGoal.class)
public class RangedAttackGoalMixin {

    @Shadow
    @Final
    private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void HnS$onCanUse(CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            LivingEntity target = this.mob.getTarget();

            if (target instanceof Player player) {
                double alertLevel = EntityHelper.getSightLevel(player, this.mob);
                if (alertLevel < 90) {
                    cir.setReturnValue(false);
                }
            }
        }
    }

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void HnS$onCanContinueToUse(CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            LivingEntity target = this.mob.getTarget();

            if (target instanceof Player player) {
                double alertLevel = EntityHelper.getSightLevel(player, this.mob);
                if (alertLevel < 90) {
                    cir.setReturnValue(false);
                }
            }
        }
    }

}
