package net.dndats.hackersandslashers.mixin.modifier;

import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RangedBowAttackGoal.class)
public abstract class RangedBowAttackGoalMixin {

    @Shadow
    @Final
    private Mob mob;

    @Redirect(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/ai/goal/RangedBowAttackGoal;attackRadiusSqr:F", opcode = Opcodes.GETFIELD))
    private float HnS$getModifiedAttackRadiusSqr(RangedBowAttackGoal<?> instance) {
        double finalRange = DatapackHelper.getMobRangedAttackRange(this.mob, instance);
        return (float)(finalRange * finalRange);
    }

}
