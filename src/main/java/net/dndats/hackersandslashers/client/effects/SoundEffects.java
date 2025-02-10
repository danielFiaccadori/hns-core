package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.concurrent.ThreadLocalRandom;

public class SoundEffects {

    /**
     * These methods are responsible to call sounds easier.
     * @param entity Every method takes an Entity to play the sound.
     */

    public static void playCriticalSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static void playParrySound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                ModSounds.PLAYER_PARRY.get(),
                SoundSource.PLAYERS, 1.0F, (float)ThreadLocalRandom.current().nextDouble(0.9, 1.1)
        );
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }

    public static void playBashSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }

    public static void playBashSwingSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }


    public static void playParrySwingSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }

}
