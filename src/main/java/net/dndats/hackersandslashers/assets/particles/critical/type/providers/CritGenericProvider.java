package net.dndats.hackersandslashers.assets.particles.critical.type.providers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class CritGenericProvider implements ParticleProvider<SimpleParticleType> {

    public static SpriteSet SPRITE_SET;
    private final SpriteSet spriteSet;

    public CritGenericProvider(SpriteSet spriteSet) {
        this.spriteSet = spriteSet;
        CritGenericProvider.SPRITE_SET = spriteSet;
    }

    @Override
    public @Nullable Particle createParticle(@NotNull SimpleParticleType typeIn, @NotNull ClientLevel worldIn, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        return new CritGeneric(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, this.spriteSet, null);
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        HackersAndSlashers.LOGGER.info("Registering particle: Crit generic");
        event.registerSpriteSet(ModParticles.CRIT_GENERIC.get(), CritGenericProvider::new);
    }

}
