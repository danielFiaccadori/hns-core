package net.dndats.hackersandslashers.assets.particles.effects.movement;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class ActionSmokeParticle extends TextureSheetParticle {
    
    private final SpriteSet sprites;

    public ActionSmokeParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.sprites = sprites;
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        
        // Randomize size between 1.0x and 2.5x of base size
        this.quadSize *= (0.5F + this.random.nextFloat() * 1.5F);
        
        this.lifetime = 10 + this.random.nextInt(10); // Slower transition, 20-30 ticks
        this.setSpriteFromAge(sprites);
        this.hasPhysics = true;
        
        // Inherit ground color
        BlockPos pos = BlockPos.containing(x, y, z);
        BlockState state = level.getBlockState(pos);
        
        // Scan downwards up to 3 blocks to find solid ground
        for (int i = 0; i < 3; i++) {
            if (!state.isAir()) {
                break;
            }
            pos = pos.below();
            state = level.getBlockState(pos);
        }
        if (!state.isAir()) {
            int mapColor = state.getMapColor(level, pos).col;
            float r = (float)((mapColor >> 16) & 255) / 255.0F;
            float g = (float)((mapColor >> 8) & 255) / 255.0F;
            float b = (float)(mapColor & 255) / 255.0F;
            
            // Desaturate (mix towards luminance)
            float luminance = 0.2126F * r + 0.7152F * g + 0.0722F * b;
            float desatAmount = 0.6F; // 60% desaturated
            r = r + desatAmount * (luminance - r);
            g = g + desatAmount * (luminance - g);
            b = b + desatAmount * (luminance - b);
            
            // Darken slightly
            float darkenAmount = 0.7F;
            this.rCol = r * darkenAmount;
            this.gCol = g * darkenAmount;
            this.bCol = b * darkenAmount;
        } else {
            this.rCol = 1.0F;
            this.gCol = 1.0F;
            this.bCol = 1.0F;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
        
        // Rise naturally upwards but slower
        this.yd += 0.002;
        
        // Fade out
        if (this.age >= this.lifetime - 4 && this.alpha > 0.01F) {
            this.alpha -= 0.2F;
        }
    }
}
