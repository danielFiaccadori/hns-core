package net.dndats.hackersandslashers.assets.effects.instance;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

public class Stagger extends MobEffect {

    /**
    * This class represents the stun effect and it's basic logic
    */

    public Stagger() {
        super(MobEffectCategory.HARMFUL, -1);
    }

    @Override
    public void onEffectStarted(@NotNull LivingEntity entity, int amplifier) {
        super.onEffectStarted(entity, amplifier);
        if (entity instanceof Player player) {
            PlayerHelper.addStunModifiers(player);
        } else  {
            EntityHelper.addStunModifiers(entity);
        }
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }

}
