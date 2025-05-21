package net.dndats.hackersandslashers.assets.particles.effects.stun.instance;

import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class StaggerIndicator extends EntityAttachedSheetParticle {

    public StaggerIndicator(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, Entity entity) {
        super(world, x, y, z, entity);
        this.setSize(2f, 2f);
        this.quadSize *= 2F;
        this.lifetime = 40;
        this.gravity = 0f;
        this.hasPhysics = false;
        this.xd = vx * 1;
        this.yd = vy * 1;
        this.zd = vz * 1;
        this.rCol = 1;
        this.gCol = 1;
        this.bCol = 1;
        this.pickSprite(spriteSet);
    }

    @Override
    public int getLightColor(float partialTick) {
        return 15728880;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.age > 10) {
            this.quadSize *= 1.0f - ((float) this.age / (float) this.lifetime);
        }
        this.roll += 0.25f;
        this.oRoll += 0.25f;
    }

}