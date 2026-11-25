package net.dndats.hackersandslashers.mixin.modifier;

import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RangedAttackGoal.class)
public interface RangedAttackGoalAccessor {

    @Accessor("attackRadiusSqr")
    float getOriginalAttackRadiusSqr();

}
