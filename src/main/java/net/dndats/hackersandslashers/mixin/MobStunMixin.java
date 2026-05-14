package net.dndats.hackersandslashers.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Mob.class)
public abstract class MobStunMixin {

//    @Unique
//    private boolean HnS$isStunned() {
//        return EntityHelper.isStunned((LivingEntity)(Object)this);
//    }
//
//    @Redirect(
//            method = "serverAiStep",
//            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V", ordinal = 1)
//    )
//    private void HnS$skipTargetTickWhenStunned(GoalSelector selector) {
//        if (!HnS$isStunned()) selector.tick();
//    }

}