package net.dndats.hackersandslashers.assets.particles.critical.type.instance;

import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class CritGeneric extends EntityAttachedSheetParticle {

    public CritGeneric(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, Entity attachedEntity) {
        super(world, x, y, z, attachedEntity);
        this.setSize(2f, 2f);
        this.quadSize *= 2;
        this.lifetime = 30;
        this.gravity = -0.1f;
        this.hasPhysics = false;
        this.xd = vx * 1;
        this.yd = vy * 1;
        this.zd = vz * 1;
        this.rCol = 0.85F;
        this.gCol = 0.85F;
        this.bCol = 1;
        this.pickSprite(spriteSet);
    }

    @Override
    public int getLightColor(float partialTick) {
        int baseLight = 15728880;
        float fadeFactor = 1.0f - ((float) this.age / (float) this.lifetime);
        return (int) (baseLight * fadeFactor);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    @Override
    public void tick() {
        super.tick();

        if (entity != null) {
            this.setPos(entity.getX(), entity.getY() + (entity.getBbHeight() + 0.75), entity.getZ());
        }

        if (this.age < this.lifetime) {
            this.quadSize *= 1.0f - ((float) this.age / (float) this.lifetime);
        }
    }

}
