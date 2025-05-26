package net.dndats.hackersandslashers.assets.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EntityAttachedSheetParticle extends TextureSheetParticle {

    protected final Entity entity;

    protected EntityAttachedSheetParticle(ClientLevel level, double x, double y, double z, Entity entity) {
        super(level, x, y, z);
        this.entity = entity;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return null;
    }

    @Override
    public void tick() {
        super.tick();
    }

}
