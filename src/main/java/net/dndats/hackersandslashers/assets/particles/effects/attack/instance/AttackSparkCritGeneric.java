package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class AttackSparkCritGeneric extends TextureSheetParticle {

    private final SpriteSet spriteSet;
    private float sparkLength;
    private float sparkWidth;

    public AttackSparkCritGeneric(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
        super(world, x, y, z);
        this.spriteSet = spriteSet;

        float randomSizeFactor = 0.7F + this.random.nextFloat() * 0.4F;

        this.setSize(0.1F * randomSizeFactor, 0.1F * randomSizeFactor);
        this.quadSize = 0.175F * randomSizeFactor;
        this.lifetime = 7 + this.random.nextInt(7); // Lifetime between 12 and 20 ticks

        this.gravity = 0.08F; // Slightly lower gravity to keep it floating longer
        this.hasPhysics = false;

        // More aggressive movement spread
        double spread = 0.7;
        this.xd = (this.random.nextDouble() - 0.5) * spread;
        this.yd = (this.random.nextDouble() - 0.5) * spread;
        this.zd = (this.random.nextDouble() - 0.5) * spread;

        this.sparkLength = 0.5F + this.random.nextFloat() * 0.2F;
        this.sparkWidth = 0.25F;

        // Slightly randomized "critical spark" color variations
        this.rCol = 0.9F + this.random.nextFloat() * 0.1F;  // Brighter white range
        this.gCol = 0.9F + this.random.nextFloat() * 0.1F;
        this.bCol = 1.0F;  // Keeps a blue tint for the "magical" effect

        // Randomly pick a sprite (if multiple textures are available)
        this.pickSprite(spriteSet);
    }

    @Override
    public void render(@NotNull VertexConsumer vertexConsumer, Camera camera, float partialTick) {
        Vec3 camPos = camera.getPosition();
        float particleX = (float)(Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float particleY = (float)(Mth.lerp(partialTick, this.yo, this.y) - camPos.y());
        float particleZ = (float)(Mth.lerp(partialTick, this.zo, this.z) - camPos.z());

        Vector3f velDir = new Vector3f((float)this.xd, (float)this.yd, (float)this.zd);
        if (velDir.lengthSquared() < 0.0001f) {
            return;
        }
        velDir.normalize();

        Vector3f sideDir = new Vector3f();
        velDir.cross(camera.getUpVector(), sideDir);

        if (sideDir.lengthSquared() < 0.0001f) {
            velDir.cross(camera.getLookVector(), sideDir);
        }
        sideDir.normalize();

        float halfLength = this.sparkLength * 0.5f;
        float halfWidth = this.sparkWidth * 0.5f;

        Vector3f lengthOffset = new Vector3f(velDir).mul(halfLength);
        Vector3f widthOffset = new Vector3f(sideDir).mul(halfWidth);

        Vector3f v1 = new Vector3f(lengthOffset).add(widthOffset);
        Vector3f v2 = new Vector3f(lengthOffset).sub(widthOffset);
        Vector3f v3 = new Vector3f(lengthOffset).negate().sub(widthOffset);
        Vector3f v4 = new Vector3f(lengthOffset).negate().add(widthOffset);

        float ageRatio = (float)this.age / (float)this.lifetime;
        float alpha = 1.0f - Mth.clamp(ageRatio, 0.0f, 1.0f);
        int light = this.getLightColor(partialTick);

        vertexConsumer.addVertex(particleX + v3.x, particleY + v3.y, particleZ + v3.z).setUv(this.getU0(), this.getV1()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + v4.x, particleY + v4.y, particleZ + v4.z).setUv(this.getU1(), this.getV1()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + v1.x, particleY + v1.y, particleZ + v1.z).setUv(this.getU1(), this.getV0()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + v2.x, particleY + v2.y, particleZ + v2.z).setUv(this.getU0(), this.getV0()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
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
