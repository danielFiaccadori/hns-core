package net.dndats.hackersandslashers.assets.particles.effects.stun.providers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.particles.effects.stun.instance.StaggerIndicator;
import net.dndats.hackersandslashers.common.setup.ModParticles;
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
public class StaggerIndicatorProvider implements ParticleProvider<SimpleParticleType> {

    public static SpriteSet SPRITE_SET;
    private final SpriteSet spriteSet;

    public StaggerIndicatorProvider(SpriteSet spriteSet) {
        this.spriteSet = spriteSet;
        StaggerIndicatorProvider.SPRITE_SET = spriteSet;
    }

    @Override
    public @Nullable Particle createParticle(@NotNull SimpleParticleType typeIn, @NotNull ClientLevel worldIn, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        return new StaggerIndicator(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, this.spriteSet, null);
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.STAGGER_INDICATOR.get(), StaggerIndicatorProvider::new);
    }

}
