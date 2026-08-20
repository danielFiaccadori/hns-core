package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, HackersAndSlashers.MODID);

    public static final Supplier<SimpleParticleType> RIGHTSWING = PARTICLES.register(
            "rightswing",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> ACTION_SMOKE = PARTICLES.register(
            "action_smoke",
            () -> new SimpleParticleType(true)
    );

    // CRITICAL HIT PARTICLES

    public static final Supplier<SimpleParticleType> CRIT_GENERIC = PARTICLES.register(
            "crit_generic",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> ATTACK_SPARK_CRIT_GENERIC = PARTICLES.register(
            "attack_spark_crit_generic",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> CRIT_MAGIC = PARTICLES.register(
            "crit_magic",
            () -> new SimpleParticleType(true)
    );

    // PLAYER_ASSISTANCE PARTICLES

    public static final Supplier<SimpleParticleType> POWER_ATTACK_CHARGE = PARTICLES.register(
            "power_attack_charge",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> ATTACK_SPARK = PARTICLES.register(
            "attack_spark",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> HEAVY_ATTACK_SPARK = PARTICLES.register(
            "heavy_attack_spark",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> SHOCKWAVE = PARTICLES.register(
            "shockwave",
            () -> new SimpleParticleType(true)
    );

    public static final Supplier<SimpleParticleType> STAGGER_INDICATOR = PARTICLES.register(
            "stagger_indicator",
            () -> new SimpleParticleType(true)
    );

    public static void register(IEventBus eventBus) {
        PARTICLES.register(eventBus);
    }

}
