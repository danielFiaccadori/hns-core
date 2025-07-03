package net.dndats.hackersandslashers.mixin.accessor;

import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RangedCrossbowAttackGoal.class)
public interface RangedCrossbowAttackAccessor {

    @Accessor("attackRadiusSqr")
    float getOriginalAttackRadiusSqr();

}
