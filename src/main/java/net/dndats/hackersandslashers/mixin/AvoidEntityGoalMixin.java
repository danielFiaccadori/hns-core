package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvoidEntityGoal.class)
public abstract class AvoidEntityGoalMixin {

    @Shadow
    protected LivingEntity toAvoid;

    @Shadow @Final protected PathfinderMob mob;

    @Inject(
            method = "canUse",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/util/DefaultRandomPos;getPosAway(Lnet/minecraft/world/entity/PathfinderMob;IILnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"
            ),
            cancellable = true
    )
    public void hackers_and_slashers$interruptBasedOnStealth(CallbackInfoReturnable<Boolean> cir) {
        if (!HackersAndSlashers.serverConfig.enable_stealth_system) {
            return;
        }

        if (this.toAvoid instanceof Player player) {
            double mobAlert = EntityHelper.getSightLevel(player, this.mob);
            double playerVisibility = PlayerHelper.getVisibilityLevel(player);

            if (mobAlert < 40 && playerVisibility < 40) {
                cir.setReturnValue(false);
            }
        }
    }
}