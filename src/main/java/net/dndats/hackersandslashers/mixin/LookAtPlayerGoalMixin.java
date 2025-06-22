package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LookAtPlayerGoal.class)
public abstract class LookAtPlayerGoalMixin {

    @Shadow
    protected Entity lookAt;

    @Final
    @Shadow
    protected Mob mob;

    @Final
    @Shadow
    protected Class<? extends Player> lookAtType;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    public void hackers_and_slashers$canUse(CallbackInfoReturnable<Boolean> cir) {
        if (HackersAndSlashers.serverConfig.enable_stealth_system) {
            if (this.lookAt instanceof Player player) {
                if (this.lookAtType == Player.class && (EntityHelper.getSightLevel(player, mob) < 40) && PlayerHelper.getVisibilityLevel((Player) lookAt) < 40) {
                    cir.setReturnValue(false);
                    cir.cancel();
                    return;
                }
            }
        } else {
            return;
        }
    }

}
