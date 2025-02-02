package net.dndats.hackersandslashers.assets.effects.instance;

import net.dndats.hackersandslashers.client.effects.VisualEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

public class Stun extends MobEffect {

    /**
    * This class represents the stun effect and it's basic logic
    */

    public Stun() {
        super(MobEffectCategory.HARMFUL, -1);
    }

    @Override
    public void onEffectStarted(@NotNull LivingEntity entity, int amplifier) {
        super.onEffectStarted(entity, amplifier);
        VisualEffects.spawnStunParticle(entity.level(),
                entity.getX(),
                entity.getEyeY() + 1,
                entity.getZ());
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
        }
    }

    @Override
    public boolean applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (entity instanceof Player player) {
            player.setDeltaMovement(0, 0, 0);
        }
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }

}
