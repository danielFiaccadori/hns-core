package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;
import net.dndats.hackersandslashers.config.ClientConfig;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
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

    private float sparkLength;
    private float sparkWidth;

    private final float baseSkew;
    private final float topSkew;
    
    private float fadeProgress = 0.0F;

    public AttackSpark(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
        super(world, x, y, z);

        float randomSizeFactor = 0.4F + this.random.nextFloat() * 0.3F;

        this.roll = 0.0F;
        this.oRoll = 0.0F;

        this.setSize(0.075F * randomSizeFactor, 0.075F * randomSizeFactor);
        this.quadSize = 0.1F * randomSizeFactor;

        this.lifetime = 40; // Max lifetime fallback

        this.gravity = 0.0F;
        this.hasPhysics = false;

        double spread = 0.7;

        double speedFactor = 0.6;

        this.xd = (vx + (this.random.nextDouble() - 0.5) * spread) * speedFactor;
        this.yd = (vy + (this.random.nextDouble() - 0.5) * spread) * speedFactor;
        this.zd = (vz + (this.random.nextDouble() - 0.5) * spread) * speedFactor;

        if (vy > 0.3) {
            this.xd = (this.random.nextDouble() - 0.5) * 0.6 * speedFactor;
            this.zd = (this.random.nextDouble() - 0.5) * 0.6 * speedFactor;
        }

        this.sparkLength = 0.3F + this.random.nextFloat() * 0.2F;
        this.sparkWidth = 0.075F + this.random.nextFloat() * 0.1F;

        this.baseSkew = (this.random.nextFloat() - 0.5F) * 0.5F;
        this.topSkew = (this.random.nextFloat() - 0.5F) * 0.5F;

        int colorValue = ClientConfig.DAMAGE_FLASH_DEFAULT.get();
        float baseR = ((colorValue >> 16) & 0xFF) / 255.0F;
        float baseG = ((colorValue >> 8) & 0xFF) / 255.0F;
        float baseB = (colorValue & 0xFF) / 255.0F;

        float colorVariation = this.random.nextFloat() * 0.3F;
        this.rCol = Math.min(1.0F, baseR + colorVariation);
        this.gCol = Math.min(1.0F, baseG + colorVariation);
        this.bCol = Math.min(1.0F, baseB + colorVariation);

        this.pickSprite(spriteSet);
    }

    @Override
    public void render(@NotNull VertexConsumer vertexConsumer, Camera camera, float partialTick) {
        Vec3 camPos = camera.getPosition();
        float particleX = (float)(Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float particleY = (float)(Mth.lerp(partialTick, this.yo, this.y) - camPos.y());
        float particleZ = (float)(Mth.lerp(partialTick, this.zo, this.z) - camPos.z());

        Quaternionf billboardRotation = new Quaternionf(camera.rotation());

        Vector3f velDir = new Vector3f((float)this.xd, (float)this.yd, (float)this.zd);
        if (velDir.lengthSquared() > 0.00001f) {
            Quaternionf inverseCamRotation = new Quaternionf(billboardRotation).invert();
            velDir.rotate(inverseCamRotation);

            float angle = (float)Mth.atan2(velDir.y, velDir.x);
            billboardRotation.rotateZ(angle - (float)(Math.PI / 2.0));
        }

        float currentRoll = Mth.lerp(partialTick, this.oRoll, this.roll);
        if(currentRoll != 0.0f) {
            billboardRotation.rotateZ(currentRoll);
        }

        // Use fadeProgress for fade out
        float currentFade = this.fadeProgress; 
        float scale = 1.0F - (currentFade * 0.5f); // Optional: shrink slightly while fading

        float halfWidth = (this.sparkWidth / 2.0f) * scale;
        float halfLength = (this.sparkLength / 2.0f) * scale;

        Vector3f[] vertices = new Vector3f[]{
                new Vector3f(-halfWidth + (halfWidth * baseSkew), -halfLength, 0.0f),
                new Vector3f( halfWidth + (halfWidth * baseSkew), -halfLength, 0.0f),
                new Vector3f( halfWidth + (halfWidth * topSkew),   halfLength, 0.0f),
                new Vector3f(-halfWidth + (halfWidth * topSkew),   halfLength, 0.0f)
        };

        for (Vector3f vertex : vertices) {
            vertex.rotate(billboardRotation);
        }

        float alpha = Mth.clamp(1.0F - currentFade, 0.0F, 1.0F);

        int light = this.getLightColor(partialTick);

        vertexConsumer.addVertex(particleX + vertices[0].x, particleY + vertices[0].y, particleZ + vertices[0].z).setUv(this.getU0(), this.getV1()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + vertices[1].x, particleY + vertices[1].y, particleZ + vertices[1].z).setUv(this.getU1(), this.getV1()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + vertices[2].x, particleY + vertices[2].y, particleZ + vertices[2].z).setUv(this.getU1(), this.getV0()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        vertexConsumer.addVertex(particleX + vertices[3].x, particleY + vertices[3].y, particleZ + vertices[3].z).setUv(this.getU0(), this.getV0()).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
    }

    @Override
    public int getLightColor(float partialTick) {
        return 15728880;
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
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

        float dynamicDamping = 0.82f;

        this.xd *= dynamicDamping;
        this.yd *= dynamicDamping;
        this.zd *= dynamicDamping;

        if (this.sparkLength > this.sparkWidth) {
            // Reduce length quickly to become square
            this.sparkLength = Math.max(this.sparkWidth, this.sparkLength - 0.06f);
            this.sparkWidth *= 0.98f; // Optional: slight width reduction
        } else {
            // Once it is square, start fading out
            this.fadeProgress += 0.15f; // Fades out over roughly 7 ticks
            if (this.fadeProgress >= 1.0f) {
                this.remove();
            }
        }
    }
}