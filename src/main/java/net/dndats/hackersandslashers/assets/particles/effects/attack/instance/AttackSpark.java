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
public class AttackSpark extends TextureSheetParticle {

    private final SpriteSet spriteSet;
    private float sparkLength;
    private float sparkWidth;

    public AttackSpark(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
        super(world, x, y, z);
        this.spriteSet = spriteSet;

        float randomSizeFactor = 0.6F + this.random.nextFloat() * 0.4F;

        this.setSize(0.1F * randomSizeFactor, 0.1F * randomSizeFactor);
        this.quadSize = 0.175F * randomSizeFactor;
        this.lifetime = 7 + this.random.nextInt(7); // Lifetime between 10 and 20 ticks

        this.gravity = 0.1F;
        this.hasPhysics = false;

        // Randomized velocity spread
        double spread = 0.5;
        this.xd = (this.random.nextDouble() - 0.5) * spread;
        this.yd = (this.random.nextDouble() - 0.5) * spread;
        this.zd = (this.random.nextDouble() - 0.5) * spread;

        this.sparkLength = 0.5F + this.random.nextFloat() * 0.2F;
        this.sparkWidth = 0.25F;

        // Randomized color variations (slightly different shades)
        this.rCol = 1.0F;
        this.gCol = 0.8F + this.random.nextFloat() * 0.2F; // Slight green variation
        this.bCol = 0.2F + this.random.nextFloat() * 0.3F; // Slight blue variation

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
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.move(this.xd, this.yd, this.zd);

        this.xd *= 0.96;
        this.yd *= 0.96;
        this.zd *= 0.96;

        float progress = (float)this.age / (float)this.lifetime;
        this.sparkLength *= (1.0f - progress * 0.25f);
        this.sparkWidth *= 0.95f;
    }
}
