package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class AttackSpark extends TextureSheetParticle {

    private final SpriteSet spriteSet;

    public AttackSpark(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
        super(world, x, y, z);
        this.spriteSet = spriteSet;

        float randomSizeFactor = 0.6F + this.random.nextFloat() * 0.4F;

        this.setSize(0.1F * randomSizeFactor, 0.1F * randomSizeFactor);
        this.quadSize = 0.175F * randomSizeFactor;
        this.lifetime = 10 + this.random.nextInt(10); // Lifetime between 10 and 20 ticks

        this.gravity = 0.1F;
        this.hasPhysics = false;

        // Randomized velocity spread
        double spread = 0.5;
        this.xd = (this.random.nextDouble() - 0.5) * spread;
        this.yd = (this.random.nextDouble() - 0.5) * spread;
        this.zd = (this.random.nextDouble() - 0.5) * spread;

        // Randomized color variations (slightly different shades)
        this.rCol = 1.0F;
        this.gCol = 0.8F + this.random.nextFloat() * 0.2F; // Slight green variation
        this.bCol = 0.2F + this.random.nextFloat() * 0.3F; // Slight blue variation

        // Randomly pick a sprite (if multiple textures are available)
        this.pickSprite(spriteSet);
    }

    @Override
    public int getLightColor(float partialTick) {
        int baseLight = 15728880;
        float fadeFactor = 1.0f - ((float) this.age / (float) this.lifetime);
        return (int) (baseLight * fadeFactor);
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    @Override
    public void tick() {
        super.tick();

        // Speed up in the first half of its lifetime
        if (this.age < this.lifetime / 2) {
            this.xd *= 1.05;
            this.yd *= 1.05;
            this.zd *= 1.05;
        }

        // Shrink over time
        if (this.age < this.lifetime) {
            this.quadSize *= 1f - ((float) this.age / (float) this.lifetime);
            float progress = (float) this.age / (float) this.lifetime;

            // Rolling effect with variation
            float initialRollSpeed = 10F;
            float finalRollSpeed = 5F;
            float currentRollSpeed = initialRollSpeed + (finalRollSpeed - initialRollSpeed) * progress;
            this.roll += (float) Math.toRadians(currentRollSpeed);
        }
    }
}
