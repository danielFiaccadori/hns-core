package net.dndats.hackersandslashers.assets.effects.instance;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class Flinch extends MobEffect {

    public Flinch() {
        super(MobEffectCategory.HARMFUL, -1);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }
}
