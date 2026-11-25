package net.dndats.hackersandslashers.assets.particles.effects.attack.instance;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class PowerAttackCharge extends TextureSheetParticle {

    private final Entity targetEntity;
    private final double xOffset;
    private final double yOffset;
    private final double zOffset;
    private final boolean isOffhandTarget;

    private float sparkLength;
    private float sparkWidth;

    public PowerAttackCharge(ClientLevel level, double x, double y, double z, double entityId, double handFlag, double unused, SpriteSet spriteSet) {
        super(level, x, y, z);

        this.targetEntity = level.getEntity((int) entityId);

        this.isOffhandTarget = (handFlag > 0.5);

        this.lifetime = (5 + this.random.nextInt(5));

        this.quadSize = 0.15F;
        this.hasPhysics = false;

        this.sparkLength = 0.05F + this.random.nextFloat() * 0.1F;
        this.sparkWidth = this.sparkLength;

        this.rCol = 1.0f;
        this.gCol = 0.9f;
        this.bCol = 0.5f;

        this.pickSprite(spriteSet);

        if (targetEntity != null) {
            this.xOffset = x - targetEntity.getX();
            this.yOffset = y - targetEntity.getY();
            this.zOffset = z - targetEntity.getZ();
        } else {
            this.xOffset = 0;
            this.yOffset = 0;
            this.zOffset = 0;
        }
    }

    @Override
    public void render(@NotNull VertexConsumer vertexConsumer, Camera camera, float partialTick) {
        Vec3 camPos = camera.getPosition();
        float particleX = (float) (Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float particleY = (float) (Mth.lerp(partialTick, this.yo, this.y) - camPos.y());
        float particleZ = (float) (Mth.lerp(partialTick, this.zo, this.z) - camPos.z());

        Quaternionf billboardRotation = new Quaternionf(camera.rotation());

        Vector3f velDir = new Vector3f((float) this.xd, (float) this.yd, (float) this.zd);
        if (velDir.lengthSquared() > 0.00001f) {
            Quaternionf inverseCamRotation = new Quaternionf(billboardRotation).invert();
            velDir.rotate(inverseCamRotation);

            float angle = (float) Mth.atan2(velDir.y, velDir.x);
            billboardRotation.rotateZ(angle - (float) (Math.PI / 2.0));
        }

        float currentRoll = Mth.lerp(partialTick, this.oRoll, this.roll);
        if (currentRoll != 0.0f) {
            billboardRotation.rotateZ(currentRoll);
        }

        float halfWidth = this.sparkWidth / 2.0f;
        float halfLength = this.sparkLength / 2.0f;
        Vector3f[] vertices = new Vector3f[]{
                new Vector3f(-halfWidth, -halfLength, 0.0f),
                new Vector3f(halfWidth, -halfLength, 0.0f),
                new Vector3f(halfWidth, halfLength, 0.0f),
                new Vector3f(-halfWidth, halfLength, 0.0f)
        };

        for (Vector3f vertex : vertices) {
            vertex.rotate(billboardRotation);
        }

        float progress = (float) this.age / (float) this.lifetime;
        float easedProgress = progress * progress;
        float alpha = 1.0f - Mth.clamp(easedProgress, 0.0f, 1.0f);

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

        if (this.age++ >= this.lifetime || targetEntity == null || !targetEntity.isAlive()) {
            this.remove();
            return;
        }

        Vector3f targetPos;
        if (this.isOffhandTarget) {
            targetPos = BladeTracker.currentOffhandWeaponTipPosition;
        } else {
            targetPos = BladeTracker.currentMainHandWeaponTipPosition;
        }

        double targetX, targetY, targetZ;

        if (targetPos.lengthSquared() == 0) {
            targetX = targetEntity.getX();
            targetY = targetEntity.getY() + targetEntity.getBbHeight() / 2;
            targetZ = targetEntity.getZ();
        } else {
            targetX = targetPos.x;
            targetY = targetPos.y;
            targetZ = targetPos.z;
        }

        float progress = (float) this.age / (float) this.lifetime;

        float suctionSpeed = 0.1f + (progress * 0.8f);

        double dx = targetX - this.x;
        double dy = targetY - this.y;
        double dz = targetZ - this.z;

        this.xd = dx * suctionSpeed;
        this.yd = dy * suctionSpeed;
        this.zd = dz * suctionSpeed;

        this.move(this.xd, this.yd, this.zd);

        if (dx * dx + dy * dy + dz * dz < 0.1) {
            this.remove();
        }

        this.quadSize *= 0.9f;

    }

}