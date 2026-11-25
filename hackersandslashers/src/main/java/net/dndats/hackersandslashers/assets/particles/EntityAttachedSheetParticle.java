package net.dndats.hackersandslashers.assets.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public abstract class EntityAttachedSheetParticle extends TextureSheetParticle {

    protected final Entity entity;
    protected double relativeX;
    protected double relativeY;
    protected double relativeZ;
    protected final boolean lockRotation;

    protected EntityAttachedSheetParticle(ClientLevel level, Entity entity, double dx, double dy, double dz, boolean lockRotation) {
        super(level, entity.getX(), entity.getY(), entity.getZ());
        this.entity = entity;
        this.lockRotation = lockRotation;

        this.relativeX = dx;
        this.relativeY = dy;
        this.relativeZ = dz;

        this.hasPhysics = false;
        this.gravity = 0;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (!this.entity.isAlive()) {
            this.remove();
            return;
        }

        if (lockRotation) {
            float yRot = entity.getYRot();
            Vec3 offset = new Vec3(relativeX, relativeY, relativeZ)
                    .yRot((float) Math.toRadians(-yRot));

            this.setPos(entity.getX() + offset.x, entity.getY() + offset.y, entity.getZ() + offset.z);
        } else {
            this.setPos(entity.getX() + relativeX, entity.getY() + relativeY, entity.getZ() + relativeZ);
        }

        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

}
