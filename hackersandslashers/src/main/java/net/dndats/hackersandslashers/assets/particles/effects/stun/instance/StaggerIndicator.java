package net.dndats.hackersandslashers.assets.particles.effects.stun.instance;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.assets.particles.EntityAttachedSheetParticle;
import net.dndats.hackersandslashers.assets.particles.ModParticleRenderTypes;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;

@OnlyIn(Dist.CLIENT)
public class StaggerIndicator extends EntityAttachedSheetParticle {

    public StaggerIndicator(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, Entity entity) {
        super(world, entity, x, y, z, false);
        this.setSize(2f, 2f);
        this.quadSize *= 2F;

        if (entity instanceof LivingEntity livingEntity
                && livingEntity.getEffect(ModMobEffects.STAGGER) != null) {
            var stagger = livingEntity.getEffect(ModMobEffects.STAGGER);
            this.lifetime = stagger.isInfiniteDuration() ? 72000 : Math.max(1, stagger.getDuration());
        } else {
            this.lifetime = 40;
        }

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
    public void render(@NotNull VertexConsumer buffer, @NotNull Camera renderInfo, float partialTicks) {
        Quaternionf quaternionf = new Quaternionf();

        quaternionf.rotateX((float) Math.toRadians(-90));
        float rollInterp = Mth.lerp(partialTicks, this.oRoll, this.roll);
        quaternionf.rotateZ(rollInterp);

        this.renderRotatedQuad(buffer, renderInfo, quaternionf, partialTicks);
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ModParticleRenderTypes.PARTICLE_SHEET_LIT_NO_CULL;
    }

    @Override
    public void tick() {
        super.tick();

        if (entity != null) {
            this.setPos(entity.getX(), entity.getY() + (entity.getBbHeight() + 0.5), entity.getZ());
        }

        int remainingTicks = 0;
        boolean infiniteDuration = false;
        if (entity instanceof LivingEntity livingEntity) {
            var stagger = livingEntity.getEffect(ModMobEffects.STAGGER);
            if (!livingEntity.isAlive() || stagger == null) {
                this.remove();
                return;
            }
            infiniteDuration = stagger.isInfiniteDuration();
            remainingTicks = stagger.getDuration();
            this.lifetime = infiniteDuration ? this.age + 40 : Math.max(this.age + remainingTicks, 1);
        }

        float baseSize = 0.2F;
        baseSize += entity == null ? 0.2F : entity.getBbWidth() / 4;

        int fadeWindowTicks = 10;
        if (!infiniteDuration && remainingTicks <= fadeWindowTicks) {
            this.alpha = Math.max(0.0f, Math.min(1.0f, (float) remainingTicks / fadeWindowTicks));
        } else {
            this.alpha = 1.0f;
        }
        this.quadSize = baseSize;

        this.roll += 0.4f;
        this.oRoll += 0.4f;
    }

}