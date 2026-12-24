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

@OnlyIn(Dist.CLIENT)
public class ShockwaveParticle extends TextureSheetParticle {

    private final int segments = 24;
    private float currentOuterRadius;
    private float currentInnerRadius;
    private final float maxOuterRadius;
    private final float maxThickness;

    public ShockwaveParticle(ClientLevel world, double x, double y, double z, float maxRadius, SpriteSet spriteSet) {
        super(world, x, y, z);

        this.lifetime = 3;
        
        // Cap radius to 25 blocks (50x50 diameter) to prevent reading outside the UV bounds in the texture atlas
        this.maxOuterRadius = Math.min(maxRadius, 25.0F);
        this.maxThickness = this.maxOuterRadius * 0.33F;

        this.currentOuterRadius = 0.5F;
        this.currentInnerRadius = 0.0F;

        this.gravity = 0.0F;
        this.hasPhysics = false;

        this.pickSprite(spriteSet);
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

        // Math is now done per-frame in render() for smooth interpolation
    }

    @Override
    public void render(@NotNull VertexConsumer vertexConsumer, Camera camera, float partialTick) {
        Vec3 camPos = camera.getPosition();
        float px = (float)(Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float py = (float)(Mth.lerp(partialTick, this.yo, this.y) - camPos.y());
        float pz = (float)(Mth.lerp(partialTick, this.zo, this.z) - camPos.z());

        float progress = ((float)this.age + partialTick) / (float)this.lifetime;
        float alpha = 1.0F - (progress * progress); // Quadratic fade out

        float r, g, b;
        if (progress < 0.5f) {
            float p = progress / 0.5f;
            // Light yellow to saturated yellow
            r = Mth.lerp(p, 1.0f, 1.0f);
            g = Mth.lerp(p, 1.0f, 0.8f);
            b = Mth.lerp(p, 0.7f, 0.0f);
        } else {
            float p = (progress - 0.5f) / 0.5f;
            // Saturated yellow to darker yellow
            r = Mth.lerp(p, 1.0f, 0.6f);
            g = Mth.lerp(p, 0.8f, 0.4f);
            b = Mth.lerp(p, 0.0f, 0.0f);
        }

        // Calculate smooth radii based on exact frame progress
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
            
            // 50 blocks diameter means 25 blocks radius.
            // We use this absolute max radius to map UVs, so the texture maintains exactly 16 pixels per block density!
            float GLOBAL_MAX_RADIUS = 25.0f;
            float rel_x1_out = x1_out / GLOBAL_MAX_RADIUS;
            float rel_z1_out = z1_out / GLOBAL_MAX_RADIUS;
            float rel_x1_in  = x1_in / GLOBAL_MAX_RADIUS;
            float rel_z1_in  = z1_in / GLOBAL_MAX_RADIUS;
            
            float rel_x2_out = x2_out / GLOBAL_MAX_RADIUS;
            float rel_z2_out = z2_out / GLOBAL_MAX_RADIUS;
            float rel_x2_in  = x2_in / GLOBAL_MAX_RADIUS;
            float rel_z2_in  = z2_in / GLOBAL_MAX_RADIUS;

            float u_x1_out = Mth.lerp(0.5f + rel_x1_out * 0.5f, u0, u1);
            float v_z1_out = Mth.lerp(0.5f + rel_z1_out * 0.5f, v0, v1);
            
            float u_x1_in = Mth.lerp(0.5f + rel_x1_in * 0.5f, u0, u1);
            float v_z1_in = Mth.lerp(0.5f + rel_z1_in * 0.5f, v0, v1);
            
            float u_x2_out = Mth.lerp(0.5f + rel_x2_out * 0.5f, u0, u1);
            float v_z2_out = Mth.lerp(0.5f + rel_z2_out * 0.5f, v0, v1);
            
            float u_x2_in = Mth.lerp(0.5f + rel_x2_in * 0.5f, u0, u1);
            float v_z2_in = Mth.lerp(0.5f + rel_z2_in * 0.5f, v0, v1);
            
            // Draw quad
            vertexConsumer.addVertex(px + x1_out, py + 0.05f, pz + z1_out)
                    .setUv(u_x1_out, v_z1_out).setColor(r, g, b, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + x1_in, py + 0.05f, pz + z1_in)
                    .setUv(u_x1_in, v_z1_in).setColor(r, g, b, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + x2_in, py + 0.05f, pz + z2_in)
                    .setUv(u_x2_in, v_z2_in).setColor(r, g, b, alpha).setUv2(light, light);
            vertexConsumer.addVertex(px + x2_out, py + 0.05f, pz + z2_out)
                    .setUv(u_x2_out, v_z2_out).setColor(r, g, b, alpha).setUv2(light, light);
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
