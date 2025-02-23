package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class AttackSparkCritGeneric extends TextureSheetParticle {

    private final SpriteSet spriteSet;

    public AttackSparkCritGeneric(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
        super(world, x, y, z);
        this.spriteSet = spriteSet;

        float randomSizeFactor = 0.7F + this.random.nextFloat() * 0.4F;

        this.setSize(0.1F * randomSizeFactor, 0.1F * randomSizeFactor);
        this.quadSize = 0.175F * randomSizeFactor;
        this.lifetime = 12 + this.random.nextInt(9); // Lifetime between 12 and 20 ticks

        this.gravity = 0.08F; // Slightly lower gravity to keep it floating longer
        this.hasPhysics = false;

        // More aggressive movement spread
        double spread = 0.7;
        this.xd = (this.random.nextDouble() - 0.5) * spread;
        this.yd = (this.random.nextDouble() - 0.5) * spread;
        this.zd = (this.random.nextDouble() - 0.5) * spread;

        // Slightly randomized "critical spark" color variations
        this.rCol = 0.9F + this.random.nextFloat() * 0.1F;  // Brighter white range
        this.gCol = 0.9F + this.random.nextFloat() * 0.1F;
        this.bCol = 1.0F;  // Keeps a blue tint for the "magical" effect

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

        // Accelerate more aggressively at the start
        if (this.age < this.lifetime / 2) {
            this.xd *= 1.08; // Increased from 1.05 for a sharper "critical" feel
            this.yd *= 1.08;
            this.zd *= 1.08;
        }

        // Shrinking over time
        if (this.age < this.lifetime) {
            this.quadSize *= 1f - ((float) this.age / (float) this.lifetime);
            float progress = (float) this.age / (float) this.lifetime;

            // Faster initial rolling speed for a more intense effect
            float initialRollSpeed = 15F;
            float finalRollSpeed = 7F;
            float currentRollSpeed = initialRollSpeed + (finalRollSpeed - initialRollSpeed) * progress;
            this.roll += (float) Math.toRadians(currentRollSpeed);
        }
    }
}
