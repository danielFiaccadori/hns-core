package net.dndats.hackersandslashers.assets;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakAttackLogic;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.minecraft.core.registries.BuiltInRegistries;


public class SoundEffects {

    /**
     * These methods are responsible to call sounds easier.
     * @param entity Every method takes an Entity to play the sound.
     */

    public static void playCriticalSound(LivingEntity entity, AbstractCriticalHit type) {
        if (ServerConfig.ENABLE_CUSTOM_CRITICAL_SOUNDS.get()) {
            if (type instanceof SneakAttackLogic) {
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

    /**
     * Plays the critical hit sound effect for script-triggered critical strikes.
     *
     * @param entity Target entity at whose position the sound plays.
     */
    public static void playScriptCriticalSound(LivingEntity entity) {
        if (entity == null || entity.level() == null) {
            return;
        }
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static void playGroundImpactSound(LivingEntity entity, BlockPos pos, List<SoundLayer> impactSounds) {
        SoundEvent defaultSound = ModSounds.GROUND_IMPACT.get();
        entity.level().playSound(null,
                pos,
                defaultSound,
                SoundSource.PLAYERS, 0.5F, (float)ThreadLocalRandom.current().nextDouble(1, 1.1)
        );

        if (impactSounds != null) {
            float basePitch = 1.0f + (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.2f;
            for (SoundLayer layer : impactSounds) {
                if (layer.sound != null && !layer.sound.isEmpty()) {
                    ResourceLocation id = ResourceLocation.parse(layer.sound);
                    SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.getOptional(id).orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
                    entity.level().playSound(null,
                            pos,
                            soundEvent,
                            SoundSource.PLAYERS, layer.volume * 0.5F, basePitch * layer.pitch
                    );
                }
            }
        }
    }

    public static void playDamageImpactSound(LivingEntity entity) {
        List<SoundLayer> impactSounds = AttackContext.getCurrentImpactSounds();
        
        if (impactSounds != null) {
            float basePitch = 1.0f + (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.2f;
            for (SoundLayer layer : impactSounds) {
                if (layer.sound != null && !layer.sound.isEmpty()) {
                    ResourceLocation id = ResourceLocation.parse(layer.sound);
                    SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.getOptional(id).orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
                    
                    entity.level().playSound(null,
                            entity.blockPosition(),
                            soundEvent,
                            SoundSource.PLAYERS, layer.volume * 0.5F, basePitch * layer.pitch
                    );
                }
            }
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

    public static void playBlockSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS, 0.5F, 1.0F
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
                SoundEvents.WOLF_ARMOR_DAMAGE,
                SoundSource.PLAYERS, 0.25F, (float) ThreadLocalRandom.current().nextDouble(1, 1.5)
        );
        Optional<Holder<SoundEvent>> armorSoundHolder = StealthHelper.getProminentArmorSound(entity);
        float fixedVolume = 0.5f;
        float pitch = 1.0f + (entity.getRandom().nextFloat() - 0.5f) * 0.2f;

        armorSoundHolder.ifPresent(soundEventHolder -> entity.level().playSound(null,
                entity.blockPosition(),
                soundEventHolder.value(),
                SoundSource.PLAYERS, fixedVolume, pitch
        ));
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

    public static void playPlayerRollSound(LivingEntity entity) {
        if (entity.isInWater()) {
            entity.level().playSound(null,
                    entity.blockPosition(),
                    SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                    SoundSource.PLAYERS, 1.5F, 1.0F
            );
        } else {
            entity.level().playSound(null,
                    entity.blockPosition(),
                    ModSounds.PLAYER_ROLL.get(),
                    SoundSource.PLAYERS, 1.5F, 1.0F
            );
        }
    }

    public static void playBreakFreeSound(LivingEntity entity) {
        entity.level().playSound(null,
                entity.blockPosition(),
                SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 0.75F, 1.2F
        );
    }

}
