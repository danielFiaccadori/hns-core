package net.dndats.hackersandslashers.mixin.accessor;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface AttackStrengthAccessor {

    @Accessor("attackStrengthTicker")
    int getAttackStrengthTicker();

    @Accessor("attackStrengthTicker")
    void setAttackStrengthTicker(int value);

}
