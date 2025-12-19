package net.dndats.hackersandslashers.impl.extras.rework.sweeping;

import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AttackContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class SweepingWaveEntity extends Projectile {

    private float damage = 0;
    private int maxLife = 5;
    private int life = 0;
    private final List<Integer> hitEntities = new ArrayList<>();
    private float currentWidth = 1.0f;
    private float expansionRate = 1.0f;

    public int getMaxLife() {
        return maxLife;
    }

    public int getLife() {
        return life;
    }

    public float getLifeRatio(float partialTick) {
        return ((float)life + partialTick) / (float)maxLife;
    }

    public SweepingWaveEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SweepingWaveEntity(Level level, LivingEntity owner, float damage, float initialWidth, float forcedYaw) {
        this(ModEntities.SWEEPING_WAVE.get(), level);
        this.setOwner(owner);
        this.damage = damage;
        this.currentWidth = initialWidth;

        this.setPos(owner.getX(), owner.getEyeY() - 0.5, owner.getZ());

        float rad = (float) Math.toRadians(forcedYaw);
        double vx = -Math.sin(rad);
        double vz = Math.cos(rad);

        Vec3 motion = new Vec3(vx, 0, vz).normalize().scale(0.8);

        double vy = owner.getLookAngle().y * 0.5;

        this.setDeltaMovement(motion.x, vy, motion.z);

        this.setYRot(forcedYaw);
    }

    public SweepingWaveEntity(Level level, LivingEntity owner, float damage, float initialWidth) {
        this(ModEntities.SWEEPING_WAVE.get(), level);
        this.setOwner(owner);
        this.damage = damage;
        this.currentWidth = initialWidth;
        this.setPos(owner.getX(), owner.getEyeY() - 0.5, owner.getZ());
        this.setDeltaMovement(owner.getLookAngle().scale(0.8));

        this.setYRot(owner.getYRot());
    }

    @Override
    public void tick() {
        super.tick();

        if (this.life++ >= maxLife) {
            this.discard();
            return;
        }

        Vec3 move = this.getDeltaMovement();
        double horizontalSpeed = move.horizontalDistance();

        this.setRot((float)(Mth.atan2(move.z, move.x) * (double)(180F / (float)Math.PI)) - 90.0F,
                (float)(Mth.atan2(move.y, horizontalSpeed) * (double)(180F / (float)Math.PI)));

        this.setPos(this.getX() + move.x, this.getY() + move.y, this.getZ() + move.z);

        this.currentWidth += expansionRate;

        this.setBoundingBox(this.getBoundingBox().inflate(expansionRate / 2.0, 0, expansionRate / 2.0));

        if (!this.level().isClientSide) {
            detectCollisions();
        }
    }

    private void detectCollisions() {
        AABB box = this.getBoundingBox().inflate(0.5);
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this.getOwner() && e.isAlive() && !e.isSpectator() && !hitEntities.contains(e.getId()));

        for (LivingEntity target : targets) {
            hitEntities.add(target.getId());

            if (this.getOwner() instanceof Player owner) {
                AttackContext.setSweepAttack(true);
                owner.attack(target);
            }
        }
    }

    private void spawnArcParticles() {
        double radius = this.currentWidth / 2.0;
        double arcAngle = Math.toRadians(120);
        int particleCount = 10;

        double startAngle = Math.toRadians(-this.getYRot()) - (arcAngle / 2.0);

        for (int i = 0; i <= particleCount; i++) {
            double currentTheta = startAngle + (arcAngle * ((double)i / particleCount));

            double px = this.getX() + Math.cos(currentTheta) * radius;
            double pz = this.getZ() + Math.sin(currentTheta) * radius;

            this.level().addParticle(ParticleTypes.SMOKE,
                    px, this.getY(), pz,
                    0, 0, 0);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {}

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag compound) {}

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag compound) {}

}
