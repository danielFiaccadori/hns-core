package net.dndats.hackersandslashers.client.effects;

import net.dndats.api.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakyAttackLogic;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.concurrent.ThreadLocalRandom;

public class SoundEffects {

    /**
     * These methods are responsible to call sounds easier.
     * @param entity Every method takes an Entity to play the sound.
     */

    public static void playCriticalSound(LivingEntity entity, AbstractCriticalHit type) {
        if (HackersAndSlashers.serverConfig.enable_custom_critical_sounds) {
            if (type instanceof SneakyAttackLogic) {
                entity.level().playSound(null,
                        entity.blockPosition(),
                        ModSounds.PLAYER_SNEAKY_ATTACK_CRIT.get(),
                        SoundSource.PLAYERS, 0.5F, (float) ThreadLocalRandom.current().nextDouble(0.9, 1.1));
            }
            if (type instanceof HeadshotLogic) {
                entity.level().playSound(null,
                        entity.blockPosition(),
                        ModSounds.PLAYER_HEADSHOT_CRIT.get(),
                        SoundSource.PLAYERS, 1.0F, (float) ThreadLocalRandom.current().nextDouble(0.9, 1.1));
            }
            if (type instanceof RiposteLogic) {
                entity.level().playSound(null,
                        entity.blockPosition(),
                        ModSounds.PLAYER_RIPOSTE_CRIT.get(),
                        SoundSource.PLAYERS, 1.0F, (float) ThreadLocalRandom.current().nextDouble(0.9, 1.1));
            }
        } else {
            entity.level().playSound(null,
                    entity.blockPosition(),
                    SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    public static void playParrySound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                ModSounds.PLAYER_PARRY.get(),
                SoundSource.PLAYERS, 0.75F, (float)ThreadLocalRandom.current().nextDouble(0.9, 1.1)
        );
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }

    public static void playParryFailSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.SHIELD_BREAK,
                SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }

    public static void playArmorImpactSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                ModSounds.ARMOR_IMPACT.get(),
                SoundSource.PLAYERS, 1.0F, (float) ThreadLocalRandom.current().nextDouble(1, 1.5)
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
