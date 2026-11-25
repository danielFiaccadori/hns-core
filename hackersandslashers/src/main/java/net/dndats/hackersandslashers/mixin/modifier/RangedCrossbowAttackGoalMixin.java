package net.dndats.hackersandslashers.mixin.modifier;

import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RangedCrossbowAttackGoal.class)
public abstract class RangedCrossbowAttackGoalMixin {

    @Shadow
    @Final
    private Mob mob;

    @Redirect(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/ai/goal/RangedCrossbowAttackGoal;attackRadiusSqr:F", opcode = Opcodes.GETFIELD))
    private float HnS$getModifiedAttackRadiusSqr(RangedCrossbowAttackGoal<?> instance) {
        double finalRange = DatapackHelper.getMobRangedAttackRange(this.mob, instance);
        return (float)(finalRange * finalRange);
    }

}
