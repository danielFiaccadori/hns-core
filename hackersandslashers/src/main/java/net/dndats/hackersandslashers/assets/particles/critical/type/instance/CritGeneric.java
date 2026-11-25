package net.dndats.hackersandslashers.assets.particles.critical.type.instance;
import net.dndats.hackersandslashers.config.ClientConfig;

import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class CritGeneric extends EntityAttachedSheetParticle {

    public CritGeneric(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, Entity attachedEntity) {
        super(world, attachedEntity, x, y, z, false);
        this.setSize(2f, 2f);
        this.quadSize *= 2;
        this.lifetime = 30;
        this.gravity = -0.1f;
        this.hasPhysics = false;
        this.xd = vx * 1;
        this.yd = vy * 1;
        this.zd = vz * 1;

        int colorValue = ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get();
        this.rCol = ((colorValue >> 16) & 0xFF) / 255.0F;
        this.gCol = ((colorValue >> 8) & 0xFF) / 255.0F;
        this.bCol = (colorValue & 0xFF) / 255.0F;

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

        if (entity != null) {
            this.setPos(entity.getX(), entity.getY() + (entity.getBbHeight() + 0.75), entity.getZ());
        }

        if (this.age < this.lifetime) {
            this.quadSize *= 1.0f - ((float) this.age / (float) this.lifetime);
        }
    }

}
