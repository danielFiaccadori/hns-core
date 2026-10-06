package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;

import net.dndats.hackersandslashers.config.ClientConfig;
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
import net.dndats.hackersandslashers.assets.particles.ModParticleRenderTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class ParryShockwaveParticle extends TextureSheetParticle {

    private final int segments = 24;
    private final float maxOuterRadius;
    private final float maxThickness;
    private final Quaternionf rotation;

    public ParryShockwaveParticle(ClientLevel world, double x, double y, double z, float maxRadius, float pitch, float yaw, SpriteSet spriteSet) {
        super(world, x, y, z);

        this.lifetime = 5;
        this.maxOuterRadius = Math.min(maxRadius, 25.0F);
        this.maxThickness = this.maxOuterRadius * 0.33F;
        this.gravity = 0.0F;
        this.hasPhysics = false;

        this.rCol = 1.0F;
        this.gCol = 1.0F;
        this.bCol = 1.0F;

        this.rotation = new Quaternionf()
                .rotateY(-yaw * ((float)Math.PI / 180F) + (float)Math.PI)
                .rotateX(-pitch * ((float)Math.PI / 180F))
                .rotateX((float)Math.PI / 2.0f);

        this.pickSprite(spriteSet);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(@NotNull VertexConsumer vertexConsumer, Camera camera, float partialTick) {
        Vec3 camPos = camera.getPosition();
        float px = (float)(Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float py = (float)(Mth.lerp(partialTick, this.yo, this.y) - camPos.y());
        float pz = (float)(Mth.lerp(partialTick, this.zo, this.z) - camPos.z());

        float progress = ((float)this.age + partialTick) / (float)this.lifetime;
        float alpha = 0.4F * (1.0F - (progress * progress));

        float easedOutProgress = (float) (1.0 - Math.pow(1.0 - progress, 3));
        float smoothOuterRadius = 0.5f + (maxOuterRadius - 0.5f) * easedOutProgress;
        float currentThickness = maxThickness * (1.0f - progress);
        float smoothInnerRadius = Math.max(0.0f, smoothOuterRadius - currentThickness);

        int light = this.getLightColor(partialTick);
        float u0 = this.getU0();
        float u1 = this.getU1();
        float v0 = this.getV0();
        float v1 = this.getV1();

        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * 2 * Math.PI / segments);
            float angle2 = (float) ((i + 1) * 2 * Math.PI / segments);

            float x1_out = Mth.cos(angle1) * smoothOuterRadius;
            float z1_out = Mth.sin(angle1) * smoothOuterRadius;
            float x1_in  = Mth.cos(angle1) * smoothInnerRadius;
            float z1_in  = Mth.sin(angle1) * smoothInnerRadius;

            float x2_out = Mth.cos(angle2) * smoothOuterRadius;
            float z2_out = Mth.sin(angle2) * smoothOuterRadius;
            float x2_in  = Mth.cos(angle2) * smoothInnerRadius;
            float z2_in  = Mth.sin(angle2) * smoothInnerRadius;

            float u_x1_out = Mth.lerp(0.5f + (x1_out / this.maxOuterRadius) * 0.5f, u0, u1);
            float v_z1_out = Mth.lerp(0.5f + (z1_out / this.maxOuterRadius) * 0.5f, v0, v1);
            
            float u_x1_in = Mth.lerp(0.5f + (x1_in / this.maxOuterRadius) * 0.5f, u0, u1);
            float v_z1_in = Mth.lerp(0.5f + (z1_in / this.maxOuterRadius) * 0.5f, v0, v1);
            
            float u_x2_out = Mth.lerp(0.5f + (x2_out / this.maxOuterRadius) * 0.5f, u0, u1);
            float v_z2_out = Mth.lerp(0.5f + (z2_out / this.maxOuterRadius) * 0.5f, v0, v1);
            
            float u_x2_in = Mth.lerp(0.5f + (x2_in / this.maxOuterRadius) * 0.5f, u0, u1);
            float v_z2_in = Mth.lerp(0.5f + (z2_in / this.maxOuterRadius) * 0.5f, v0, v1);

            Vector3f v1_out = new Vector3f(x1_out, 0, z1_out).rotate(rotation);
            Vector3f v1_in = new Vector3f(x1_in, 0, z1_in).rotate(rotation);
            Vector3f v2_in = new Vector3f(x2_in, 0, z2_in).rotate(rotation);
            Vector3f v2_out = new Vector3f(x2_out, 0, z2_out).rotate(rotation);

            vertexConsumer.addVertex(px + v1_out.x(), py + v1_out.y(), pz + v1_out.z())
                    .setUv(u_x1_out, v_z1_out).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + v1_in.x(), py + v1_in.y(), pz + v1_in.z())
                    .setUv(u_x1_in, v_z1_in).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + v2_in.x(), py + v2_in.y(), pz + v2_in.z())
                    .setUv(u_x2_in, v_z2_in).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + v2_out.x(), py + v2_out.y(), pz + v2_out.z())
                    .setUv(u_x2_out, v_z2_out).setColor(this.rCol, this.gCol, this.bCol, alpha).setUv2(light, light);
        }
    }

    @Override
    public int getLightColor(float partialTick) {
        return 15728880; 
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ModParticleRenderTypes.PARTICLE_SHEET_ADDITIVE;
    }
}
