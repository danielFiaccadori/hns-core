package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.function.BiFunction;

public class VisualEffects {

    /**
     * These methods are responsible to call particle effects easier.
     */

    public static <T extends EntityAttachedSheetParticle> void spawnEntityBoundParticle(
            Entity entity,
            BiFunction<ClientLevel, Entity, T> particleFactory
    ) {
        if (entity == null || !entity.level().isClientSide()) return;
        ClientLevel level = (ClientLevel) entity.level();

        T particle = particleFactory.apply(level, entity);

        Minecraft.getInstance().particleEngine.add(particle);
    }

    public static void spawnCriticalParticle(Level level, double x, double y, double z, DamageSource damageSource) {
        if (damageSource.is(DamageTypes.GENERIC)
                || damageSource.is(DamageTypes.PLAYER_ATTACK)
                || damageSource.is(DamageTypes.ARROW)) {
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ModParticles.CRIT_GENERIC.get(),
                        x, y, z,
                        1,
                        0, 0, 0,
                        0
                );
            } else if (level instanceof ClientLevel clientLevel) {
                clientLevel.addParticle(
                        ModParticles.CRIT_GENERIC.get(),
                        x, y, z,
                        0,
                        0,
                        0
                );
            }
        } else if (damageSource.getClass().getSimpleName().contains("Spell")) {
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ModParticles.CRIT_MAGIC.get(),
                        x, y, z,
                        1,
                        0, 0, 0,
                        0
                );
            } else if (level instanceof ClientLevel clientLevel) {
                clientLevel.addParticle(
                        ModParticles.CRIT_MAGIC.get(),
                        x, y, z,
                        0,
                        0,
                        0
                );
            }
        }
    }

    public static void spawnAttackParticles(Level level, double x, double y, double z, int damageAmount) {
        if (damageAmount > 50) damageAmount = 50;
        if (damageAmount < 10) damageAmount = 10;
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ModParticles.ATTACK_SPARK.get(),
                    x, y, z,
                    damageAmount,
                    0, 0, 0,
                    1.2
            );
        } else if (level instanceof ClientLevel clientLevel) {
            for (int i = 0; i < damageAmount; i++) {
                clientLevel.addParticle(
                        ModParticles.ATTACK_SPARK.get(),
                        x, y, z,
                        (level.random.nextDouble() - 0.5) * 0.5,
                        (level.random.nextDouble() - 0.5) * 0.5,
                        (level.random.nextDouble() - 0.5) * 0.5
                );
            }
        }
    }

    public static void spawnBashParticles(Level level, double x, double y, double z) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.POOF,
                    x, y, z,
                    5,
                    0, 0, 0,
                    0
            );
        } else if (level instanceof ClientLevel clientLevel) {
            for (int i = 0; i < 5; i++) {
                clientLevel.addParticle(
                        ParticleTypes.POOF,
                        x, y, z,
                        0,
                        0,
                        0
                );
            }
        }
    }

    public static void spawnAttackCritParticles(Level level, double x, double y, double z, int damageAmount) {
        // Limit particle spawn limit
        if (damageAmount > 50) damageAmount = 50;
        if (damageAmount < 10) damageAmount = 10;
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ModParticles.ATTACK_SPARK_CRIT_GENERIC.get(),
                    x, y, z,
                    damageAmount,
                    0, 0, 0,
                    1.2
            );
        } else if (level instanceof ClientLevel clientLevel) {
            for (int i = 0; i < damageAmount; i++) {
                clientLevel.addParticle(
                        ModParticles.ATTACK_SPARK_CRIT_GENERIC.get(),
                        x, y, z,
                        (level.random.nextDouble() - 0.5) * 0.5,
                        (level.random.nextDouble() - 0.5) * 0.5,
                        (level.random.nextDouble() - 0.5) * 0.5
                );
            }
        }
    }

    public static void spawnStunParticle(Level level, double x, double y, double z) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ModParticles.STAGGER_INDICATOR.get(),
                    x, y, z, 1,
                    0, 0, 0,
                    0
            );
        } else if (level instanceof ClientLevel clientLevel) {
            clientLevel.addParticle(
                    ModParticles.STAGGER_INDICATOR.get(),
                    x, y, z,
                    0,
                    0,
                    0
            );
        }
    }

}
