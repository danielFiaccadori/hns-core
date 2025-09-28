package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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