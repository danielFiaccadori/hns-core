package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RangedAttackGoal.class)
public abstract class RangedAttackGoalMixin {

    @Shadow
    @Final
    private Mob mob;

    @Redirect(method = "tick",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/ai/goal/RangedAttackGoal;attackRadiusSqr:F", opcode = Opcodes.GETFIELD))
    private float HnS$getModifiedAttackRadiusSqr(RangedAttackGoal instance) {
        double finalRange = DatapackHelper.getMobRangedAttackRange(this.mob, instance);
        return (float)(finalRange * finalRange);
    }

    @Redirect(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/world/entity/ai/goal/RangedAttackGoal;attackRadius:F",
                    opcode = Opcodes.GETFIELD
            )
    )
    private float HnS$getModifiedAttackRadius(RangedAttackGoal instance) {
        return (float) DatapackHelper.getMobRangedAttackRange(this.mob, instance);
    }

}
